package pl.onegeekypal.homepilot.dashboard

import com.rickclephas.kmp.nativecoroutines.NativeCoroutines
import com.rickclephas.kmp.nativecoroutines.NativeCoroutinesState
import com.rickclephas.kmp.observableviewmodel.ViewModel
import com.rickclephas.kmp.observableviewmodel.launch
import io.ktor.client.plugins.ClientRequestException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.koin.mp.KoinPlatform
import pl.onegeekypal.homepilot.homeassistant.HomeAssistantRepository
import pl.onegeekypal.homepilot.homeassistant.OverviewRequestRejectedException
import pl.onegeekypal.homepilot.homeassistant.OverviewRoutineUncertainException
import pl.onegeekypal.homepilot.homeassistant.OverviewSessionOwner
import pl.onegeekypal.homepilot.homeassistant.ScriptFieldEligibility
import pl.onegeekypal.homepilot.homeassistant.dataModels.AreaInfo
import pl.onegeekypal.homepilot.homeassistant.dataModels.ConnectionState
import pl.onegeekypal.homepilot.homeassistant.dataModels.DeviceRegistryEntry
import pl.onegeekypal.homepilot.homeassistant.dataModels.EntityRegistryEntry
import pl.onegeekypal.homepilot.homeassistant.dataModels.EntityState
import com.rickclephas.kmp.observableviewmodel.MutableStateFlow as KmpMutableStateFlow

open class DashboardViewModel internal constructor(
    private val homeAssistantRepository: HomeAssistantRepository,
    private val dashboardRepository: DashboardRepository,
    private val resolver: DashboardEntityResolver = DashboardEntityResolver(),
    private val factory: DashboardEntityCardFactory = DashboardEntityCardFactory(resolver),
    private val dispatcher: DashboardActionDispatcher = DashboardActionDispatcher(),
    private val activeInstanceId: StateFlow<String?> = homeAssistantRepository.activeInstanceId,
    private val collapseStore: DashboardCollapseStore = DashboardCollapseStore(),
    private val commitDashboardDraft:
        suspend (String, String, DashboardDefinition, DashboardDefinition) -> Unit =
        dashboardRepository::commitDashboardDraft,
) : ViewModel() {
    constructor() : this(
        homeAssistantRepository = KoinPlatform.getKoin().get(),
        dashboardRepository = KoinPlatform.getKoin().get(),
    )

    private val projector = DashboardCardProjector(factory)
    private val dynamicComposer = DashboardDynamicComposer(factory, resolver)
    private val dynamicPreviewProjector = DashboardCardProjector(factory)
    private var dynamicInstance: String? = null
    private var dynamicGeneration: Long = -1
    private var lastPreviewSnapshot: HomeAssistantSnapshot? = null
    private var previewRevision = 0L
    private var cachedSnapshot: HomeAssistantSnapshot? = null
    private var dynamicResolved: Map<String, ResolvedEntity> = emptyMap()
    private var dynamicItems: List<DashboardItem> = emptyList()

    private data class FavouriteOrigin(
        val dashboardId: String,
        val blockId: String,
        val identity: String,
        val entityId: String,
    )

    private var favouriteOrigins: Map<String, FavouriteOrigin> = emptyMap()
    private val dynamicDetailItems = mutableMapOf<String, List<DashboardItem>>()
    private val _uiState = KmpMutableStateFlow(viewModelScope, DashboardUiState())
    private val _editorState = KmpMutableStateFlow(viewModelScope, DashboardEditorState())
    private val editSession = MutableStateFlow<DashboardEditSession?>(null)
    private val saving = MutableStateFlow(false)
    private val actions = MutableStateFlow<Map<String, CardActionState>>(emptyMap())
    private val scriptEligibility = MutableStateFlow<Map<String, ScriptFieldEligibility>>(emptyMap())
    private val scriptRefreshRevision = MutableStateFlow(0L)
    private val operationError = MutableStateFlow<String?>(null)
    private val saveError = MutableStateFlow<String?>(null)
    private val sessionNotice = MutableStateFlow<String?>(null)
    private val initializationError = MutableStateFlow<String?>(null)
    private val saveMutex = Mutex()
    private val retryActions = mutableMapOf<String, DashboardAction>()
    private val favouriteRetryOwners = mutableMapOf<String, Pair<OverviewSessionOwner, FavouriteOrigin>>()
    private val deviceJobs = mutableMapOf<String, Job>()
    private val groupedEntities = mutableSetOf<String>()
    private val deviceTokens = mutableMapOf<String, Any>()
    private val overviewActionOwners = mutableMapOf<String, OverviewSessionOwner>()
    private var commandInstance: String? = null

    @NativeCoroutinesState
    open val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    @NativeCoroutinesState
    open val editorState: StateFlow<DashboardEditorState> = _editorState.asStateFlow()

    init {
        viewModelScope.launch {
            homeAssistantRepository.overviewOwner.collect { owner ->
                val obsolete = overviewActionOwners.filterValues { it != owner }.keys.toList()
                obsolete.forEach { key ->
                    overviewActionOwners.remove(key)
                    deviceTokens.remove(key)
                    deviceJobs.remove(key)?.cancel()
                    retryActions.remove(key)
                    favouriteRetryOwners.remove(key)
                }
                if (obsolete.isNotEmpty()) actions.value = actions.value - obsolete.toSet()
            }
        }
        viewModelScope.launch {
            activeInstanceId.collectLatest { instanceId ->
                initializationError.value = null
                if (commandInstance != instanceId) {
                    deviceTokens.clear()
                    groupedEntities.clear()
                    deviceJobs.values.toList().forEach { it.cancel() }
                    deviceJobs.clear()
                    retryActions.clear()
                    actions.value = emptyMap()
                    commandInstance = instanceId
                }
                if (instanceId != null) initializeDashboard(instanceId)
            }
        }

        viewModelScope.launch {
            combine(
                activeInstanceId,
                dashboardRepository.document,
                editSession,
            ) { instanceId, document, session ->
                Triple(instanceId, document, session)
            }.collect { (instanceId, document, session) ->
                session ?: return@collect
                val instanceChanged = instanceId != session.instanceId
                val instance = document.instances[session.instanceId]
                val dashboardDeleted = instance != null && instance.dashboards.none { it.id == session.dashboardId }
                if (instanceChanged || dashboardDeleted) {
                    editSession.value = null
                    saving.value = false
                    operationError.value = null
                    saveError.value = null
                    sessionNotice.value =
                        if (instanceChanged) {
                            "Dashboard changes were discarded because the Home Assistant instance changed."
                        } else {
                            "Dashboard changes were discarded because the dashboard no longer exists."
                        }
                }
            }
        }

        val homeAssistantSnapshot =
            combine(
                homeAssistantRepository.liveEntitySnapshot,
                homeAssistantRepository.registrySnapshot,
                homeAssistantRepository.overviewOwner,
                homeAssistantRepository.overviewTemperatureUnit,
            ) { live, registry, owner, temperatureUnit ->
                val sameOwner =
                    live.instanceId == registry.instanceId && live.generation == registry.generation &&
                        live.connectionEpoch == registry.connectionEpoch
                val complete =
                    sameOwner && live.hasCompleted && registry.hasCompleted && !live.isRefreshing &&
                        !registry.isRefreshing &&
                        live.error == null && registry.error == null && owner != null &&
                        owner.instanceId == live.instanceId &&
                        owner.generation == live.generation && owner.websocketEpoch == live.connectionEpoch
                HomeAssistantSnapshot(
                    if (sameOwner) live.states else emptyList(),
                    registry.entities,
                    registry.devices,
                    registry.areas,
                    pl.onegeekypal.homepilot.homeassistant.RegistrySyncState(
                        pending =
                            if (registry.isRefreshing || live.isRefreshing ||
                                !complete
                            ) {
                                setOf("rooms and devices")
                            } else {
                                emptySet()
                            },
                        failures =
                            if (registry.error != null ||
                                live.error != null
                            ) {
                                setOf("rooms and devices")
                            } else {
                                emptySet()
                            },
                    ),
                    registry.instanceId,
                    registry.generation,
                    complete,
                    temperatureUnit?.takeIf { it.owner == owner && it.revision == live.configRevision }?.unit,
                )
            }

        val base =
            combine(
                activeInstanceId,
                homeAssistantRepository.connectionState,
                homeAssistantSnapshot,
                dashboardRepository.document,
            ) { instanceId, connectionState, snapshot, document ->
                DashboardBase(instanceId, connectionState, snapshot, document)
            }

        val editorFeedback =
            combine(
                operationError,
                saveError,
                sessionNotice,
                initializationError,
            ) { error, saveFailure, notice, initialization ->
                EditorFeedback(error, saveFailure, notice, initialization)
            }

        viewModelScope.launch {
            combine(
                homeAssistantRepository.overviewOwner,
                homeAssistantRepository.overviewConfigRevision,
            ) { owner, revision ->
                owner to
                    revision
            }.distinctUntilChanged()
                .collectLatest { (owner, revision) ->
                    if (owner != null) homeAssistantRepository.fetchOverviewTemperatureUnit(owner, revision)
                }
        }

        viewModelScope.launch {
            combine(
                base,
                editSession,
                homeAssistantRepository.overviewOwner,
                homeAssistantRepository.registrySnapshot,
                scriptRefreshRevision,
            ) { current, session, owner, registry, revision ->
                val instance = current.instanceId?.let(current.document.instances::get)
                val dashboard =
                    session?.draft?.takeIf { session.instanceId == current.instanceId }
                        ?: instance?.dashboards?.firstOrNull { it.id == instance.activeDashboardId }
                val resolved =
                    resolver.resolve(
                        current.snapshot.states,
                        current.snapshot.entities,
                        current.snapshot.devices,
                        current.snapshot.areas,
                    )
                val byIdentity = resolved.values.groupBy { it.dynamicIdentity() }
                val scripts =
                    dashboard?.overviewPreferences?.favourites.orEmpty().mapNotNull { ref ->
                        val entity = byIdentity[ref.identity]?.singleOrNull() ?: return@mapNotNull null
                        if (entity.state.entityId.startsWith("script.")) ref.identity to entity.state.entityId else null
                    }
                Triple(owner, registry, scripts) to revision
            }.distinctUntilChanged().collectLatest { (key, _) ->
                val (owner, _, scripts) = key
                scriptEligibility.value = emptyMap()
                if (owner == null) return@collectLatest
                for ((identity, entityId) in scripts) {
                    val result =
                        try {
                            homeAssistantRepository.checkScriptFields(entityId, owner)
                        } catch (
                            cancelled: CancellationException,
                        ) {
                            throw cancelled
                        } catch (_: Exception) {
                            ScriptFieldEligibility.Unknown
                        }
                    scriptEligibility.value = scriptEligibility.value + (identity to result)
                }
            }
        }

        viewModelScope.launch {
            combine(
                base,
                combine(actions, scriptEligibility) { actionStates, eligibility -> actionStates to eligibility },
                editSession,
                saving,
                combine(dashboardRepository.error, editorFeedback) { repositoryError, feedback ->
                    repositoryError to feedback
                },
            ) { current, actionData, session, isSaving, feedback ->
                buildStates(
                    current,
                    actionData.first,
                    actionData.second,
                    session,
                    isSaving,
                    feedback.first,
                    feedback.second,
                )
            }.collect { (ui, editor) ->
                _uiState.value = ui
                _editorState.value = editor
            }
        }
    }

    private suspend fun initializeDashboard(instanceId: String) {
        initializationError.value = null
        try {
            dashboardRepository.ensureDefaultDashboard(instanceId)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            if (activeInstanceId.value == instanceId) {
                initializationError.value = error.message ?: "Dashboard could not be initialized"
            }
        }
    }

    fun retryDashboardInitialization() {
        val instanceId = activeInstanceId.value ?: return
        viewModelScope.launch { initializeDashboard(instanceId) }
    }

    open fun beginEditing() {
        if (editSession.value != null) return
        val instanceId = activeInstanceId.value ?: return
        val dashboard = persistedActiveDashboard() ?: return
        editSession.value = DashboardEditSession(instanceId, dashboard.id, dashboard, dashboard)
        operationError.value = null
        saveError.value = null
        sessionNotice.value = null
    }

    open fun cancelEditing() {
        if (saving.value) return
        editSession.value = null
        operationError.value = null
        saveError.value = null
    }

    open fun undoEditingChange() {
        if (saving.value) return
        val session = editSession.value ?: return
        val previous = session.undoStack.lastOrNull() ?: return
        editSession.value = session.copy(draft = previous, undoStack = session.undoStack.dropLast(1))
        operationError.value = null
        saveError.value = null
    }

    @NativeCoroutines
    open suspend fun saveEditing(): Boolean =
        saveMutex.withLock {
            val session = editSession.value ?: return@withLock true
            if (session.draft == session.original) {
                cancelEditing()
                return@withLock true
            }
            saving.value = true
            operationError.value = null
            saveError.value = null
            try {
                commitDashboardDraft(
                    session.instanceId,
                    session.dashboardId,
                    session.original,
                    session.draft,
                )
                if (editSession.value == session) editSession.value = null
                true
            } catch (error: Exception) {
                saveError.value = error.message ?: "Dashboard could not be saved"
                false
            } finally {
                saving.value = false
            }
        }

    open fun reloadEditing() {
        if (saving.value) return
        val session = editSession.value ?: return
        val current = persistedDashboard(session.instanceId, session.dashboardId) ?: return
        editSession.value = session.copy(original = current, draft = current, undoStack = emptyList())
        operationError.value = null
        saveError.value = null
    }

    open fun dismissEditingError() {
        operationError.value = null
    }

    open fun dismissSaveError() {
        saveError.value = null
    }

    open fun dismissSessionNotice() {
        sessionNotice.value = null
    }

    open fun moveBlock(
        blockId: String,
        beforeBlockId: String?,
    ) {
        runCatching {
            updateDraft { dashboard -> reorderBlocks(dashboard, blockId, beforeBlockId) }
        }.onFailure { operationError.value = it.message ?: "Dashboard operation failed" }
    }

    @NativeCoroutines
    suspend fun selectDashboard(dashboardId: String) {
        mutate {
            check(editSession.value == null) { "Finish editing before switching dashboards" }
            dashboardRepository.selectDashboard(requireInstanceId(), dashboardId)
        }
    }

    @NativeCoroutines
    suspend fun createDashboard(name: String): DashboardMutationResult =
        mutateDashboard {
            val instanceId = requireInstanceId()
            val id =
                dashboardRepository.createDashboard(instanceId, name)
            initializationError.value = null
            DashboardMutationResult(succeeded = true, createdId = id)
        }

    fun newTemplateDraft(template: DashboardTemplate): DashboardTemplateDraft? {
        val instanceId = activeInstanceId.value ?: return null
        val names =
            dashboardRepository.document.value.instances[instanceId]
                ?.dashboards
                .orEmpty()
                .map { it.name }
        val name = suggestedDashboardName(template.title, names)
        return DashboardTemplateDraft(instanceId, template, dashboardFromTemplate(template, name))
    }

    @NativeCoroutines
    suspend fun addTemplateDashboard(
        draft: DashboardTemplateDraft,
        name: String,
    ): DashboardMutationResult =
        mutateDashboard {
            check(
                requireInstanceId() == draft.instanceId,
            ) { "The Home Assistant server changed. Open the gallery again." }
            val id =
                dashboardRepository.createDashboard(draft.instanceId, draft.dashboard.copy(name = name)) {
                    check(
                        activeInstanceId.value == draft.instanceId,
                    ) { "The Home Assistant server changed. Open the gallery again." }
                    check(editSession.value == null) { "Finish editing before adding a dashboard" }
                }
            initializationError.value = null
            DashboardMutationResult(succeeded = true, createdId = id)
        }

    /** Preview-only projection: never registers cards as command targets or writes the document. */
    fun previewTemplate(draft: DashboardTemplateDraft): List<DashboardDynamicBlockUiState> {
        if (draft.instanceId != activeInstanceId.value) return emptyList()
        return draft.dashboard.containers.mapNotNull { block ->
            block.dynamicDefinition?.let { previewDynamicBlock("gallery:${block.id}", it) }
        }
    }

    fun setUnassignedEntityVisible(
        definition: DashboardDynamicBlockDefinition,
        identity: String,
        visible: Boolean,
    ): DashboardDynamicBlockDefinition {
        val registry = homeAssistantRepository.registrySnapshot.value
        val live = homeAssistantRepository.liveEntitySnapshot.value
        if (!uiState.value.canSelectDynamicEntities || registry.isRefreshing || live.isRefreshing ||
            registry.error != null || live.error != null || !registry.hasCompleted || !live.hasCompleted ||
            registry.instanceId != activeInstanceId.value || live.instanceId != registry.instanceId ||
            live.generation != registry.generation || registry.generation != dynamicGeneration
        ) {
            return definition
        }
        // A newly published snapshot may not have reached the UI/composer yet. Never select against an older list.
        val presented = lastPreviewSnapshot ?: return definition
        if (presented.states != live.states || presented.entities != registry.entities ||
            presented.devices != registry.devices || presented.areas != registry.areas
        ) {
            return definition
        }
        require(definition.source.kind == DashboardDynamicSourceKind.Unassigned)
        val options = dynamicComposer.compose("preview:selection", definition).entities
        if (options.none { it.identity == identity }) return definition
        return definition.withEntityVisible(identity, visible, options.map { it.identity })
    }

    @NativeCoroutines
    suspend fun renameDashboard(
        dashboardId: String,
        name: String,
    ): DashboardMutationResult =
        mutateDashboard {
            dashboardRepository.renameDashboard(requireInstanceId(), dashboardId, name)
            DashboardMutationResult(succeeded = true)
        }

    @NativeCoroutines
    suspend fun deleteDashboard(dashboardId: String): DashboardMutationResult =
        mutateDashboard {
            dashboardRepository.deleteDashboard(requireInstanceId(), dashboardId)
            DashboardMutationResult(succeeded = true)
        }

    @NativeCoroutines
    suspend fun moveDashboard(
        dashboardId: String,
        beforeDashboardId: String?,
    ): DashboardMutationResult =
        mutateDashboard {
            dashboardRepository.moveDashboard(requireInstanceId(), dashboardId, beforeDashboardId)
            DashboardMutationResult(succeeded = true)
        }

    @NativeCoroutines
    suspend fun createContainer(
        title: String?,
        layoutPreset: ContainerLayoutPreset,
    ): String =
        mutate {
            val id = newDashboardId()
            updateDraft { dashboard ->
                val rank =
                    dashboard.containers.maxOfOrNull { it.rank }?.plus(DASHBOARD_RANK_STEP) ?: 0L
                dashboard.copy(
                    containers =
                        dashboard.containers +
                            DashboardContainerDefinition(
                                id = id,
                                title = normalizeTitle(title),
                                rank = rank,
                                layoutPreset = layoutPreset,
                            ),
                )
            }
            id
        } ?: ""

    @NativeCoroutines
    suspend fun createFragment(
        title: String?,
        fragmentType: DashboardFragmentType,
    ): String =
        mutate {
            val id = newDashboardId()
            updateDraft { dashboard ->
                val rank =
                    dashboard.containers.maxOfOrNull { it.rank }?.plus(DASHBOARD_RANK_STEP) ?: 0L
                dashboard.copy(
                    containers =
                        dashboard.containers +
                            DashboardContainerDefinition(
                                id = id,
                                title = normalizeTitle(title),
                                rank = rank,
                                layoutPreset = fragmentType.canonicalLayoutPreset(),
                                fragmentType = fragmentType,
                            ),
                )
            }
            id
        } ?: ""

    @NativeCoroutines
    suspend fun createHeading(
        title: String,
        subtitle: String?,
        size: DashboardHeadingSize,
    ): String =
        createBlock(
            DashboardContainerDefinition(
                id = newDashboardId(),
                title = title.trim().ifBlank { "Heading" },
                subtitle = normalizeTitle(subtitle),
                rank = 0,
                blockType = DashboardBlockType.Heading,
                headingSize = size,
            ),
        )

    @NativeCoroutines
    suspend fun createCardGrid(
        title: String?,
        rows: Int,
        columns: Int,
    ): String =
        createBlock(
            DashboardContainerDefinition(
                id = newDashboardId(),
                title = normalizeTitle(title),
                rank = 0,
                blockType = DashboardBlockType.CardGrid,
                gridRows = rows.coerceIn(1, 3),
                gridColumns = columns.coerceIn(1, 3),
                gridCapacity = rows.coerceIn(1, 3) * columns.coerceIn(1, 3),
                responsiveLayout =
                    DashboardResponsiveLayout(
                        DashboardBreakpointLayout(DashboardLayoutFlow.Wrap, columns.coerceIn(1, 2)),
                    ),
            ),
        )

    @NativeCoroutines
    suspend fun createCardCollection(
        title: String?,
        flow: DashboardCollectionFlow,
        cardSize: DashboardCardSize,
        columns: Int,
        visibleRows: Int,
    ): String =
        createBlock(
            DashboardContainerDefinition(
                id = newDashboardId(),
                title = normalizeTitle(title),
                rank = 0,
                blockType = DashboardBlockType.CardCollection,
                collectionFlow = flow,
                cardSize = cardSize,
                gridColumns = columns.coerceIn(1, 3),
                visibleRows = visibleRows.coerceIn(1, 3),
                responsiveLayout =
                    DashboardResponsiveLayout(
                        DashboardBreakpointLayout(
                            flow.asDashboardLayoutFlow(),
                            flow.asDashboardLayoutFlow().normalizedAcross(columns.coerceIn(1, 2)),
                        ),
                    ),
            ),
        )

    @NativeCoroutines
    suspend fun createFeatureCard(size: DashboardCardSize): String =
        createBlock(
            DashboardContainerDefinition(
                id = newDashboardId(),
                rank = 0,
                blockType = DashboardBlockType.FeatureCard,
                cardSize = size,
                responsiveLayout = DashboardResponsiveLayout(DashboardBreakpointLayout(DashboardLayoutFlow.Stack)),
            ),
        )

    @NativeCoroutines
    suspend fun createSection(): String = createBlock(defaultBlock(DashboardBlockType.VerticalSection))

    @NativeCoroutines
    suspend fun createOverviewSection(kind: DashboardOverviewKind): String =
        createBlock(overviewBlock(kind, newDashboardId()))

    @NativeCoroutines
    suspend fun saveOverviewPreferences(
        preferences: DashboardOverviewPreferences,
        confirmSafetyExclusions: Boolean,
    ) {
        mutate {
            preferences.requireValid()
            val old = activeDashboard()?.overviewPreferences ?: error("Dashboard not found")
            val previous = old.attention
            val next = preferences.attention
            val newlyExcludedCategories = next.excludedCategories - previous.excludedCategories.toSet()
            val newlyExcludedEntities =
                next.excludedEntities.map { it.identity }.toSet() -
                    previous.excludedEntities.map { it.identity }.toSet()
            require(
                confirmSafetyExclusions ||
                    (
                        newlyExcludedCategories.all { it == DashboardAttentionCategory.LowBattery } &&
                            newlyExcludedEntities.isEmpty()
                    ),
            ) {
                "Confirm that excluded safety alerts will not be shown"
            }
            updateDraft { it.copy(overviewPreferences = preferences) }
        }
    }

    private fun overviewReference(entityId: String): DashboardOverviewEntityRef {
        val entity = dynamicResolved[entityId] ?: error("Entity is not available for selection")
        return DashboardOverviewEntityRef(entity.dynamicIdentity(), entityId)
    }

    @NativeCoroutines
    suspend fun addOverviewFavourite(entityId: String) {
        mutate {
            val ref = overviewReference(entityId)
            require(factory.canRender(entityId) || entityId.startsWith("scene.") || entityId.startsWith("script.")) {
                "This entity cannot be added to favourites"
            }
            updateDraft { dashboard ->
                val prefs = dashboard.overviewPreferences
                if (prefs.favourites.any { it.identity == ref.identity }) {
                    dashboard
                } else {
                    dashboard.copy(overviewPreferences = prefs.copy(favourites = prefs.favourites + ref))
                }
            }
        }
    }

    @NativeCoroutines
    suspend fun removeOverviewFavourite(identity: String) {
        mutate {
            updateDraft { dashboard ->
                dashboard.copy(
                    overviewPreferences =
                        dashboard.overviewPreferences.copy(
                            favourites = dashboard.overviewPreferences.favourites.filterNot { it.identity == identity },
                        ),
                )
            }
        }
    }

    @NativeCoroutines
    suspend fun moveOverviewFavourite(
        identity: String,
        direction: Int,
    ) {
        mutate {
            updateDraft { dashboard ->
                val prefs = dashboard.overviewPreferences
                val list = prefs.favourites.toMutableList()
                val index = list.indexOfFirst { it.identity == identity }
                val target = index + direction.coerceIn(-1, 1)
                if (index < 0 || target !in list.indices || target == index) {
                    dashboard
                } else {
                    val item = list.removeAt(index)
                    list.add(target, item)
                    dashboard.copy(overviewPreferences = prefs.copy(favourites = list))
                }
            }
        }
    }

    @NativeCoroutines
    suspend fun setOverviewBatteryThreshold(value: Double) {
        require(value.isFinite() && value in 0.0..100.0)
        mutate {
            updateDraft { dashboard ->
                val prefs = dashboard.overviewPreferences
                dashboard.copy(
                    overviewPreferences =
                        prefs.copy(
                            attention = prefs.attention.copy(lowBatteryThresholdPercent = value),
                        ),
                )
            }
        }
    }

    @NativeCoroutines
    suspend fun setOverviewGlanceCategoryExcluded(
        category: DashboardGlanceCategory,
        excluded: Boolean,
    ) {
        mutate {
            updateDraft { dashboard ->
                val prefs = dashboard.overviewPreferences
                val categories =
                    prefs.glance.excludedCategories.filterNot { it == category } +
                        if (excluded) listOf(category) else emptyList()
                dashboard.copy(
                    overviewPreferences = prefs.copy(glance = prefs.glance.copy(excludedCategories = categories)),
                )
            }
        }
    }

    @NativeCoroutines
    suspend fun setOverviewAttentionCategoryExcluded(
        category: DashboardAttentionCategory,
        excluded: Boolean,
        confirmed: Boolean,
    ) {
        mutate {
            require(!excluded || category == DashboardAttentionCategory.LowBattery || confirmed) {
                "Confirm that excluded safety alerts will not be shown"
            }
            updateDraft { dashboard ->
                val prefs = dashboard.overviewPreferences
                val categories =
                    prefs.attention.excludedCategories.filterNot { it == category } +
                        if (excluded) listOf(category) else emptyList()
                dashboard.copy(
                    overviewPreferences = prefs.copy(attention = prefs.attention.copy(excludedCategories = categories)),
                )
            }
        }
    }

    @NativeCoroutines
    suspend fun setOverviewTemperatureSource(
        areaId: String,
        entityId: String?,
    ) {
        mutate {
            val ref = entityId?.let(::overviewReference)
            if (ref != null) {
                val sourceId = requireNotNull(entityId)
                val entity = requireNotNull(dynamicResolved[sourceId])
                require(entity.area?.id == areaId) { "Temperature source must be in the room" }
                require(
                    sourceId.startsWith("climate.") ||
                        (
                            sourceId.startsWith("sensor.") &&
                                (entity.state.attributes["device_class"] as? JsonPrimitive)?.content == "temperature"
                        ),
                ) {
                    "Select a temperature sensor or thermostat"
                }
            }
            updateDraft { dashboard ->
                val prefs = dashboard.overviewPreferences
                val sources =
                    if (ref == null) {
                        prefs.glance.temperatureSourcesByArea - areaId
                    } else {
                        prefs.glance.temperatureSourcesByArea + (areaId to ref)
                    }
                dashboard.copy(
                    overviewPreferences = prefs.copy(glance = prefs.glance.copy(temperatureSourcesByArea = sources)),
                )
            }
        }
    }

    @NativeCoroutines
    suspend fun setOverviewGlanceEntityExcluded(
        entityId: String,
        excluded: Boolean,
    ) {
        mutate {
            val ref = overviewReference(entityId)
            updateDraft { dashboard ->
                val prefs = dashboard.overviewPreferences
                val refs =
                    prefs.glance.excludedEntities.filterNot { it.identity == ref.identity } +
                        if (excluded) listOf(ref) else emptyList()
                dashboard.copy(overviewPreferences = prefs.copy(glance = prefs.glance.copy(excludedEntities = refs)))
            }
        }
    }

    @NativeCoroutines
    suspend fun setOverviewAttentionEntityExcluded(
        entityId: String,
        excluded: Boolean,
        confirmed: Boolean,
    ) {
        mutate {
            require(!excluded || confirmed) { "Confirm that excluded alerts will not be shown" }
            val ref = overviewReference(entityId)
            updateDraft { dashboard ->
                val prefs = dashboard.overviewPreferences
                val refs =
                    prefs.attention.excludedEntities.filterNot { it.identity == ref.identity } +
                        if (excluded) listOf(ref) else emptyList()
                dashboard.copy(
                    overviewPreferences = prefs.copy(attention = prefs.attention.copy(excludedEntities = refs)),
                )
            }
        }
    }

    @NativeCoroutines
    suspend fun removeOverviewEntityExclusion(
        identity: String,
        attention: Boolean,
    ) {
        mutate {
            updateDraft { dashboard ->
                val prefs = dashboard.overviewPreferences
                dashboard.copy(
                    overviewPreferences =
                        if (attention) {
                            prefs.copy(
                                attention =
                                    prefs.attention.copy(
                                        excludedEntities =
                                            prefs.attention.excludedEntities.filterNot {
                                                it.identity ==
                                                    identity
                                            },
                                    ),
                            )
                        } else {
                            prefs.copy(
                                glance =
                                    prefs.glance.copy(
                                        excludedEntities =
                                            prefs.glance.excludedEntities.filterNot {
                                                it.identity ==
                                                    identity
                                            },
                                    ),
                            )
                        },
                )
            }
        }
    }

    @NativeCoroutines
    suspend fun addOverviewOpeningPair(
        contactId: String,
        coverId: String,
    ) {
        mutate {
            require(dynamicResolved[contactId]?.state?.let(::overviewOpeningKind) == OverviewOpeningKind.Contact)
            require(dynamicResolved[coverId]?.state?.let(::overviewOpeningKind) == OverviewOpeningKind.Cover)
            val pair = DashboardOpeningPair(newDashboardId(), overviewReference(contactId), overviewReference(coverId))
            updateDraft { dashboard ->
                val prefs = dashboard.overviewPreferences
                val changed = prefs.copy(glance = prefs.glance.copy(openingPairs = prefs.glance.openingPairs + pair))
                changed.requireValid()
                dashboard.copy(overviewPreferences = changed)
            }
        }
    }

    @NativeCoroutines
    suspend fun removeOverviewOpeningPair(pairId: String) {
        mutate {
            updateDraft { dashboard ->
                val prefs = dashboard.overviewPreferences
                dashboard.copy(
                    overviewPreferences =
                        prefs.copy(
                            glance =
                                prefs.glance.copy(
                                    openingPairs =
                                        prefs.glance.openingPairs.filterNot {
                                            it.id ==
                                                pairId
                                        },
                                ),
                        ),
                )
            }
        }
    }

    fun newDynamicBlock(
        kind: DashboardDynamicSourceKind,
        areaId: String?,
    ): DashboardDynamicBlockDefinition =
        DashboardDynamicBlockDefinition(
            source = DashboardDynamicSource(kind, if (kind == DashboardDynamicSourceKind.Room) areaId else null),
            presentation =
                if (kind ==
                    DashboardDynamicSourceKind.Rooms
                ) {
                    DashboardDynamicPresentation.RoomSummaries
                } else {
                    DashboardDynamicPresentation.Standard
                },
            roomDesign = DashboardRoomDesign.Ledger,
            roomLayout = if (kind == DashboardDynamicSourceKind.Rooms) defaultDynamicRoomLayout() else null,
        )

    @NativeCoroutines
    suspend fun saveDynamicBlock(
        blockId: String?,
        definition: DashboardDynamicBlockDefinition,
    ): String =
        mutate {
            definition.requireValid()
            // Reconcile source-specific choices without discarding edits made after choosing the new source.
            val existing = blockId?.let { id -> activeDashboard()?.allBlocks()?.firstOrNull { it.id == id } }
            require(blockId == null || existing?.dynamicDefinition != null) { "Dynamic block not found" }
            val reconciled =
                if (existing != null && existing.dynamicDefinition?.source != definition.source) {
                    val matching =
                        dynamicComposer.compose(
                            "reconcile:$blockId",
                            definition.copy(overrides = DashboardDynamicOverrides()),
                        )
                    val identities = matching.entities.flatMap { listOf(it.identity, it.entityId) }.toSet()
                    val rooms =
                        when (definition.source.kind) {
                            DashboardDynamicSourceKind.Rooms -> matching.rooms.mapTo(mutableSetOf()) { it.areaId }
                            DashboardDynamicSourceKind.Room -> setOfNotNull(definition.source.areaId)
                            DashboardDynamicSourceKind.Category -> emptySet()
                            DashboardDynamicSourceKind.Unassigned -> emptySet()
                        }
                    val overrides = definition.overrides
                    definition.copy(
                        overrides =
                            overrides.copy(
                                favoriteEntities = overrides.favoriteEntities.filter { it in identities },
                                hiddenEntities = overrides.hiddenEntities.filter { it in identities },
                                entityOrder = overrides.entityOrder.filter { it in identities },
                                presentationOverrides = overrides.presentationOverrides.filterKeys { it in identities },
                                roomOverrides = overrides.roomOverrides.filterKeys { it in rooms },
                                hiddenRooms =
                                    if (definition.source.kind ==
                                        DashboardDynamicSourceKind.Rooms
                                    ) {
                                        overrides.hiddenRooms.filter { it in rooms }
                                    } else {
                                        emptyList()
                                    },
                                roomOrder =
                                    if (definition.source.kind ==
                                        DashboardDynamicSourceKind.Rooms
                                    ) {
                                        overrides.roomOrder.filter { it in rooms }
                                    } else {
                                        emptyList()
                                    },
                            ),
                    )
                } else {
                    definition
                }
            val canonical = reconciled.canonicalized()
            val title = dynamicComposer.compose(blockId ?: "preview", canonical).title
            if (blockId == null) {
                createBlock(
                    DashboardContainerDefinition(
                        id = newDashboardId(),
                        title = title,
                        rank = 0,
                        dynamicDefinition = canonical,
                        responsiveLayout =
                            DashboardResponsiveLayout(
                                DashboardBreakpointLayout(DashboardLayoutFlow.Wrap, 2),
                            ),
                    ),
                )
            } else {
                updateDraft { dashboard ->
                    dashboard
                        .updateBlock(blockId) { it.copy(title = title, dynamicDefinition = canonical) }
                        .also { it.requireValidDynamicLayoutNesting() }
                }
                blockId
            }
        } ?: ""

    fun previewDynamicBlock(
        blockId: String,
        definition: DashboardDynamicBlockDefinition,
    ): DashboardDynamicBlockUiState {
        val structure = dynamicComposer.compose("preview:$blockId", definition)
        val cards =
            dynamicPreviewProjector
                .project(
                    structure.items,
                    dynamicResolved,
                    emptyMap(),
                ).associateBy { it.itemId }
        return dynamicComposer.present(
            structure,
            cards,
            dynamicResolved,
            homeAssistantRepository.connectionState.value !is ConnectionState.Connected,
            activeDashboard()?.allBlocks()?.firstOrNull { it.id == blockId }?.cardSize ?: DashboardCardSize.Small,
        )
    }

    fun roomDetails(
        blockId: String,
        areaId: String,
    ): DashboardDynamicBlockUiState? {
        val block = activeDashboard()?.allBlocks()?.firstOrNull { it.id == blockId } ?: return null
        val definition = block.dynamicDefinition ?: return null
        if (definition.source.kind == DashboardDynamicSourceKind.Rooms &&
            areaId in definition.overrides.hiddenRooms
        ) {
            return null
        }
        val details =
            definition.copy(
                source = DashboardDynamicSource(DashboardDynamicSourceKind.Room, areaId),
                presentation = DashboardDynamicPresentation.Detailed,
            )
        val structure = dynamicComposer.compose("details:$blockId:$areaId", details)
        dynamicDetailItems[blockId] = structure.items
        val cards =
            dynamicPreviewProjector
                .project(
                    structure.items,
                    dynamicResolved,
                    actions.value,
                ).associateBy { it.itemId }
        return dynamicComposer.present(
            structure,
            cards,
            dynamicResolved,
            homeAssistantRepository.connectionState.value !is ConnectionState.Connected,
            block.cardSize,
        )
    }

    fun turnOffDynamicLights(blockId: String) {
        if (editSession.value != null ||
            homeAssistantRepository.connectionState.value !is ConnectionState.Connected
        ) {
            return
        }
        val definition = activeDashboard()?.allBlocks()?.firstOrNull { it.id == blockId }?.dynamicDefinition ?: return
        if (!definition.aggregateActions || definition.source.kind != DashboardDynamicSourceKind.Category ||
            definition.source.domain != "light"
        ) {
            return
        }
        val entities = currentEntities()
        dynamicComposer
            .compose(blockId, definition)
            .items
            .filter {
                domain(it.entityId) == "light" &&
                    entities[it.entityId]?.state?.state == "on"
            }.forEach { setPower(it.id, false) }
    }

    @NativeCoroutines
    @Deprecated("Use createSection")
    suspend fun createCollapsibleHeaderSection(): String = createSection()

    @NativeCoroutines
    suspend fun createSectionBlock(
        sectionId: String,
        type: DashboardBlockType,
    ): String? =
        mutate {
            val child = defaultBlock(type)
            updateDraft { dashboard ->
                dashboard.updateBlock(sectionId) { section ->
                    require(section.blockType.isSection) { "Block is not a Section" }
                    val ordered = section.children.sortedBy { it.rank }
                    section.copy(children = normalizeBlockList(ordered + child))
                }
            }
            child.id
        }

    @NativeCoroutines
    suspend fun updateBlockSettings(
        blockId: String,
        title: String?,
        subtitle: String?,
        rows: Int,
        columns: Int,
        flow: DashboardCollectionFlow,
        cardSize: DashboardCardSize,
        visibleRows: Int,
        headingSize: DashboardHeadingSize,
    ): Boolean =
        mutate {
            updateBlockDraft(blockId) {
                val normalizedTitle = normalizeTitle(title)
                require(!it.isCollapsible || normalizedTitle != null) { "A collapsible block needs a title" }
                it.copy(
                    title = normalizedTitle,
                    subtitle = normalizeTitle(subtitle),
                    gridRows = rows.coerceIn(1, 3),
                    gridColumns = columns.coerceIn(1, 3),
                    collectionFlow = flow,
                    cardSize = cardSize,
                    visibleRows = visibleRows.coerceIn(1, 3),
                    headingSize = headingSize,
                    isCollapsible = it.isCollapsible,
                )
            }
            true
        } ?: false

    @NativeCoroutines
    suspend fun updateSectionLayout(
        blockId: String,
        axis: DashboardSectionAxis,
        horizontalMode: DashboardSectionHorizontalMode,
        fixedBlockCount: Int,
        narrowLayout: DashboardSectionNarrowLayout,
    ): Boolean =
        mutate {
            updateDraft { dashboard ->
                val section = dashboard.allBlocks().firstOrNull { it.id == blockId } ?: error("Section not found")
                require(section.isSection()) { "Block is not a Section" }
                val capacity = fixedBlockCount.coerceIn(1, 3)
                val phone =
                    if (axis == DashboardSectionAxis.Vertical || narrowLayout == DashboardSectionNarrowLayout.Stack) {
                        DashboardBreakpointLayout(DashboardLayoutFlow.Stack)
                    } else {
                        DashboardBreakpointLayout(DashboardLayoutFlow.HorizontalScroll, capacity.coerceIn(1, 2))
                    }
                val tablet =
                    if (axis == DashboardSectionAxis.Vertical) {
                        DashboardBreakpointLayout(DashboardLayoutFlow.Stack)
                    } else {
                        DashboardBreakpointLayout(
                            flow =
                                if (horizontalMode == DashboardSectionHorizontalMode.Scroll) {
                                    DashboardLayoutFlow.HorizontalScroll
                                } else {
                                    DashboardLayoutFlow.Wrap
                                },
                            itemsAcross = capacity,
                        )
                    }
                val updated =
                    dashboard.updateBlock(blockId) {
                        it.asCanonicalSection().copy(
                            sectionAxis = axis,
                            sectionHorizontalMode = horizontalMode,
                            sectionFixedBlockCount = capacity,
                            sectionNarrowLayout = narrowLayout,
                            responsiveLayout =
                                DashboardResponsiveLayout(
                                    phone = phone,
                                    smallTablet = phone.overrideTo(tablet),
                                ),
                        )
                    }
                updated.requireNoConflictingNestedSectionScroll()
                updated
            }
            true
        } ?: false

    @NativeCoroutines
    suspend fun updateBreakpointLayout(
        blockId: String,
        windowClass: DashboardWindowClass,
        flow: DashboardLayoutFlow?,
        itemsAcross: Int?,
    ): Boolean =
        mutate {
            updateDraft { dashboard ->
                val updated =
                    dashboard.updateBlock(blockId) { block ->
                        val current = block.effectiveResponsiveLayout()
                        val next =
                            when (windowClass) {
                                DashboardWindowClass.Narrow -> {
                                    val requiredFlow = requireNotNull(flow) { "Phone flow is required" }
                                    val requiredAcross =
                                        requireNotNull(itemsAcross) { "Phone items across is required" }
                                    current.copy(
                                        phone =
                                            DashboardBreakpointLayout(
                                                requiredFlow,
                                                requiredFlow.normalizedAcross(requiredAcross),
                                            ),
                                    )
                                }

                                DashboardWindowClass.Regular -> {
                                    current.copy(
                                        smallTablet =
                                            DashboardBreakpointOverride(
                                                flow = flow,
                                                itemsAcross = itemsAcross,
                                            ).takeUnless { it.flow == null && it.itemsAcross == null },
                                    )
                                }

                                DashboardWindowClass.Wide -> {
                                    current.copy(
                                        largeTablet =
                                            DashboardBreakpointOverride(
                                                flow = flow,
                                                itemsAcross = itemsAcross,
                                            ).takeUnless { it.flow == null && it.itemsAcross == null },
                                    )
                                }
                            }
                        block
                            .copy(
                                responsiveLayout = next,
                            ).also(DashboardContainerDefinition::requireValidResponsiveLayout)
                    }
                updated.requireNoConflictingNestedSectionScroll()
                updated
            }
            true
        } ?: false

    @NativeCoroutines
    suspend fun resetBreakpointLayoutOverride(
        blockId: String,
        windowClass: DashboardWindowClass,
    ): Boolean =
        mutate {
            require(windowClass != DashboardWindowClass.Narrow) { "Phone layout cannot inherit" }
            updateDraft { dashboard ->
                val updated =
                    dashboard.updateBlock(blockId) { block ->
                        val current = block.effectiveResponsiveLayout()
                        block
                            .copy(
                                responsiveLayout =
                                    when (windowClass) {
                                        DashboardWindowClass.Regular -> current.copy(smallTablet = null)
                                        DashboardWindowClass.Wide -> current.copy(largeTablet = null)
                                        DashboardWindowClass.Narrow -> current
                                    },
                            ).also(DashboardContainerDefinition::requireValidResponsiveLayout)
                    }
                updated.requireNoConflictingNestedSectionScroll()
                updated
            }
            true
        } ?: false

    @NativeCoroutines
    suspend fun updateGridCapacity(
        blockId: String,
        capacity: Int,
    ): Boolean =
        mutate {
            require(capacity in 1..9) { "Card Grid capacity must be between 1 and 9" }
            updateBlockDraft(blockId) { block ->
                require(block.blockType == DashboardBlockType.CardGrid) { "Block is not a Card Grid" }
                block.copy(gridCapacity = capacity)
            }
            true
        } ?: false

    private fun DashboardContainerDefinition.isSection(): Boolean = blockType.isSection

    private fun DashboardContainerDefinition.asCanonicalSection(): DashboardContainerDefinition =
        if (blockType == DashboardBlockType.BlockGroup) {
            val childCount = children.size
            copy(
                blockType = DashboardBlockType.HorizontalSection,
                sectionAxis = DashboardSectionAxis.Horizontal,
                sectionHorizontalMode =
                    if (childCount in
                        1..3
                    ) {
                        DashboardSectionHorizontalMode.Fixed
                    } else {
                        DashboardSectionHorizontalMode.Scroll
                    },
                sectionFixedBlockCount = childCount.coerceIn(1, 3),
                sectionNarrowLayout = DashboardSectionNarrowLayout.Stack,
                responsiveLayout =
                    DashboardResponsiveLayout(
                        phone = DashboardBreakpointLayout(DashboardLayoutFlow.Stack),
                        smallTablet =
                            DashboardBreakpointOverride(
                                flow = DashboardLayoutFlow.Wrap,
                                itemsAcross = childCount.coerceIn(1, 4),
                            ),
                    ),
            )
        } else {
            canonicalSectionIdentity()
        }

    @NativeCoroutines
    suspend fun updateBlockCollapsible(
        blockId: String,
        enabled: Boolean,
    ) {
        mutate {
            updateBlockDraft(blockId) { block ->
                require(block.blockType != DashboardBlockType.Heading) { "Heading cannot collapse" }
                require(!enabled || !block.title.isNullOrBlank()) { "A collapsible block needs a title" }
                block.copy(isCollapsible = enabled)
            }
        }
    }

    @NativeCoroutines
    suspend fun updateHeaderAction(
        blockId: String,
        entityId: String?,
        action: DashboardHeaderActionType,
        label: String?,
    ) {
        mutate {
            updateBlockDraft(blockId) {
                val headerAction =
                    entityId?.trim()?.takeIf(String::isNotEmpty)?.let { target ->
                        require(
                            action.supports(target.substringBefore('.')),
                        ) { "Action is not supported by this entity" }
                        DashboardHeaderAction(target, action, normalizeTitle(label))
                    }
                it.copy(
                    headerItems =
                        headerAction
                            ?.let { legacy ->
                                listOf(
                                    DashboardHeaderItem(
                                        newDashboardId(),
                                        legacy.entityId,
                                        DashboardHeaderItemKind.Action,
                                        legacy.action,
                                        legacy.label,
                                    ),
                                )
                            }.orEmpty(),
                    headerAction = null,
                )
            }
        }
    }

    @NativeCoroutines
    suspend fun updateHeaderPresentation(
        blockId: String,
        icon: String?,
    ) {
        mutate {
            updateBlockDraft(blockId) {
                it.copy(headerIcon = normalizeTitle(icon))
            }
        }
    }

    @NativeCoroutines
    suspend fun updateHeaderItems(
        blockId: String,
        items: List<DashboardHeaderItem>,
    ) {
        require(items.size <= DASHBOARD_HEADER_ITEM_LIMIT) {
            "A block supports at most $DASHBOARD_HEADER_ITEM_LIMIT header items"
        }
        require(items.map(DashboardHeaderItem::id).distinct().size == items.size) { "Header item IDs must be unique" }
        items.forEach { item ->
            require(item.entityId.isNotBlank()) { "Header item entity is required" }
            when (item.kind) {
                DashboardHeaderItemKind.Status -> {
                    require(item.action == null) { "Status items cannot perform actions" }
                }

                DashboardHeaderItemKind.Action -> {
                    val action = requireNotNull(item.action) { "Action items require an action" }
                    require(
                        action.supports(item.entityId.substringBefore('.')),
                    ) { "Action is not supported by this entity" }
                }
            }
        }
        checkNotNull(
            mutate {
                updateBlockDraft(blockId) {
                    it.copy(
                        headerItems =
                            items.map { item ->
                                item.copy(label = normalizeTitle(item.label))
                            },
                        headerAction = null,
                    )
                }
            },
        ) { operationError.value ?: "Header controls could not be updated" }
    }

    @NativeCoroutines
    suspend fun addHeaderItem(
        blockId: String,
        entityId: String,
        kind: DashboardHeaderItemKind,
        action: DashboardHeaderActionType? = null,
        label: String? = null,
    ) {
        val current =
            activeDashboard()
                ?.allBlocks()
                ?.firstOrNull { it.id == blockId }
                ?.effectiveHeaderItems()
                .orEmpty()
        updateHeaderItems(
            blockId,
            current +
                DashboardHeaderItem(
                    id = newDashboardId(),
                    entityId = entityId,
                    kind = kind,
                    action = action,
                    label = label,
                ),
        )
    }

    @NativeCoroutines
    suspend fun updateHeaderItem(
        blockId: String,
        itemId: String,
        entityId: String,
        kind: DashboardHeaderItemKind,
        action: DashboardHeaderActionType? = null,
        label: String? = null,
    ) {
        val items =
            activeDashboard()
                ?.allBlocks()
                ?.firstOrNull { it.id == blockId }
                ?.effectiveHeaderItems()
                .orEmpty()
        require(items.any { it.id == itemId }) { "Header item not found" }
        updateHeaderItems(
            blockId,
            items.map { item ->
                if (item.id ==
                    itemId
                ) {
                    item.copy(entityId = entityId, kind = kind, action = action, label = label)
                } else {
                    item
                }
            },
        )
    }

    @NativeCoroutines
    suspend fun removeHeaderItem(
        blockId: String,
        itemId: String,
    ) {
        val items =
            activeDashboard()
                ?.allBlocks()
                ?.firstOrNull { it.id == blockId }
                ?.effectiveHeaderItems()
                .orEmpty()
        updateHeaderItems(blockId, items.filterNot { it.id == itemId })
    }

    @NativeCoroutines
    suspend fun moveHeaderItem(
        blockId: String,
        itemId: String,
        offset: Int,
    ) {
        val items =
            activeDashboard()
                ?.allBlocks()
                ?.firstOrNull { it.id == blockId }
                ?.effectiveHeaderItems()
                .orEmpty()
                .toMutableList()
        val from = items.indexOfFirst { it.id == itemId }
        require(from >= 0) { "Header item not found" }
        val to = (from + offset).coerceIn(0, items.lastIndex)
        if (from != to) updateHeaderItems(blockId, items.apply { add(to, removeAt(from)) })
    }

    fun triggerHeaderAction(blockId: String) {
        if (editSession.value != null) return
        val action =
            activeDashboard()
                ?.allBlocks()
                ?.firstOrNull { it.id == blockId }
                ?.effectiveHeaderItems()
                ?.firstOrNull { it.kind == DashboardHeaderItemKind.Action }
                ?: return
        viewModelScope.launch {
            runCatching {
                homeAssistantRepository.executeService(
                    dispatcher.serviceCall(action.entityId, requireNotNull(action.action)),
                )
            }.onFailure { operationError.value = it.message ?: "Action failed" }
        }
    }

    fun triggerHeaderItem(
        blockId: String,
        itemId: String,
    ) {
        if (editSession.value != null) return
        val item =
            activeDashboard()
                ?.allBlocks()
                ?.firstOrNull { it.id == blockId }
                ?.effectiveHeaderItems()
                ?.firstOrNull { it.id == itemId && it.kind == DashboardHeaderItemKind.Action }
                ?: return
        viewModelScope.launch {
            runCatching {
                homeAssistantRepository.executeService(
                    dispatcher.serviceCall(item.entityId, requireNotNull(item.action)),
                )
            }.onFailure { operationError.value = it.message ?: "Action failed" }
        }
    }

    @NativeCoroutines
    suspend fun isBlockCollapsed(blockId: String): Boolean {
        val instanceId = activeInstanceId.value ?: return false
        val dashboardId = activeDashboard()?.id ?: return false
        return collapseStore.isCollapsed(instanceId, dashboardId, blockId)
    }

    @NativeCoroutines
    suspend fun setBlockCollapsed(
        blockId: String,
        collapsed: Boolean,
    ) {
        val instanceId = activeInstanceId.value ?: return
        val dashboardId = activeDashboard()?.id ?: return
        collapseStore.setCollapsed(instanceId, dashboardId, blockId, collapsed)
    }

    private suspend fun createBlock(block: DashboardContainerDefinition): String =
        mutate {
            updateDraft { dashboard ->
                val rank = dashboard.containers.maxOfOrNull { it.rank }?.plus(DASHBOARD_RANK_STEP) ?: 0L
                dashboard.copy(containers = dashboard.containers + block.copy(rank = rank)).also {
                    it.requireValidDynamicLayoutNesting()
                }
            }
            block.id
        } ?: ""

    private fun defaultBlock(type: DashboardBlockType): DashboardContainerDefinition =
        when (type) {
            DashboardBlockType.Heading -> {
                DashboardContainerDefinition(
                    id = newDashboardId(),
                    title = "Heading",
                    rank = 0,
                    blockType = type,
                    headingSize = DashboardHeadingSize.Medium,
                )
            }

            DashboardBlockType.CardGrid -> {
                DashboardContainerDefinition(
                    id = newDashboardId(),
                    rank = 0,
                    blockType = type,
                    gridRows = 1,
                    gridColumns = 2,
                    gridCapacity = 2,
                    responsiveLayout =
                        DashboardResponsiveLayout(
                            DashboardBreakpointLayout(DashboardLayoutFlow.Wrap, 2),
                        ),
                )
            }

            DashboardBlockType.CardCollection -> {
                DashboardContainerDefinition(
                    id = newDashboardId(),
                    rank = 0,
                    blockType = type,
                    collectionFlow = DashboardCollectionFlow.Expand,
                    cardSize = DashboardCardSize.Small,
                    gridColumns = 2,
                    visibleRows = 2,
                    responsiveLayout =
                        DashboardResponsiveLayout(
                            DashboardBreakpointLayout(DashboardLayoutFlow.Wrap, 2),
                        ),
                )
            }

            DashboardBlockType.FeatureCard -> {
                DashboardContainerDefinition(
                    id = newDashboardId(),
                    rank = 0,
                    blockType = type,
                    cardSize = DashboardCardSize.Medium,
                    responsiveLayout = DashboardResponsiveLayout(DashboardBreakpointLayout(DashboardLayoutFlow.Stack)),
                )
            }

            DashboardBlockType.BlockGroup -> {
                DashboardContainerDefinition(
                    id = newDashboardId(),
                    rank = 0,
                    blockType = DashboardBlockType.HorizontalSection,
                    sectionAxis = DashboardSectionAxis.Horizontal,
                    sectionHorizontalMode = DashboardSectionHorizontalMode.Fixed,
                    sectionFixedBlockCount = 2,
                    responsiveLayout =
                        DashboardResponsiveLayout(
                            phone = DashboardBreakpointLayout(DashboardLayoutFlow.Stack),
                            smallTablet = DashboardBreakpointOverride(flow = DashboardLayoutFlow.Wrap, itemsAcross = 2),
                        ),
                    children =
                        listOf(
                            DashboardContainerDefinition(
                                id = newDashboardId(),
                                rank = 0,
                                blockType = DashboardBlockType.CardGrid,
                                gridColumns = 1,
                                gridCapacity = 1,
                                responsiveLayout =
                                    DashboardResponsiveLayout(
                                        DashboardBreakpointLayout(DashboardLayoutFlow.Wrap),
                                    ),
                            ),
                            DashboardContainerDefinition(
                                id = newDashboardId(),
                                rank = DASHBOARD_RANK_STEP,
                                blockType = DashboardBlockType.FeatureCard,
                                gridColumns = 1,
                                responsiveLayout =
                                    DashboardResponsiveLayout(
                                        DashboardBreakpointLayout(DashboardLayoutFlow.Stack),
                                    ),
                            ),
                        ),
                )
            }

            DashboardBlockType.HorizontalSection -> {
                DashboardContainerDefinition(
                    id = newDashboardId(),
                    rank = 0,
                    blockType = type,
                    sectionAxis = DashboardSectionAxis.Horizontal,
                    sectionHorizontalMode = DashboardSectionHorizontalMode.Fixed,
                    responsiveLayout =
                        DashboardResponsiveLayout(
                            DashboardBreakpointLayout(DashboardLayoutFlow.Wrap, 2),
                        ),
                )
            }

            DashboardBlockType.VerticalSection,
            DashboardBlockType.CollapsibleHeaderSection,
            -> {
                DashboardContainerDefinition(
                    id = newDashboardId(),
                    rank = 0,
                    blockType = DashboardBlockType.VerticalSection,
                    responsiveLayout = DashboardResponsiveLayout(DashboardBreakpointLayout(DashboardLayoutFlow.Stack)),
                )
            }
        }

    @NativeCoroutines
    suspend fun createDashboardBlock(type: DashboardBlockType): String =
        when (type) {
            DashboardBlockType.Heading -> {
                createHeading("Heading", null, DashboardHeadingSize.Medium)
            }

            DashboardBlockType.CardGrid -> {
                createCardGrid(null, 1, 2)
            }

            DashboardBlockType.CardCollection -> {
                createCardCollection(null, DashboardCollectionFlow.Expand, DashboardCardSize.Small, 2, 2)
            }

            DashboardBlockType.FeatureCard -> {
                createFeatureCard(DashboardCardSize.Medium)
            }

            DashboardBlockType.BlockGroup -> {
                createSection()
            }

            DashboardBlockType.CollapsibleHeaderSection -> {
                createSection()
            }

            DashboardBlockType.VerticalSection, DashboardBlockType.HorizontalSection -> {
                createBlock(defaultBlock(type))
            }
        }

    @NativeCoroutines
    suspend fun duplicateContainerLayout(containerId: String): String =
        mutate {
            var duplicateId = ""
            updateDraft { dashboard ->
                val original =
                    dashboard.allBlocks().firstOrNull { it.id == containerId } ?: error("Container not found")
                val parentId = dashboard.directParentId(containerId)
                requireEditableSiblingParent(dashboard, parentId)
                val duplicate = duplicateLayout(original)
                duplicateId = duplicate.id
                dashboard.updateSiblingBlocks(parentId) { siblings ->
                    val index = siblings.indexOfFirst { it.id == containerId }
                    require(index >= 0) { "Container not found" }
                    siblings.toMutableList().apply { add(index + 1, duplicate) }
                }
            }
            duplicateId
        } ?: ""

    @NativeCoroutines
    suspend fun renameContainer(
        containerId: String,
        title: String?,
    ) {
        mutate {
            updateContainerDraft(containerId) {
                val normalizedTitle = normalizeTitle(title)
                require(!it.isCollapsible || normalizedTitle != null) { "A collapsible block needs a title" }
                it.copy(title = normalizedTitle)
            }
        }
    }

    @NativeCoroutines
    suspend fun deleteContainer(containerId: String) {
        mutate {
            updateDraft { dashboard ->
                require(dashboard.allBlocks().any { it.id == containerId }) { "Container not found" }
                val parentId = dashboard.directParentId(containerId)
                dashboard.updateSiblingBlocks(parentId) { siblings -> siblings.filterNot { it.id == containerId } }
            }
        }
    }

    /** Moves a block into a root or Section position. */
    @NativeCoroutines
    open suspend fun moveBlockToParent(
        blockId: String,
        parentId: String?,
        beforeBlockId: String?,
    ) {
        mutate {
            updateDraft { dashboard ->
                dashboard.moveBlockToParent(blockId, parentId, beforeBlockId)
            }
        }
    }

    @NativeCoroutines
    suspend fun moveBlockIntoSection(
        blockId: String,
        sectionId: String,
    ) {
        moveBlockToParent(blockId, sectionId, null)
    }

    @NativeCoroutines
    suspend fun moveBlockOutOfSection(blockId: String) {
        mutate {
            updateDraft { dashboard ->
                val sectionId = dashboard.directParentId(blockId) ?: error("Block is not inside a section")
                val section = dashboard.allBlocks().firstOrNull { it.id == sectionId } ?: error("Section not found")
                require(section.blockType.isSection) { "Block is not inside a Section" }
                val block = section.children.firstOrNull { it.id == blockId } ?: error("Block not found")
                val withoutChild =
                    dashboard.updateBlock(sectionId) { target ->
                        target.copy(children = normalizeBlockList(target.children.filterNot { it.id == blockId }))
                    }
                val sectionIndex = withoutChild.containers.sortedBy { it.rank }.indexOfFirst { it.id == sectionId }
                require(sectionIndex >= 0) { "Section must be a top-level block" }
                val ordered = withoutChild.containers.sortedBy { it.rank }.toMutableList()
                ordered.add(sectionIndex + 1, block)
                withoutChild.copy(containers = normalizeBlockList(ordered))
            }
        }
    }

    @NativeCoroutines
    suspend fun moveContainer(
        containerId: String,
        beforeContainerId: String?,
    ) {
        mutate {
            updateDraft { dashboard -> reorderBlocks(dashboard, containerId, beforeContainerId) }
        }
    }

    @NativeCoroutines
    suspend fun updateContainerLayout(
        containerId: String,
        layoutPreset: ContainerLayoutPreset,
    ) {
        mutate {
            updateContainerDraft(containerId) { it.copy(layoutPreset = layoutPreset) }
        }
    }

    @NativeCoroutines
    suspend fun updateContainerFragment(
        containerId: String,
        fragmentType: DashboardFragmentType,
    ) {
        mutate {
            updateContainerDraft(containerId) {
                it.copy(layoutPreset = fragmentType.canonicalLayoutPreset(), fragmentType = fragmentType)
            }
        }
    }

    @NativeCoroutines
    suspend fun addEntity(
        containerId: String,
        entityId: String,
    ): Unit =
        addCard(
            containerId,
            DashboardCardContentDefinition.entity(entityId, factory.defaultVariant(entityId)),
        )

    @NativeCoroutines
    suspend fun addCard(
        containerId: String,
        content: DashboardCardContentDefinition,
    ) {
        mutate {
            validateConfiguration(content)
            updateDraft { dashboard ->
                val target = dashboard.allBlocks().firstOrNull { it.id == containerId } ?: error("Container not found")
                require(target.acceptsCards()) { "This block cannot contain cards" }
                target.cardCapacity()?.let { capacity ->
                    require(target.items.size < capacity) { "${target.blockType.displayName()} is full" }
                }
                dashboard.updateBlock(containerId) {
                    it.copy(
                        items =
                            it.items +
                                DashboardItem(
                                    id = newDashboardId(),
                                    rank = it.items.size * DASHBOARD_RANK_STEP,
                                    content = content,
                                ),
                    )
                }
            }
        }
    }

    @NativeCoroutines
    suspend fun removeItem(itemId: String) {
        mutate {
            updateDraft { dashboard ->
                require(dashboard.allItems().any { it.id == itemId }) {
                    "Card not found"
                }
                dashboard.mapBlocks { container ->
                    container.copy(items = normalizeItems(container.items.filterNot { it.id == itemId }))
                }
            }
        }
    }

    @NativeCoroutines
    suspend fun moveItem(
        itemId: String,
        targetContainerId: String,
        beforeItemId: String?,
    ) {
        mutate {
            updateDraft { dashboard -> moveDraftItem(dashboard, itemId, targetContainerId, beforeItemId) }
        }
    }

    @NativeCoroutines
    suspend fun moveItemWithResult(
        itemId: String,
        targetContainerId: String,
        beforeItemId: String?,
    ): DashboardMutationResult =
        mutateDashboard {
            updateDraft { dashboard -> moveDraftItem(dashboard, itemId, targetContainerId, beforeItemId) }
            DashboardMutationResult(succeeded = true)
        }

    @NativeCoroutines
    suspend fun moveItemEarlier(itemId: String) {
        val container =
            activeDashboard()?.allBlocks()?.firstOrNull { it.items.any { item -> item.id == itemId } } ?: return
        val ordered = container.items.sortedBy { it.rank }
        val index = ordered.indexOfFirst { it.id == itemId }
        if (index > 0) moveItem(itemId, container.id, ordered[index - 1].id)
    }

    @NativeCoroutines
    suspend fun moveItemLater(itemId: String) {
        val container =
            activeDashboard()?.allBlocks()?.firstOrNull { it.items.any { item -> item.id == itemId } } ?: return
        val ordered = container.items.sortedBy { it.rank }
        val index = ordered.indexOfFirst { it.id == itemId }
        if (index >= 0 && index < ordered.lastIndex) {
            moveItem(itemId, container.id, ordered.getOrNull(index + 2)?.id)
        }
    }

    @NativeCoroutines
    suspend fun changeVariant(
        itemId: String,
        variant: CardVariant,
    ) {
        mutate {
            val item = activeItems().firstOrNull { it.id == itemId } ?: error("Card not found")
            require(factory.supports(item.entityId, variant)) { "Variant is not supported for this entity" }
            updateItemDraft(itemId) { it.withEntityVariant(variant) }
        }
    }

    @NativeCoroutines
    suspend fun updateTitle(
        itemId: String,
        title: String?,
    ) {
        mutate {
            val item = activeItems().firstOrNull { it.id == itemId } ?: error("Card not found")
            val options = item.options.copy(titleOverride = title?.trim()?.takeIf(String::isNotEmpty))
            updateItemDraft(itemId) { it.withEntityOptions(options) }
        }
    }

    fun supportedVariants(itemId: String): List<CardVariant> {
        val entityId = activeItems().firstOrNull { it.id == itemId }?.entityContent?.entityId ?: return emptyList()
        return entityVariants(entityId)
    }

    private fun currentEntities(): Map<String, ResolvedEntity> {
        val registry = homeAssistantRepository.registrySnapshot.value
        val live = homeAssistantRepository.liveEntitySnapshot.value
        if (registry.instanceId != activeInstanceId.value || live.instanceId != registry.instanceId ||
            live.generation != registry.generation || !registry.hasCompleted || !live.hasCompleted
        ) {
            return emptyMap()
        }
        return resolver.resolve(live.states, registry.entities, registry.devices, registry.areas)
    }

    fun refreshCardSources() {
        viewModelScope.launch { homeAssistantRepository.fetchRegistries() }
    }

    fun refreshOverviewScriptEligibility() {
        scriptRefreshRevision.value++
    }

    fun refreshOverviewTemperatureUnits() {
        homeAssistantRepository.refreshOverviewTemperatureContext()
    }

    fun cardDraft(itemId: String): DashboardCardDraft? =
        activeItems()
            .firstOrNull {
                it.id == itemId
            }?.canonicalizedContent()
            ?.content
            ?.toDraft()

    fun configurationError(
        draft: DashboardCardDraft,
        itemId: String,
    ): String? =
        runCatching {
            validateConfiguration(draft.content(), itemId)
        }.exceptionOrNull()?.message

    fun previewCard(draft: DashboardCardDraft): DashboardCard? =
        runCatching {
            val content = draft.content()
            DashboardCardProjector(
                factory,
            ).project(listOf(DashboardItem("preview", 0, content)), currentEntities(), emptyMap()).single()
        }.getOrNull()

    fun configurationMembers(draft: DashboardCardDraft): List<String> =
        runCatching {
            val content = draft.content()
            content.selection()?.resolveIds(currentEntities()) ?: content.dependencyIds(currentEntities())
        }.getOrDefault(emptyList())

    fun entityVariants(entityId: String): List<CardVariant> =
        factory.capabilityVariants(entityId, currentEntities()[entityId])

    private fun validateConfiguration(
        content: DashboardCardContentDefinition,
        itemId: String = "",
    ) {
        content.requireValidContent()
        val resolved = currentEntities()
        val previous = activeItems().firstOrNull { it.id == itemId }?.content
        val previousIds = previous?.dependencyIds(resolved).orEmpty()

        fun known(id: String) =
            require(id in resolved || id in previousIds) {
                "Entity $id is unavailable; choose another source"
            }
        content.dependencyIds(resolved).forEach(::known)
        content.deviceOverview?.let { device ->
            require(
                homeAssistantRepository.devices.value.any { it.id == device.deviceId } ||
                    previous?.deviceOverview?.deviceId == device.deviceId,
            ) { "Choose an available device" }
            (listOf(device.primaryEntityId) + device.supportingEntityIds).forEach { id ->
                require(resolved[id]?.device?.id == device.deviceId || (resolved[id] == null && id in previousIds)) {
                    "Selected entities must belong to this device"
                }
            }
        }
        content.groupControl?.let { group ->
            val ids =
                if (group.selection.mode ==
                    DashboardSelectionMode.HomeAssistantGroup
                ) {
                    listOfNotNull(group.selection.groupEntityId)
                } else {
                    group.selection.resolveIds(resolved)
                }
            require(
                ids.all {
                    it.substringBefore('.') in groupDomains
                },
            ) { "Group controls support lights, switches and fans; use Entities List for other domains" }
        }
        content.selection()?.takeIf { it.mode == DashboardSelectionMode.HomeAssistantGroup }?.let {
            require(
                resolved[it.groupEntityId]?.groupMembers() != null ||
                    resolved[it.groupEntityId]?.registry?.platform == "group" ||
                    previous?.selection()?.groupEntityId == it.groupEntityId,
            ) { "Choose a Home Assistant group" }
        }
        content.gauge?.let { gauge ->
            val entity = resolved[gauge.entityId]
            require(
                entity
                    ?.state
                    ?.state
                    ?.toDoubleOrNull()
                    ?.isFinite() == true ||
                    entity?.state?.attributes?.containsKey("unit_of_measurement") == true ||
                    previous?.gauge?.entityId == gauge.entityId,
            ) { "Gauge requires a numeric entity" }
        }
        content.entity?.let {
            require(
                it.variant in factory.capabilityVariants(it.entityId, resolved[it.entityId]) ||
                    previous?.entity?.variant == it.variant,
            ) { "Control is not supported by this entity" }
        }
    }

    /** One configured card adds exactly one dashboard undo snapshot. Errors retain the editor. */
    @NativeCoroutines
    suspend fun saveConfiguredCard(
        containerId: String,
        itemId: String,
        draft: DashboardCardDraft,
    ): String? =
        mutate {
            val content = draft.content()
            validateConfiguration(content, itemId)
            val id = itemId.takeIf { it.isNotEmpty() } ?: newDashboardId()
            updateDraft { dashboard ->
                val target =
                    dashboard.allBlocks().firstOrNull { it.id == containerId }
                        ?: error("Destination block no longer exists")
                require(target.acceptsCards()) { "This block cannot contain cards" }
                if (itemId.isEmpty()) {
                    target.cardCapacity()?.let { require(target.items.size < it) { "Destination block is full" } }
                    dashboard.updateBlock(containerId) {
                        it.copy(
                            items =
                                it.items + DashboardItem(id, it.items.size * DASHBOARD_RANK_STEP, content),
                        )
                    }
                } else {
                    require(target.items.any { it.id == itemId }) { "Card is no longer in this block" }
                    dashboard.updateBlock(containerId) {
                        it.copy(
                            items =
                                it.items.map { item ->
                                    if (item.id ==
                                        itemId
                                    ) {
                                        item.copy(content = content)
                                    } else {
                                        item
                                    }
                                },
                        )
                    }
                }
            }
            id
        }

    /** Adds a source-first multi-selection atomically and records one dashboard undo snapshot. */
    @NativeCoroutines
    suspend fun saveConfiguredCards(
        containerId: String,
        drafts: List<DashboardCardDraft>,
    ): List<String>? =
        mutate {
            require(drafts.isNotEmpty()) { "Choose at least one entity" }
            val contents = drafts.map { draft -> draft.content().also { validateConfiguration(it) } }
            val ids = contents.map { newDashboardId() }
            updateDraft { dashboard ->
                val target =
                    dashboard.allBlocks().firstOrNull { it.id == containerId }
                        ?: error("Destination block no longer exists")
                require(target.acceptsCards()) { "This block cannot contain cards" }
                target.cardCapacity()?.let { capacity ->
                    require(
                        target.items.size + contents.size <= capacity,
                    ) { "Destination block does not have enough space" }
                }
                dashboard.updateBlock(containerId) {
                    val start = it.items.size
                    it.copy(
                        items =
                            it.items +
                                contents.mapIndexed { index, content ->
                                    DashboardItem(ids[index], (start + index) * DASHBOARD_RANK_STEP, content)
                                },
                    )
                }
            }
            ids
        }

    fun memberPrimaryAction(
        itemId: String,
        entityId: String,
    ) = performMemberAction(itemId, entityId, DashboardAction.Primary)

    fun memberPercentage(
        itemId: String,
        entityId: String,
        value: Int,
    ) = performMemberAction(itemId, entityId, DashboardAction.SetPercentage(value))

    fun memberTemperature(
        itemId: String,
        entityId: String,
        value: Double,
    ) = performMemberAction(itemId, entityId, DashboardAction.SetTemperature(value))

    fun memberHvacMode(
        itemId: String,
        entityId: String,
        mode: String,
    ) = performMemberAction(itemId, entityId, DashboardAction.SetHvacMode(mode))

    fun memberCover(
        itemId: String,
        entityId: String,
        command: String,
    ) {
        val action =
            when (command) {
                "open" -> DashboardAction.Open
                "close" -> DashboardAction.Close
                "stop" -> DashboardAction.Stop
                else -> return
            }
        performMemberAction(itemId, entityId, action)
    }

    private fun performMemberAction(
        itemId: String,
        entityId: String,
        action: DashboardAction,
    ) {
        performDeviceAction(itemId, entityId, action)
    }

    private val groupRetries = mutableMapOf<String, Pair<Boolean, List<String>>>()

    fun setGroupOn(
        itemId: String,
        turnOn: Boolean,
    ) = dispatchGroup(itemId, turnOn, null)

    private fun dispatchGroup(
        itemId: String,
        turnOn: Boolean,
        retryIds: List<String>?,
    ) {
        if (editSession.value != null || actions.value[itemId]?.status == CardActionStatus.Pending) return
        val selection =
            activeItems()
                .firstOrNull { it.id == itemId }
                ?.content
                ?.groupControl
                ?.selection ?: return
        val resolved = currentEntities()
        val ids =
            retryIds
                ?: if (selection.mode ==
                    DashboardSelectionMode.HomeAssistantGroup
                ) {
                    listOfNotNull(selection.groupEntityId)
                } else {
                    selection.resolveIds(resolved)
                }
        if (ids.isEmpty() || ids.any { it.substringBefore('.') !in groupDomains }) return
        val instanceId = activeInstanceId.value
        groupRetries.remove(itemId)
        val outcomes = mutableListOf<DashboardCommandResult>()
        actions.value = actions.value + (itemId to CardActionState(CardActionStatus.Pending))
        viewModelScope.launch {
            runGroupCommands(ids, turnOn, eligible = { id ->
                activeInstanceId.value == instanceId && editSession.value == null &&
                    currentEntities()[id]?.available() == true && !groupedEntities.contains(id) &&
                    deviceJobs["entity:$id"]?.isActive != true
            }, execute = { call ->
                val id =
                    (call.payload["entity_id"] as? kotlinx.serialization.json.JsonPrimitive)?.content
                        ?: error("Missing entity")
                groupedEntities.add(id)
                try {
                    homeAssistantRepository.executeService(call)
                } finally {
                    if (activeInstanceId.value == instanceId) groupedEntities.remove(id)
                }
            }) { outcome ->
                outcomes.add(outcome)
                if (activeInstanceId.value ==
                    instanceId
                ) {
                    actions.value =
                        actions.value +
                        (itemId to CardActionState(CardActionStatus.Pending, results = outcomes.toList()))
                }
            }
            if (activeInstanceId.value != instanceId) return@launch
            val failed = outcomes.filter { it.status == DashboardCommandStatus.Failed }.map { it.entityId }
            if (failed.isNotEmpty()) groupRetries[itemId] = turnOn to failed
            val incomplete = outcomes.count { it.status != DashboardCommandStatus.Accepted }
            actions.value = actions.value + (
                itemId to
                    CardActionState(
                        if (incomplete > 0) CardActionStatus.Failed else CardActionStatus.Idle,
                        if (incomplete >
                            0
                        ) {
                            "$incomplete of ${outcomes.size} commands incomplete. " +
                                "Open details; uncertain commands are not retried."
                        } else {
                            null
                        },
                        outcomes.toList(),
                    )
            )
        }
    }

    fun primaryAction(itemId: String) = performAction(itemId, DashboardAction.Primary)

    fun runOverviewRoutine(identity: String) {
        if (editSession.value != null ||
            homeAssistantRepository.connectionState.value !is ConnectionState.Connected
        ) {
            return
        }
        val instance = activeInstanceId.value ?: return
        val owner = homeAssistantRepository.overviewOwner.value ?: return
        if (owner.instanceId != instance) return
        val dashboardId = activeDashboard()?.id ?: return
        if (activeDashboard()?.overviewPreferences?.favourites?.none { it.identity == identity } != false) return
        val entity = currentEntities().values.filter { it.dynamicIdentity() == identity }.singleOrNull() ?: return
        val entityId = entity.state.entityId
        if (!entityId.startsWith("scene.") && !entityId.startsWith("script.")) return
        if (!overviewFavouriteAvailable(entity) ||
            (entityId.startsWith("script.") && scriptEligibility.value[identity] != ScriptFieldEligibility.Eligible)
        ) {
            return
        }
        val key = routineActionKey(dashboardId, identity)
        if (deviceJobs[key]?.isActive == true) return
        val token = Any()
        deviceTokens[key] = token
        overviewActionOwners[key] = owner

        fun current() =
            activeInstanceId.value == instance && homeAssistantRepository.overviewOwner.value == owner &&
                activeDashboard()?.id == dashboardId && deviceTokens[key] === token

        fun authorized() =
            current() && editSession.value == null && activeDashboard()?.id == dashboardId &&
                activeDashboard()?.overviewPreferences?.favourites?.any { it.identity == identity } == true
        actions.value =
            actions.value +
            (
                key to
                    CardActionState(CardActionStatus.Pending, "Sending request", phase = DashboardCommandPhase.Sending)
            )
        val job =
            viewModelScope.launch(start = CoroutineStart.LAZY) {
                try {
                    homeAssistantRepository.executeOverviewRoutine(owner, identity, entityId, ::authorized)
                    if (current()) {
                        actions.value =
                            actions.value + (key to CardActionState(message = "Request accepted"))
                    }
                } catch (timeout: OverviewRoutineUncertainException) {
                    if (current()) {
                        actions.value = actions.value + (
                            key to
                                CardActionState(
                                    CardActionStatus.Failed,
                                    "Request outcome is uncertain; it was not retried",
                                    phase = DashboardCommandPhase.Unconfirmed,
                                )
                        )
                    }
                } catch (cancelled: CancellationException) {
                    if (activeInstanceId.value == instance && homeAssistantRepository.overviewOwner.value == owner &&
                        deviceTokens[key] === token
                    ) {
                        actions.value = actions.value + (
                            key to
                                CardActionState(
                                    CardActionStatus.Failed,
                                    "Request outcome is uncertain; it was not retried",
                                    phase = DashboardCommandPhase.Unconfirmed,
                                )
                        )
                    }
                    throw cancelled
                } catch (error: Exception) {
                    if (current()) {
                        actions.value = actions.value + (
                            key to
                                CardActionState(
                                    CardActionStatus.Failed,
                                    error.message ?: "Request failed",
                                    phase = DashboardCommandPhase.Failed,
                                )
                        )
                    }
                } finally {
                    if (deviceTokens[key] === token) {
                        deviceJobs.remove(key)
                        if (!authorized() &&
                            actions.value[key]?.status == CardActionStatus.Pending
                        ) {
                            actions.value = actions.value - key
                        }
                    }
                }
            }
        deviceJobs[key] = job
        job.start()
    }

    fun setPercentage(
        itemId: String,
        value: Int,
    ) = performAction(itemId, DashboardAction.SetPercentage(value))

    fun setTargetTemperature(
        itemId: String,
        value: Double,
    ) = performAction(itemId, DashboardAction.SetTemperature(value))

    fun setHvacMode(
        itemId: String,
        mode: String,
    ) = performAction(itemId, DashboardAction.SetHvacMode(mode))

    fun openCover(itemId: String) = performAction(itemId, DashboardAction.Open)

    fun closeCover(itemId: String) = performAction(itemId, DashboardAction.Close)

    fun stopCover(itemId: String) = performAction(itemId, DashboardAction.Stop)

    fun setPower(
        itemId: String,
        on: Boolean,
        entityId: String? = null,
    ) = performDeviceAction(itemId, entityId, DashboardAction.SetPower(on))

    fun setLightColor(
        itemId: String,
        hue: Double,
        saturation: Double,
        entityId: String? = null,
    ) = performDeviceAction(itemId, entityId, DashboardAction.SetLightColor(hue, saturation))

    fun setLightRGB(
        itemId: String,
        red: Double,
        green: Double,
        blue: Double,
        entityId: String? = null,
    ) {
        if (listOf(red, green, blue).any { !it.isFinite() || it !in 0.0..1.0 }) return
        val top = maxOf(red, green, blue)
        val delta = top - minOf(red, green, blue)
        val hue =
            when {
                delta == 0.0 -> 0.0
                top == red -> 60 * ((green - blue) / delta % 6)
                top == green -> 60 * ((blue - red) / delta + 2)
                else -> 60 * ((red - green) / delta + 4)
            }
        setLightColor(itemId, (hue + 360) % 360, if (top == 0.0) 0.0 else delta / top * 100, entityId)
    }

    fun setLightTemperature(
        itemId: String,
        kelvin: Double,
        entityId: String? = null,
    ) = performDeviceAction(itemId, entityId, DashboardAction.SetLightTemperature(kelvin))

    fun setTemperatureRange(
        itemId: String,
        low: Double,
        high: Double,
        entityId: String? = null,
    ) = performDeviceAction(itemId, entityId, DashboardAction.SetTemperatureRange(low, high))

    fun retryAction(itemId: String) {
        groupRetries[itemId]?.let { (on, ids) ->
            dispatchGroup(itemId, on, ids)
            return
        }
        retryDeviceAction(itemId, null)
    }

    fun retryDeviceAction(
        itemId: String,
        entityId: String?,
    ) {
        val id = entityId ?: activeItems().firstOrNull { it.id == itemId }?.entityId ?: return
        val key = "entity:$id"
        if (actions.value[key]?.canRetry != true) return
        favouriteRetryOwners[key]?.let { (owner, origin) ->
            if (homeAssistantRepository.overviewOwner.value != owner || favouriteOrigins[itemId] != origin ||
                activeDashboard()?.id != origin.dashboardId
            ) {
                return
            }
        }
        retryActions[key]?.let { performDeviceAction(itemId, id, it) }
    }

    fun dismissActionError(itemId: String) {
        dismissDeviceError(itemId, null)
        val action = actions.value[itemId] ?: return
        if (action.status == CardActionStatus.Failed) {
            actions.value = actions.value + (itemId to action.copy(status = CardActionStatus.Idle, message = null))
        }
    }

    fun dismissDeviceError(
        itemId: String,
        entityId: String?,
    ) {
        val id =
            entityId
                ?: activeItems()
                    .firstOrNull { it.id == itemId && it.contentType == DashboardCardContentType.Entity }
                    ?.entityId
                ?: return
        val key = "entity:$id"
        if (actions.value[key]?.status != CardActionStatus.Failed) return
        retryActions.remove(key)
        favouriteRetryOwners.remove(key)
        actions.value = actions.value - key
    }

    private fun performAction(
        itemId: String,
        action: DashboardAction,
    ) = performDeviceAction(itemId, null, action)

    private fun performDeviceAction(
        itemId: String,
        memberId: String?,
        requested: DashboardAction,
    ) {
        if (editSession.value != null ||
            homeAssistantRepository.connectionState.value !is ConnectionState.Connected
        ) {
            return
        }
        val instance = activeInstanceId.value ?: return
        val item = activeItems().firstOrNull { it.id == itemId } ?: return
        val favourite = favouriteOrigins[itemId]
        if (itemId.startsWith("overview:") && favourite == null) return
        val favouriteOwner = if (favourite != null) homeAssistantRepository.overviewOwner.value ?: return else null
        val entities = currentEntities()
        val id = memberId ?: item.entityId
        if (id !in item.content?.dependencyIds(entities).orEmpty()) return
        val entity = entities[id] ?: return
        val key = "entity:$id"
        if (groupedEntities.contains(id)) return
        if (deviceJobs[key]?.isActive == true && requested != DashboardAction.Stop) return
        val action =
            runCatching {
                requested.explicit(entity).also { factory.requireActionSupported(id, entity, it) }
            }.getOrElse {
                actions.value =
                    actions.value +
                    (key to CardActionState(CardActionStatus.Failed, it.message, phase = DashboardCommandPhase.Failed))
                return
            }
        if (requested != DashboardAction.Stop && action.confirmedBy(entity)) {
            actions.value = actions.value - key
            retryActions.remove(key)
            favouriteRetryOwners.remove(key)
            return
        }
        val card =
            factory.create(
                DashboardItem(itemId, id, factory.richestVariant(id, entity), 0),
                entity,
                CardActionState(),
            )
        val token = Any()
        deviceTokens[key] = token
        if (favouriteOwner != null) overviewActionOwners[key] = favouriteOwner else overviewActionOwners.remove(key)
        deviceJobs.remove(key)?.cancel()
        retryActions.remove(key)
        favouriteRetryOwners.remove(key)

        fun current() =
            activeInstanceId.value == instance && deviceTokens[key] === token &&
                (favouriteOwner == null || homeAssistantRepository.overviewOwner.value == favouriteOwner)

        fun favouriteAuthorized(): Boolean =
            favourite != null && current() && editSession.value == null &&
                activeDashboard()?.id == favourite.dashboardId &&
                activeDashboard()?.allBlocks()?.any {
                    it.id == favourite.blockId &&
                        it.overviewDefinition?.kind == DashboardOverviewKind.Favourites
                } ==
                true &&
                activeDashboard()?.overviewPreferences?.favourites?.any { it.identity == favourite.identity } == true &&
                currentEntities()[favourite.entityId]?.dynamicIdentity() == favourite.identity

        fun update(
            phase: DashboardCommandPhase,
            message: String? = null,
            retry: Boolean = false,
        ) {
            if (!current()) return
            val status =
                when (phase) {
                    DashboardCommandPhase.Idle -> CardActionStatus.Idle
                    DashboardCommandPhase.Sending, DashboardCommandPhase.AwaitingDevice -> CardActionStatus.Pending
                    else -> CardActionStatus.Failed
                }
            actions.value =
                if (phase == DashboardCommandPhase.Idle) {
                    actions.value - key
                } else {
                    actions.value + (key to CardActionState(status, message, phase = phase, canRetry = retry))
                }
        }
        update(DashboardCommandPhase.Sending)
        val job =
            viewModelScope.launch(start = CoroutineStart.LAZY) {
                try {
                    val call = dispatcher.serviceCall(card, action)
                    if (favourite != null && favouriteOwner != null) {
                        homeAssistantRepository.executeOverviewDeviceService(
                            favouriteOwner,
                            favourite.identity,
                            id,
                            call,
                            requested == DashboardAction.Stop,
                            ::favouriteAuthorized,
                        )
                    } else {
                        homeAssistantRepository.executeService(call)
                    }
                    if (!current()) return@launch
                    update(DashboardCommandPhase.AwaitingDevice)
                    val confirmed =
                        withTimeout(10_000L) {
                            if (favouriteOwner == null) {
                                combine(
                                    homeAssistantRepository.allEntities,
                                    homeAssistantRepository.connectionState,
                                    activeInstanceId,
                                ) { states, connection, active ->
                                    val latest =
                                        states.firstOrNull { it.entityId == id }?.let {
                                            entity.copy(
                                                state = it,
                                            )
                                        }
                                    when {
                                        active != instance || connection !is ConnectionState.Connected ||
                                            latest?.available() != true -> false

                                        (action != DashboardAction.Stop || latest.state != entity.state) &&
                                            action.confirmedBy(latest) -> true

                                        else -> null
                                    }
                                }.first { it != null } == true
                            } else {
                                combine(
                                    homeAssistantRepository.liveEntitySnapshot,
                                    homeAssistantRepository.connectionState,
                                    activeInstanceId,
                                    homeAssistantRepository.overviewOwner,
                                ) { snapshot, connection, active, owner ->
                                    val latest =
                                        snapshot.states.firstOrNull { it.entityId == id }?.let {
                                            entity.copy(
                                                state = it,
                                            )
                                        }
                                    when {
                                        active != instance || connection !is ConnectionState.Connected ||
                                            (
                                                owner != favouriteOwner ||
                                                    snapshot.instanceId != favouriteOwner.instanceId ||
                                                    snapshot.generation != favouriteOwner.generation ||
                                                    snapshot.connectionEpoch != favouriteOwner.websocketEpoch ||
                                                    snapshot != homeAssistantRepository.liveEntitySnapshot.value ||
                                                    !snapshot.hasCompleted ||
                                                    snapshot.isRefreshing || snapshot.error != null ||
                                                    !homeAssistantRepository.isOverviewTargetCurrent(
                                                        favourite!!.identity,
                                                        id,
                                                        favouriteOwner,
                                                    ) ||
                                                    !favouriteAuthorized()
                                            ) ||
                                            latest?.available() != true -> false

                                        (action != DashboardAction.Stop || latest.state != entity.state) &&
                                            action.confirmedBy(latest) -> true

                                        else -> null
                                    }
                                }.first { it != null } == true
                            }
                        }
                    if (confirmed) {
                        update(DashboardCommandPhase.Idle)
                    } else {
                        update(
                            DashboardCommandPhase.Unconfirmed,
                            "Outcome unknown. Check the device before trying again.",
                        )
                    }
                } catch (error: TimeoutCancellationException) {
                    update(DashboardCommandPhase.Unconfirmed, "Device did not confirm. Outcome unknown.")
                } catch (error: CancellationException) {
                    if (favourite != null && activeInstanceId.value == instance &&
                        homeAssistantRepository.overviewOwner.value == favouriteOwner && deviceTokens[key] === token
                    ) {
                        actions.value = actions.value + (
                            key to
                                CardActionState(
                                    CardActionStatus.Failed,
                                    "Outcome unknown. Check the device before trying again.",
                                    phase = DashboardCommandPhase.Unconfirmed,
                                )
                        )
                    }
                    throw error
                } catch (error: Exception) {
                    val rejected =
                        error is OverviewRequestRejectedException ||
                            (error is ClientRequestException && error.response.status.value != 408)
                    val retry = rejected && !id.startsWith("lock.")
                    if (current() && retry) {
                        retryActions[key] = action
                        if (favourite != null &&
                            favouriteOwner != null
                        ) {
                            favouriteRetryOwners[key] = favouriteOwner to favourite
                        }
                    }
                    update(
                        if (rejected) DashboardCommandPhase.Failed else DashboardCommandPhase.Unconfirmed,
                        if (rejected) {
                            "Command rejected by Home Assistant."
                        } else {
                            "Connection interrupted. Outcome unknown."
                        },
                        retry,
                    )
                } finally {
                    if (deviceTokens[key] === token) {
                        deviceJobs.remove(key)
                        deviceTokens.remove(key)
                    }
                }
            }
        deviceJobs[key] = job
        job.start()
    }

    private fun buildStates(
        base: DashboardBase,
        actionStates: Map<String, CardActionState>,
        eligibility: Map<String, ScriptFieldEligibility>,
        session: DashboardEditSession?,
        isSaving: Boolean,
        repositoryError: String?,
        feedback: EditorFeedback,
    ): Pair<DashboardUiState, DashboardEditorState> {
        val instance = base.instanceId?.let(base.document.instances::get)
        if (dynamicInstance != base.instanceId || dynamicGeneration != base.snapshot.generation) {
            if (dynamicInstance != base.instanceId) cachedSnapshot = null
            dynamicInstance = base.instanceId
            dynamicGeneration = base.snapshot.generation
            lastPreviewSnapshot = null
            dynamicComposer.clear()
            dynamicResolved = emptyMap()
            dynamicItems = emptyList()
            favouriteOrigins = emptyMap()
            dynamicDetailItems.clear()
        }
        val ownedSnapshot =
            base.snapshot.takeIf { it.instanceId == base.instanceId }
                ?: HomeAssistantSnapshot(emptyList(), emptyList(), emptyList(), emptyList())
        val snapshot =
            if (base.connectionState !is ConnectionState.Connected || !ownedSnapshot.hasCompleted ||
                ownedSnapshot.registry.isLoading || ownedSnapshot.registry.error != null
            ) {
                cachedSnapshot ?: ownedSnapshot
            } else {
                ownedSnapshot
            }
        if (snapshot.hasCompleted && !snapshot.registry.isLoading &&
            snapshot.registry.error == null
        ) {
            cachedSnapshot = snapshot
        }
        if (lastPreviewSnapshot != snapshot) {
            lastPreviewSnapshot = snapshot
            previewRevision++
        }
        val resolved =
            resolver.resolve(
                snapshot.states +
                    snapshot.entities
                        .filter { entry -> snapshot.states.none { it.entityId == entry.entityId } }
                        .mapNotNull { entry ->
                            val deviceClass = entry.deviceClass ?: entry.originalDeviceClass
                            if (deviceClass == null && !entry.entityId.startsWith("light.")) return@mapNotNull null
                            EntityState(
                                entry.entityId,
                                "unavailable",
                                buildJsonObject {
                                    if (deviceClass !=
                                        null
                                    ) {
                                        put("device_class", deviceClass)
                                    }
                                },
                            )
                        },
                snapshot.entities,
                snapshot.devices,
                snapshot.areas,
            )
        dynamicResolved = resolved
        dynamicComposer.update(
            resolved,
            snapshot.areas,
            !snapshot.hasCompleted || ownedSnapshot.registry.isLoading || ownedSnapshot.registry.error != null,
        )
        val dashboards = instance?.dashboards.orEmpty().sortedBy { it.rank }
        val persistedActive =
            dashboards.firstOrNull { it.id == instance?.activeDashboardId } ?: dashboards.firstOrNull()
        val active =
            session?.draft?.takeIf { draft ->
                session.instanceId == base.instanceId && dashboards.any { it.id == draft.id }
            } ?: persistedActive
        val isEditing = session != null && active?.id == session.dashboardId && base.instanceId == session.instanceId
        val overviewStale =
            base.connectionState !is ConnectionState.Connected || !ownedSnapshot.hasCompleted ||
                ownedSnapshot.registry.isLoading || ownedSnapshot.registry.error != null
        val overview =
            active?.let { dashboard ->
                val scoped =
                    resolved.values.filter { entity ->
                        when (val scope = dashboard.scope) {
                            DashboardScope.All -> true
                            is DashboardScope.Area -> entity.area?.id == scope.areaId
                        }
                    }
                val scopedAreas =
                    when (val scope = dashboard.scope) {
                        DashboardScope.All -> {
                            snapshot.areas
                        }

                        is DashboardScope.Area -> {
                            listOf(
                                snapshot.areas.firstOrNull { it.id == scope.areaId }
                                    ?: AreaInfo(scope.areaId, scope.areaId),
                            )
                        }
                    }
                projectDashboardOverview(
                    scoped,
                    dashboard.overviewPreferences,
                    overviewStale && cachedSnapshot != null,
                    overviewStale && cachedSnapshot == null,
                    resolved.values,
                    scopedAreas,
                    dashboard.scope is DashboardScope.Area,
                    snapshot.systemTemperatureUnit,
                )
            }
        val summaries =
            dashboards.map { dashboard ->
                DashboardSummary(
                    id = dashboard.id,
                    name = dashboard.name,
                    rank = dashboard.rank,
                    itemCount = dashboard.allItems().size,
                )
            }
        val dynamicBlocks = active?.allBlocks().orEmpty().filter { it.dynamicDefinition != null }
        dynamicComposer.retain(dynamicBlocks.mapTo(mutableSetOf()) { it.id })
        dynamicDetailItems.keys.retainAll(dynamicBlocks.mapTo(mutableSetOf()) { it.id })
        val structures =
            dynamicBlocks.associate {
                it.id to
                    dynamicComposer.compose(it.id, requireNotNull(it.dynamicDefinition))
            }
        val favouriteBlocks =
            active?.allBlocks().orEmpty().filter {
                it.overviewDefinition?.kind ==
                    DashboardOverviewKind.Favourites
            }
        val entitiesByIdentity = resolved.values.groupBy { it.dynamicIdentity() }
        val favouriteEntries =
            favouriteBlocks.associate { block ->
                block.id to
                    active!!.overviewPreferences.favourites.mapIndexed { index, ref ->
                        val entity = entitiesByIdentity[ref.identity]?.singleOrNull()
                        val entityId = entity?.state?.entityId ?: ref.entityId
                        val routine = entityId.startsWith("scene.") || entityId.startsWith("script.")
                        val item =
                            if (!routine && entity != null && factory.canRender(entityId)) {
                                DashboardItem(
                                    "overview:${block.id}:${ref.identity}",
                                    entityId,
                                    factory.richestVariant(entityId, entity),
                                    index.toLong(),
                                )
                            } else {
                                null
                            }
                        Triple(ref, entity, item)
                    }
            }
        favouriteOrigins =
            favouriteEntries
                .flatMap { (blockId, entries) ->
                    entries.mapNotNull { (ref, entity, item) ->
                        if (item == null || entity == null || active == null) {
                            null
                        } else {
                            item.id to
                                FavouriteOrigin(active.id, blockId, ref.identity, entity.state.entityId)
                        }
                    }
                }.toMap()
        dynamicItems =
            structures.values.flatMap { it.items } + favouriteEntries.values.flatten().mapNotNull { it.third }
        val allItems = (active?.allItems().orEmpty() + dynamicItems).sortedBy { it.rank }
        val cards = projector.project(allItems, resolved, actionStates)
        val cardsById = cards.associateBy(DashboardCard::itemId)
        val dynamicStates =
            structures.mapValues { (id, structure) ->
                dynamicComposer.present(
                    structure,
                    cardsById,
                    resolved,
                    base.connectionState !is ConnectionState.Connected,
                    dynamicBlocks.first { it.id == id }.cardSize,
                )
            }

        fun isHidden(container: DashboardContainerDefinition): Boolean =
            dynamicStates[container.id]?.definition?.isHiddenBySelection == true ||
                (
                    container.overviewDefinition?.kind == DashboardOverviewKind.NeedsAttention &&
                        overview?.hideAttention == true
                )

        fun stateFor(container: DashboardContainerDefinition): DashboardContainerUiState =
            DashboardContainerUiState(
                id = container.id,
                title = dynamicStates[container.id]?.title ?: container.title,
                rank = container.rank,
                layoutPreset = container.layoutPreset,
                fragmentType = container.effectiveFragmentType(),
                responsiveLayouts = DashboardResponsiveResolver.resolve(container),
                responsiveLayout = container.effectiveResponsiveLayout(),
                cards = container.items.sortedBy { it.rank }.mapNotNull { cardsById[it.id] },
                blockType = container.blockType,
                subtitle = container.subtitle,
                headingSize = container.headingSize,
                gridRows = container.gridRows,
                gridColumns = container.gridColumns,
                gridCapacity = container.cardCapacity() ?: 1,
                collectionFlow = container.collectionFlow,
                cardSize = container.cardSize,
                visibleRows = container.visibleRows,
                sectionAxis = container.sectionAxis,
                sectionHorizontalMode = container.sectionHorizontalMode,
                sectionFixedBlockCount = container.sectionFixedBlockCount,
                sectionNarrowLayout = container.sectionNarrowLayout,
                isCollapsible = container.isCollapsible,
                headerIcon = container.headerIcon,
                headerItems =
                    container.effectiveHeaderItems().map { item ->
                        val entity = resolved[item.entityId]
                        DashboardHeaderItemUiState(
                            id = item.id,
                            entityId = item.entityId,
                            kind = item.kind,
                            action = item.action,
                            label =
                                if (item.kind == DashboardHeaderItemKind.Status) {
                                    item.label ?: entity?.let { resolver.title(it, null) }
                                } else {
                                    item.label
                                },
                            displayState = entity?.state?.state,
                        )
                    },
                headerAction = container.headerAction,
                children =
                    container.children
                        .sortedBy { it.rank }
                        .filter { isEditing || !isHidden(it) }
                        .map(::stateFor),
                cardCapacity = container.cardCapacity(),
                isCardCapacityReached = container.cardCapacity()?.let { container.items.size >= it } ?: false,
                sectionChildCapacity = null,
                isSectionChildCapacityReached = false,
                hasBlockingWarning = container.hasBlockingWarning(),
                dynamicBlock = dynamicStates[container.id],
                overviewKind = container.overviewDefinition?.kind,
                overview = overview.takeIf { container.overviewDefinition != null },
                overviewFavourites =
                    favouriteEntries[container.id].orEmpty().map { (ref, entity, item) ->
                        val entityId = entity?.state?.entityId ?: ref.entityId
                        val routine = entityId.startsWith("scene.") || entityId.startsWith("script.")
                        val scriptStatus = if (entityId.startsWith("script.")) eligibility[ref.identity] else null
                        val routineState = actionStates[routineActionKey(active!!.id, ref.identity)]
                        val eligibilityMessage =
                            when (scriptStatus) {
                                ScriptFieldEligibility.RequiresInputs -> {
                                    "This script requires supplied inputs"
                                }

                                ScriptFieldEligibility.Unknown, null -> {
                                    if (entityId.startsWith(
                                            "script.",
                                        )
                                    ) {
                                        "Script input requirements are unknown"
                                    } else {
                                        null
                                    }
                                }

                                ScriptFieldEligibility.Eligible -> {
                                    null
                                }
                            }
                        DashboardOverviewFavourite(
                            ref.identity,
                            entityId,
                            entity?.let { resolver.title(it, null) } ?: ref.entityId,
                            item?.let { cardsById[it.id] },
                            routine,
                            entity != null && overviewFavouriteAvailable(entity) && !overviewStale &&
                                base.connectionState is ConnectionState.Connected &&
                                (!entityId.startsWith("script.") || scriptStatus == ScriptFieldEligibility.Eligible),
                            when {
                                entity == null -> "Unavailable: entity not found"
                                !overviewFavouriteAvailable(entity) -> "Unavailable"
                                base.connectionState !is ConnectionState.Connected -> "Offline"
                                else -> routineState?.message ?: eligibilityMessage
                            },
                            routineState?.status == CardActionStatus.Pending,
                        )
                    },
            )
        val rootContainerStates =
            active
                ?.containers
                .orEmpty()
                .sortedBy { it.rank }
                .filter { isEditing || !isHidden(it) }
                .map(::stateFor)

        fun flatten(container: DashboardContainerUiState): List<DashboardContainerUiState> =
            listOf(container) + container.children.flatMap(::flatten)
        val allContainerStates = rootContainerStates.flatMap(::flatten)
        val blocks =
            rootContainerStates
                .map { container ->
                    DashboardBlockUiState(
                        id = container.id,
                        rank = container.rank,
                        kind = DashboardBlockKind.Container,
                        typeLabel =
                            container.dynamicBlock?.let {
                                when (it.definition.source.kind) {
                                    DashboardDynamicSourceKind.Room -> "Room"
                                    DashboardDynamicSourceKind.Rooms -> "Rooms"
                                    DashboardDynamicSourceKind.Category -> "Category"
                                    DashboardDynamicSourceKind.Unassigned -> "Unassigned devices"
                                }
                            } ?: container.blockType.displayName(),
                        container = container,
                        blockType = container.blockType,
                    )
                }.sortedBy(DashboardBlockUiState::rank)
        val candidates =
            active
                ?.let { dashboard ->
                    resolver.candidates(resolved)
                }.orEmpty()
        return DashboardUiState(
            dashboards = summaries,
            activeDashboardId = active?.id,
            activeDashboardName = active?.name ?: "Home",
            rootContainers = rootContainerStates,
            allContainers = allContainerStates,
            blocks = blocks,
            cards = cards,
            isLoading =
                base.instanceId != null && instance == null && repositoryError == null &&
                    feedback.initializationError == null,
            isEditing = isEditing,
            hasDraftChanges = session?.let { isEditing && it.draft != it.original } ?: false,
            canUndo = session?.let { isEditing && it.undoStack.isNotEmpty() } ?: false,
            isSaving = isSaving,
            isConnected = base.connectionState is ConnectionState.Connected,
            globalError = repositoryError ?: feedback.initializationError,
            canRetryInitialization = feedback.initializationError != null && repositoryError == null,
            overviewPreferences = active?.overviewPreferences ?: DashboardOverviewPreferences(),
            previewRevision = previewRevision,
            instanceId = base.instanceId,
            canSelectDynamicEntities =
                base.connectionState is ConnectionState.Connected && ownedSnapshot.hasCompleted &&
                    !ownedSnapshot.registry.isLoading && ownedSnapshot.registry.error == null,
            discoveryNotice =
                when {
                    base.connectionState !is ConnectionState.Connected -> {
                        "Offline. Preview data may be unavailable or stale. Dashboards will populate when connected."
                    }

                    ownedSnapshot.registry.error != null -> {
                        ownedSnapshot.registry.error
                    }

                    !ownedSnapshot.hasCompleted || ownedSnapshot.registry.isLoading -> {
                        "Loading room and device information…"
                    }

                    else -> {
                        null
                    }
                },
        ) to
            DashboardEditorState(
                candidates = candidates,
                catalogCandidates = resolver.candidates(resolved, includeAdvanced = true),
                registryLoading = base.snapshot.registry.isLoading,
                registryError = base.snapshot.registry.error,
                devices =
                    base.snapshot.devices
                        .filter { !it.disabled && it.disabledBy == null }
                        .map { device ->
                            DashboardDeviceCandidate(
                                device.id,
                                device.nameByUser ?: device.name ?: device.id,
                                resolved.values
                                    .filter {
                                        it.device?.id ==
                                            device.id &&
                                            it.discoverable()
                                    }.map { it.state.entityId },
                            )
                        }.sortedBy { it.title },
                areas =
                    base.snapshot.areas
                        .map {
                            DashboardAreaOption(
                                it.id,
                                it.name,
                            )
                        }.sortedBy(DashboardAreaOption::name),
                domains = candidates.map(DashboardEntityCandidate::domain).distinct().sorted(),
                usedEntityIds =
                    active
                        ?.allItems()
                        ?.flatMap {
                            it.content
                                ?.dependencyIds(
                                    resolved,
                                ).orEmpty()
                        }?.distinct()
                        .orEmpty(),
                error = feedback.operationError ?: repositoryError,
                saveError = feedback.saveError,
                sessionNotice = feedback.sessionNotice,
            )
    }

    private fun overviewFavouriteAvailable(entity: ResolvedEntity): Boolean =
        entity.available() || (
            entity.state.entityId.startsWith("scene.") && entity.state.state == "unknown" &&
                entity.registry?.disabled != true && entity.registry?.disabledBy == null &&
                entity.device?.disabled != true && entity.device?.disabledBy == null
        )

    private fun routineActionKey(
        dashboardId: String,
        identity: String,
    ): String = "routine:${dashboardId.length}:$dashboardId$identity"

    private fun activeDashboard(): DashboardDefinition? {
        editSession.value?.let { return it.draft }
        return persistedActiveDashboard()
    }

    private fun persistedActiveDashboard(): DashboardDefinition? {
        val instanceId = activeInstanceId.value ?: return null
        val instance = dashboardRepository.document.value.instances[instanceId] ?: return null
        return instance.dashboards.firstOrNull { it.id == instance.activeDashboardId }
            ?: instance.dashboards.minByOrNull(DashboardDefinition::rank)
    }

    private fun persistedDashboard(
        instanceId: String,
        dashboardId: String,
    ): DashboardDefinition? =
        dashboardRepository.document.value.instances[instanceId]
            ?.dashboards
            ?.firstOrNull { it.id == dashboardId }

    private fun activeItems(): List<DashboardItem> =
        activeDashboard()?.allItems().orEmpty() +
            (
                if (dynamicInstance ==
                    activeInstanceId.value
                ) {
                    dynamicItems + dynamicDetailItems.values.flatten()
                } else {
                    emptyList()
                }
            )

    private fun requireInstanceId(): String = activeInstanceId.value ?: error("Home Assistant is not configured")

    private suspend fun <T> mutate(block: suspend () -> T): T? =
        try {
            block().also { operationError.value = null }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            operationError.value = error.message ?: "Dashboard operation failed"
            null
        }

    private suspend fun mutateDashboard(block: suspend () -> DashboardMutationResult): DashboardMutationResult =
        try {
            block().also { operationError.value = null }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            val message = error.message ?: "Dashboard operation failed"
            operationError.value = message
            DashboardMutationResult(succeeded = false, errorMessage = message)
        }

    private fun updateDraft(transform: (DashboardDefinition) -> DashboardDefinition) {
        check(!saving.value) { "Wait for the dashboard save to finish" }
        val session = editSession.value ?: error("Dashboard is not being edited")
        val changed = transform(session.draft)
        if (changed == session.draft) return
        val undo = (session.undoStack + session.draft).takeLast(MAX_UNDO_STATES)
        editSession.value = session.copy(draft = changed, undoStack = undo)
        operationError.value = null
        saveError.value = null
    }

    private fun updateContainerDraft(
        containerId: String,
        transform: (DashboardContainerDefinition) -> DashboardContainerDefinition,
    ) = updateBlockDraft(containerId, transform)

    private fun updateBlockDraft(
        blockId: String,
        transform: (DashboardContainerDefinition) -> DashboardContainerDefinition,
    ) = updateDraft { dashboard ->
        require(dashboard.allBlocks().any { it.id == blockId }) { "Block not found" }
        dashboard.updateBlock(blockId, transform)
    }

    private fun updateItemDraft(
        itemId: String,
        transform: (DashboardItem) -> DashboardItem,
    ) = updateDraft { dashboard ->
        require(dashboard.allItems().any { it.id == itemId }) {
            "Card not found"
        }
        dashboard.mapBlocks { container ->
            container.copy(items = container.items.map { if (it.id == itemId) transform(it) else it })
        }
    }

    private fun moveDraftItem(
        dashboard: DashboardDefinition,
        itemId: String,
        targetContainerId: String,
        beforeItemId: String?,
    ): DashboardDefinition {
        val item = dashboard.allItems().firstOrNull { it.id == itemId } ?: error("Card not found")
        val targetContainer =
            dashboard.allBlocks().firstOrNull { it.id == targetContainerId } ?: error("Container not found")
        val targetItems = targetContainer.items.filterNot { it.id == itemId }
        require(targetContainer.acceptsCards()) { "This block cannot contain cards" }
        beforeItemId?.let { targetId ->
            require(targetId != itemId) { "Card cannot be moved before itself" }
            require(targetItems.any { it.id == targetId }) { "Drop target not found" }
        }
        targetContainer.cardCapacity()?.let { capacity ->
            require(targetItems.size < capacity) { "${targetContainer.blockType.displayName()} is full" }
        }
        return dashboard.mapBlocks { container ->
            val remaining = container.items.filterNot { it.id == itemId }.toMutableList()
            if (container.id == targetContainerId) {
                val target = beforeItemId?.let { id -> remaining.indexOfFirst { it.id == id } } ?: remaining.size
                remaining.add(target.coerceAtLeast(0), item)
            }
            container.copy(items = normalizeItems(remaining))
        }
    }

    private fun reorderBlocks(
        dashboard: DashboardDefinition,
        blockId: String,
        beforeBlockId: String?,
    ): DashboardDefinition {
        if (blockId == beforeBlockId) return dashboard
        require(dashboard.allBlocks().any { it.id == blockId }) { "Block not found" }
        val parentId = dashboard.directParentId(blockId)
        beforeBlockId?.let { targetId ->
            require(dashboard.directParentId(targetId) == parentId) { "Drop target must be in the same block list" }
        }
        return dashboard.updateSiblingBlocks(parentId) { siblings ->
            val ordered = siblings.toMutableList()
            val moving = ordered.firstOrNull { it.id == blockId } ?: error("Block not found")
            ordered.remove(moving)
            val target = beforeBlockId?.let { id -> ordered.indexOfFirst { it.id == id } } ?: ordered.size
            require(target >= 0) { "Drop target not found" }
            ordered.add(target, moving)
            ordered
        }
    }

    private fun normalizeBlocks(dashboard: DashboardDefinition): DashboardDefinition {
        val ordered =
            dashboard.containers
                .map { it.id to it.rank }
                .sortedBy { it.second }
        val ranks = ordered.mapIndexed { index, item -> item.first to index * DASHBOARD_RANK_STEP }.toMap()
        return dashboard.copy(
            containers = dashboard.containers.map { it.copy(rank = ranks.getValue(it.id)) },
        )
    }

    private fun normalizeItems(items: List<DashboardItem>): List<DashboardItem> =
        items.mapIndexed { index, item -> item.copy(rank = index * DASHBOARD_RANK_STEP) }

    private fun normalizeBlockList(blocks: List<DashboardContainerDefinition>): List<DashboardContainerDefinition> =
        blocks.mapIndexed { index, block -> block.copy(rank = index * DASHBOARD_RANK_STEP) }

    private fun DashboardDefinition.directParentId(blockId: String): String? =
        allBlocks().firstOrNull { parent -> parent.children.any { it.id == blockId } }?.id

    private fun requireEditableSiblingParent(
        dashboard: DashboardDefinition,
        parentId: String?,
    ) {
        if (parentId == null) return
        val parent = dashboard.allBlocks().firstOrNull { it.id == parentId } ?: error("Parent block not found")
        require(parent.blockType.isSection) {
            "Parent block cannot contain child blocks"
        }
    }

    private fun DashboardDefinition.updateSiblingBlocks(
        parentId: String?,
        transform: (List<DashboardContainerDefinition>) -> List<DashboardContainerDefinition>,
    ): DashboardDefinition =
        if (parentId == null) {
            copy(containers = normalizeBlockList(transform(containers.sortedBy { it.rank })))
        } else {
            updateBlock(parentId) { parent ->
                require(parent.blockType.isSection) {
                    "Parent block cannot contain child blocks"
                }
                parent.copy(children = normalizeBlockList(transform(parent.children.sortedBy { it.rank })))
            }
        }

    private fun DashboardDefinition.moveBlockToParent(
        blockId: String,
        destinationParentId: String?,
        beforeBlockId: String?,
    ): DashboardDefinition {
        val block = allBlocks().firstOrNull { it.id == blockId } ?: error("Block not found")
        val sourceParentId = directParentId(blockId)
        if (sourceParentId == destinationParentId && blockId == beforeBlockId) return this

        val destinationParent =
            destinationParentId?.let { id ->
                allBlocks().firstOrNull { it.id == id } ?: error("Destination block not found")
            }
        require(destinationParentId !in block.allBlocks().map { it.id }) {
            "A block cannot be moved into itself or a descendant"
        }
        when (destinationParent?.blockType) {
            null -> Unit

            DashboardBlockType.VerticalSection,
            DashboardBlockType.HorizontalSection,
            DashboardBlockType.CollapsibleHeaderSection,
            -> Unit

            DashboardBlockType.BlockGroup -> error("Block Group was replaced by Section")

            else -> error("Destination block cannot contain child blocks")
        }
        beforeBlockId?.let { targetId ->
            require(targetId != blockId) { "Drop target cannot be moved block" }
            require(directParentId(targetId) == destinationParentId) { "Drop target is not in destination block list" }
        }

        val withoutSource = updateSiblingBlocks(sourceParentId) { siblings -> siblings.filterNot { it.id == blockId } }
        val updated =
            withoutSource.updateSiblingBlocks(destinationParentId) { siblings ->
                val target = beforeBlockId?.let { id -> siblings.indexOfFirst { it.id == id } } ?: siblings.size
                require(target >= 0) { "Drop target not found" }
                siblings.toMutableList().apply { add(target, block) }
            }
        updated.requireNoConflictingNestedSectionScroll()
        return updated
    }

    private fun DashboardDefinition.requireNoConflictingNestedSectionScroll() {
        requireValidDynamicLayoutNesting()
        allBlocks().filter { it.blockType.isSection }.forEach { parent ->
            parent.children
                .filter { it.blockType.isSection }
                .forEach { child ->
                    DashboardWindowClass.entries.forEach { windowClass ->
                        val parentFlow = parent.effectiveResponsiveLayout().resolved(windowClass).flow
                        val childFlow = child.effectiveResponsiveLayout().resolved(windowClass).flow
                        require(
                            parentFlow != DashboardLayoutFlow.HorizontalScroll ||
                                childFlow != DashboardLayoutFlow.HorizontalScroll,
                        ) { "Nested Sections cannot scroll horizontally at the same width" }
                    }
                }
        }
    }

    private fun duplicateLayout(block: DashboardContainerDefinition): DashboardContainerDefinition =
        block.copy(
            id = newDashboardId(),
            items = emptyList(),
            headerItems = block.effectiveHeaderItems().map { it.copy(id = newDashboardId()) },
            headerAction = null,
            children = block.children.sortedBy { it.rank }.map(::duplicateLayout),
        )

    private fun DashboardDefinition.updateBlock(
        blockId: String,
        transform: (DashboardContainerDefinition) -> DashboardContainerDefinition,
    ): DashboardDefinition = copy(containers = updateBlocks(containers, blockId, transform))

    private fun DashboardDefinition.mapBlocks(
        transform: (DashboardContainerDefinition) -> DashboardContainerDefinition,
    ): DashboardDefinition = copy(containers = mapBlockTree(containers, transform))

    private fun updateBlocks(
        blocks: List<DashboardContainerDefinition>,
        blockId: String,
        transform: (DashboardContainerDefinition) -> DashboardContainerDefinition,
    ): List<DashboardContainerDefinition> =
        blocks.map { block ->
            when {
                block.id == blockId -> transform(block)
                block.children.isNotEmpty() -> block.copy(children = updateBlocks(block.children, blockId, transform))
                else -> block
            }
        }

    private fun mapBlockTree(
        blocks: List<DashboardContainerDefinition>,
        transform: (DashboardContainerDefinition) -> DashboardContainerDefinition,
    ): List<DashboardContainerDefinition> =
        blocks.map { block ->
            transform(block).let { updated ->
                updated.copy(children = mapBlockTree(updated.children, transform))
            }
        }

    private fun normalizeTitle(title: String?): String? =
        title?.trim()?.takeIf(String::isNotEmpty)?.also {
            require(it.length <= 50) { "Container title must contain at most 50 characters" }
        }

    private fun DashboardFragmentType.canonicalLayoutPreset(): ContainerLayoutPreset =
        when (this) {
            DashboardFragmentType.QuickActions -> ContainerLayoutPreset.ControlRow
            DashboardFragmentType.AtAGlance -> ContainerLayoutPreset.AdaptiveGrid
            DashboardFragmentType.DeviceSpotlight -> ContainerLayoutPreset.FeaturePanel
            DashboardFragmentType.Metrics -> ContainerLayoutPreset.StatusList
            DashboardFragmentType.Browse -> ContainerLayoutPreset.HorizontalStrip
        }

    private fun DashboardFragmentType.typeLabel(): String =
        when (this) {
            DashboardFragmentType.QuickActions -> "Quick Actions"
            DashboardFragmentType.AtAGlance -> "At a Glance"
            DashboardFragmentType.DeviceSpotlight -> "Device Spotlight"
            DashboardFragmentType.Metrics -> "Metrics"
            DashboardFragmentType.Browse -> "Browse"
        }

    private fun ContainerLayoutPreset.typeLabel(): String =
        when (this) {
            ContainerLayoutPreset.AdaptiveGrid -> "Adaptive Grid"
            ContainerLayoutPreset.ControlRow -> "Control Row"
            ContainerLayoutPreset.HorizontalStrip -> "Horizontal Strip"
            ContainerLayoutPreset.StatusList -> "Status List"
            ContainerLayoutPreset.FeaturePanel -> "Feature Panel"
            ContainerLayoutPreset.AutoFit -> "Auto Fit"
        }

    private data class HomeAssistantSnapshot(
        val states: List<EntityState>,
        val entities: List<EntityRegistryEntry>,
        val devices: List<DeviceRegistryEntry>,
        val areas: List<AreaInfo>,
        val registry: pl.onegeekypal.homepilot.homeassistant.RegistrySyncState =
            pl.onegeekypal.homepilot.homeassistant
                .RegistrySyncState(),
        val instanceId: String? = null,
        val generation: Long = -1,
        val hasCompleted: Boolean = false,
        val systemTemperatureUnit: String? = null,
    )

    private data class DashboardBase(
        val instanceId: String?,
        val connectionState: ConnectionState,
        val snapshot: HomeAssistantSnapshot,
        val document: DashboardStoreDocument,
    )

    private data class EditorFeedback(
        val operationError: String?,
        val saveError: String?,
        val sessionNotice: String?,
        val initializationError: String?,
    )

    private data class DashboardEditSession(
        val instanceId: String,
        val dashboardId: String,
        val original: DashboardDefinition,
        val draft: DashboardDefinition,
        val undoStack: List<DashboardDefinition> = emptyList(),
    )

    private companion object {
        const val MAX_UNDO_STATES = 50
    }
}

private fun DashboardCollectionFlow.asDashboardLayoutFlow(): DashboardLayoutFlow =
    when (this) {
        DashboardCollectionFlow.Expand -> DashboardLayoutFlow.Wrap
        DashboardCollectionFlow.VerticalScroll -> DashboardLayoutFlow.VerticalScroll
        DashboardCollectionFlow.HorizontalScroll -> DashboardLayoutFlow.HorizontalScroll
    }

private fun DashboardLayoutFlow.normalizedAcross(itemsAcross: Int): Int =
    if (this == DashboardLayoutFlow.Stack || this == DashboardLayoutFlow.VerticalScroll) 1 else itemsAcross

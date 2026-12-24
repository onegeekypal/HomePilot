package pl.onegeekypal.homepurser.dashboard

import com.rickclephas.kmp.nativecoroutines.NativeCoroutines
import com.rickclephas.kmp.nativecoroutines.NativeCoroutinesState
import com.rickclephas.kmp.observableviewmodel.ViewModel
import com.rickclephas.kmp.observableviewmodel.launch
import io.ktor.client.plugins.ClientRequestException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withTimeout
import org.koin.mp.KoinPlatform
import pl.onegeekypal.homepurser.connection.ConnectionId
import pl.onegeekypal.homepurser.homeassistant.ActiveConnectionOwner
import pl.onegeekypal.homepurser.homeassistant.HomeAssistantRepository
import pl.onegeekypal.homepurser.homeassistant.OverviewRequestRejectedException
import pl.onegeekypal.homepurser.homeassistant.ServiceCall
import pl.onegeekypal.homepurser.homeassistant.dataModels.ConnectionState
import pl.onegeekypal.homepurser.homeassistant.dataModels.EntityState
import com.rickclephas.kmp.observableviewmodel.MutableStateFlow as KmpMutableStateFlow

/**
 * The Dashboard tab: Home, Room, Category and custom pages, in-place page editing, and device
 * commands with honest pending, failed and unconfirmed states.
 */
open class DashboardViewModel internal constructor(
    private val homeAssistantRepository: HomeAssistantRepository,
    private val homeLayoutRepository: HomeLayoutRepository =
        HomeLayoutRepository(CoroutineScope(SupervisorJob()), store = null),
    private val resolver: DashboardEntityResolver = DashboardEntityResolver(),
    private val factory: DashboardEntityCardFactory = DashboardEntityCardFactory(resolver),
    private val dispatcher: DashboardActionDispatcher = DashboardActionDispatcher(),
    private val activeInstanceId: StateFlow<String?> = homeAssistantRepository.activeInstanceId,
    private val activeOwner: StateFlow<ActiveConnectionOwner?> = homeAssistantRepository.activeConnectionOwner,
    /** Replaces live Home Assistant data for pages; previews and UI tests pass the sample home. */
    private val pageSourceOverride: Flow<DashboardPageSource>? = null,
    // The command path's view of Home Assistant. Tests replace these; the app uses the repository.
    private val connectionState: StateFlow<ConnectionState> = homeAssistantRepository.connectionState,
    private val entityStates: StateFlow<List<EntityState>> = homeAssistantRepository.allEntities,
    private val executeService: suspend (ServiceCall) -> Unit = { homeAssistantRepository.executeService(it) },
    private val historyRepository: EntityHistoryRepository = EntityHistoryRepository(homeAssistantRepository),
    /** Fixed histories instead of fetching them; previews and UI tests pass the sample home's. */
    private val historyOverride: Map<String, WidgetHistory>? = null,
) : ViewModel() {
    constructor() : this(
        homeAssistantRepository = KoinPlatform.getKoin().get(),
        homeLayoutRepository = KoinPlatform.getKoin().get(),
        historyRepository = KoinPlatform.getKoin().get(),
    )

    private val pagesComposer = DashboardPagesComposer(factory, resolver)

    /** Composes pages other than the visible one (seeding a new dashboard, materialising Home pins). */
    private val offscreenComposer = DashboardPagesComposer(factory, resolver)
    private val route = MutableStateFlow(DashboardRoute.home)
    private val layoutDraft = MutableStateFlow<HomeLayout?>(null)
    private val layoutUndo = MutableStateFlow<List<HomeLayout>>(emptyList())
    private val operationError = MutableStateFlow<String?>(null)
    private val actions = MutableStateFlow<Map<String, CardActionState>>(emptyMap())
    private val retryActions = mutableMapOf<String, DashboardAction>()
    private val deviceJobs = mutableMapOf<String, Job>()
    private val deviceTokens = mutableMapOf<String, Any>()
    private var commandOwner: ActiveConnectionOwner? = null

    /** Items behind bulk commands for devices that have no widget on the current page. */
    private var commandItems: List<DashboardItem> = emptyList()
    private val _pageState = KmpMutableStateFlow(viewModelScope, DashboardPageUiState())
    private var pageSource = DashboardPageSource(null, emptyMap(), emptyList(), isLoading = true)

    /** The current Dashboard tab page: Home, a Room, a Category or a custom dashboard. */
    @NativeCoroutinesState
    open val pageState: StateFlow<DashboardPageUiState> = _pageState.asStateFlow()

    init {
        viewModelScope.launch {
            activeOwner.collect { owner ->
                if (commandOwner == owner) return@collect
                commandOwner = owner
                deviceTokens.clear()
                deviceJobs.values.toList().forEach { it.cancel() }
                deviceJobs.clear()
                retryActions.clear()
                actions.value = emptyMap()
                // Edits belong to one connection; never carry a draft over to another.
                layoutDraft.value = null
                layoutUndo.value = emptyList()
                route.value = DashboardRoute.home
            }
        }

        val pageSources =
            pageSourceOverride ?: combine(
                combine(
                    homeAssistantRepository.liveEntitySnapshot,
                    homeAssistantRepository.registrySnapshot,
                    homeAssistantRepository.overviewOwner,
                ) { live, registry, owner -> Triple(live, registry, owner) },
                activeInstanceId,
                activeOwner,
                connectionState,
            ) { (live, registry, owner), instanceId, connectionOwner, connection ->
                val readiness = dashboardSnapshotReadiness(live, registry, owner)
                DashboardPageSource(
                    connectionId = connectionOwner?.connectionId,
                    resolved =
                        resolver.resolve(
                            if (readiness.sameOwner) live.states else emptyList(),
                            registry.entities,
                            registry.devices,
                            registry.areas,
                        ),
                    areas = registry.areas,
                    isLoading = instanceId != null && !readiness.displayReady,
                    isConnected = instanceId != null && connection is ConnectionState.Connected,
                )
            }

        val histories = historyOverride?.let { MutableStateFlow(it) } ?: historyRepository.histories
        viewModelScope.launch {
            combine(
                pageSources,
                combine(actions, histories) { actionStates, loaded -> actionStates to loaded },
                route,
                combine(layoutDraft, layoutUndo) { draft, undo -> draft to undo.isNotEmpty() },
                combine(
                    homeLayoutRepository.document,
                    homeLayoutRepository.error,
                    operationError,
                ) { document, stored, operation -> Triple(document, operation ?: stored, stored != null) },
            ) { source, (actionStates, loaded), currentRoute, (draft, canUndo), (document, error, unsupported) ->
                pageSource = source
                val layout = draft ?: source.connectionId?.let(document.connections::get) ?: HomeLayout()
                pagesComposer
                    .compose(
                        DashboardPagesComposer.Input(
                            resolved = source.resolved,
                            areas = source.areas,
                            layout = layout,
                            route = currentRoute,
                            actions = actionStates,
                            isEditing = draft != null,
                            canUndo = canUndo,
                            isLoading = source.isLoading,
                            histories = loaded,
                        ),
                    ).copy(isConnected = source.isConnected, error = error, layoutUnsupported = unsupported)
            }.collect { _pageState.value = it }
        }

        // Graphs: fetch history for what the visible page draws. Re-checked on every page update,
        // which the repository answers from cache until its entries go stale.
        if (historyOverride == null) {
            viewModelScope.launch {
                // Each request runs to completion (a busy home updates the page faster than history
                // loads); page updates that arrive meanwhile are conflated into the next request.
                _pageState
                    .map { page ->
                        page.sections
                            .flatMap { it.widgets }
                            .filter { it.content.needsHistory }
                            .map { it.card.entityId }
                            .toSet()
                    }.conflate()
                    .collect { needed -> historyRepository.request(needed, activeOwner.value) }
            }
        }
    }

    // MARK: - Pages (Home, Room, Category, custom dashboards)

    open fun navigate(route: DashboardRoute) {
        if (layoutDraft.value != null) return
        this.route.value = route
    }

    /** Enters in-place editing ("jiggle mode") for the current page. */
    open fun beginPageEditing() {
        if (layoutDraft.value != null || pageSource.connectionId == null) return
        layoutDraft.value = currentLayout()
        layoutUndo.value = emptyList()
        operationError.value = null
    }

    open fun undoPageEditing() {
        val previous = layoutUndo.value.lastOrNull() ?: return
        layoutDraft.value = previous
        layoutUndo.value = layoutUndo.value.dropLast(1)
    }

    open fun cancelPageEditing() {
        layoutDraft.value = null
        layoutUndo.value = emptyList()
        operationError.value = null
    }

    /** Done: saves the edited layout. Returns false (and stays editing) when it could not be saved. */
    @NativeCoroutines
    open suspend fun finishPageEditing(): Boolean {
        val draft = layoutDraft.value ?: return true
        val connectionId = pageSource.connectionId ?: return false
        return try {
            homeLayoutRepository.save(ConnectionId(connectionId), draft)
            layoutDraft.value = null
            layoutUndo.value = emptyList()
            operationError.value = null
            true
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            operationError.value = error.message ?: "Layout could not be saved"
            false
        }
    }

    open fun dismissError() {
        operationError.value = null
    }

    /**
     * Devices the Add sheet offers for the current page: everything on Home and custom dashboards,
     * the room's devices on a Room page, matching kinds on a Category page.
     */
    open fun addCandidates(): List<DashboardEntityCandidate> {
        val current = route.value
        val category = DashboardCategory.entries.firstOrNull { it.name == current.id }
        return resolver
            .candidates(pageSource.resolved)
            .filter { factory.canRender(it.entityId) && !it.isGroup }
            .filter { candidate ->
                when (current.kind) {
                    DashboardRouteKind.Room -> {
                        candidate.areaId == current.id
                    }

                    DashboardRouteKind.Category -> {
                        val entity = pageSource.resolved[candidate.entityId]
                        category != null && entity != null && category.includes(entity)
                    }

                    else -> {
                        true
                    }
                }
            }
    }

    open fun moveWidget(
        sectionId: String,
        widgetId: String,
        toIndex: Int,
    ) = changeLayout { layout ->
        val section = pageSection(sectionId) ?: return@changeLayout layout
        val from = section.widgets.indexOfFirst { it.id == widgetId }
        if (from < 0) return@changeLayout layout
        val ordered = DashboardGridEngine.moved(section.widgets, from, toIndex)
        val current = _pageState.value.route
        when (current.kind) {
            DashboardRouteKind.Home, DashboardRouteKind.Custom -> {
                // Reorder the stored pins: pins not shown right now (device not loaded) keep their
                // slot, and every pin keeps the size the user chose.
                val stored = storedPins(layout, sectionId) ?: return@changeLayout layout
                val queue = ArrayDeque(ordered.map { it.id })
                val visible = queue.toSet()
                val byId = stored.associateBy { it.identity }
                val next =
                    stored.map { pin ->
                        if (pin.identity in visible) byId[queue.removeFirst()] ?: pin else pin
                    }
                withStoredPins(layout, sectionId, next)
            }

            else -> {
                withSectionWidgets(layout, section, ordered)
            }
        }
    }

    open fun setWidgetSize(
        sectionId: String,
        widgetId: String,
        size: WidgetSize,
    ) = changeLayout { layout ->
        val section = pageSection(sectionId) ?: return@changeLayout layout
        val widget = section.widgets.firstOrNull { it.id == widgetId } ?: return@changeLayout layout
        if (size !in widget.supportedSizes) return@changeLayout layout
        val current = _pageState.value.route
        when (current.kind) {
            DashboardRouteKind.Room, DashboardRouteKind.Category -> {
                layout.withOverrides(current) { it.copy(sizes = it.sizes + (widgetId to size)) }
            }

            else -> {
                val stored = storedPins(layout, sectionId) ?: return@changeLayout layout
                withStoredPins(
                    layout,
                    sectionId,
                    stored.map {
                        if (it.identity ==
                            widgetId
                        ) {
                            it.copy(size = size)
                        } else {
                            it
                        }
                    },
                )
            }
        }
    }

    /** Removes a widget: unpins it from Home or a custom section, hides it on a Room or Category page. */
    open fun removeWidget(
        sectionId: String,
        widgetId: String,
    ) = changeLayout { layout ->
        val section = pageSection(sectionId) ?: return@changeLayout layout
        val current = _pageState.value.route
        when (current.kind) {
            DashboardRouteKind.Room, DashboardRouteKind.Category -> {
                layout.withOverrides(current) { it.copy(hidden = (it.hidden + widgetId).distinct()) }
            }

            else -> {
                val stored = storedPins(layout, sectionId) ?: return@changeLayout layout
                withStoredPins(layout, sectionId, stored.filterNot { it.identity == widgetId })
            }
        }
    }

    /** Adds devices to a section; on generated pages this brings hidden devices back. */
    open fun addWidgets(
        sectionId: String,
        entityIds: List<String>,
    ) = changeLayout { layout ->
        val entities = pageSource.resolved
        val refs = entityIds.mapNotNull { id -> entities[id]?.let { PinnedWidget(it.dynamicIdentity(), id) } }
        if (refs.isEmpty()) return@changeLayout layout
        val identities = refs.map { it.identity }.toSet()
        val current = _pageState.value.route
        when (current.kind) {
            DashboardRouteKind.Home -> {
                val pins = pinnedFavourites(layout)
                layout.copy(favourites = pins + refs.filter { ref -> pins.none { it.identity == ref.identity } })
            }

            DashboardRouteKind.Room, DashboardRouteKind.Category -> {
                // Bring hidden devices back, and remember the rest so the page shows them too.
                val shown =
                    _pageState.value.sections
                        .flatMap { it.widgets }
                        .map { it.id }
                        .toSet()
                layout.withOverrides(current) {
                    it.copy(
                        hidden = it.hidden - identities,
                        added = (it.added + identities.filterNot { id -> id in shown || id in it.hidden }).distinct(),
                    )
                }
            }

            DashboardRouteKind.Custom -> {
                updateCustomSection(layout, current.id, sectionId) { section ->
                    section.copy(
                        widgets =
                            section.widgets +
                                refs.filter { ref -> section.widgets.none { it.identity == ref.identity } },
                    )
                }
            }
        }
    }

    /** Pins or unpins a device on Home from anywhere (detail sheet, context menu). Saved at once outside editing. */
    open fun setOnHome(
        entityId: String,
        onHome: Boolean,
    ) = changeLayout { layout ->
        val entity = pageSource.resolved[entityId] ?: return@changeLayout layout
        val identity = entity.dynamicIdentity()
        val pins = pinnedFavourites(layout)
        layout.copy(
            favourites =
                if (onHome) {
                    if (pins.any { it.identity == identity }) pins else pins + PinnedWidget(identity, entityId)
                } else {
                    pins.filterNot { it.identity == identity }
                },
        )
    }

    /** Creates a custom dashboard, optionally starting from a Room or Category page's devices. */
    @NativeCoroutines
    open suspend fun createCustomDashboard(
        name: String,
        icon: String?,
        startFrom: DashboardRoute?,
    ): String? {
        val connectionId = pageSource.connectionId ?: return null
        val trimmed = name.trim().take(MAX_NAME_LENGTH)
        if (trimmed.isEmpty()) return null
        val seed =
            startFrom
                ?.let { route ->
                    val page = offscreenComposer.compose(pageInput(route))
                    page.sections.flatMap { it.widgets }.map { PinnedWidget(it.id, it.card.entityId, it.size) }
                }.orEmpty()
        val dashboard =
            CustomDashboard(
                id = newDashboardId(),
                name = trimmed,
                icon = icon,
                sections = listOf(CustomSection(newDashboardId(), null, seed)),
            )
        val layout = currentLayout()
        return try {
            homeLayoutRepository.save(
                ConnectionId(connectionId),
                layout.copy(dashboards = layout.dashboards + dashboard),
            )
            route.value = DashboardRoute.custom(dashboard.id)
            dashboard.id
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            operationError.value = error.message ?: "Dashboard could not be created"
            null
        }
    }

    open fun renameCustomDashboard(
        dashboardId: String,
        name: String,
    ) = changeLayout { layout ->
        val trimmed = name.trim().take(MAX_NAME_LENGTH)
        if (trimmed.isEmpty()) return@changeLayout layout
        layout.copy(dashboards = layout.dashboards.map { if (it.id == dashboardId) it.copy(name = trimmed) else it })
    }

    open fun deleteCustomDashboard(dashboardId: String) {
        if (route.value == DashboardRoute.custom(dashboardId)) {
            layoutDraft.value = null
            layoutUndo.value = emptyList()
            route.value = DashboardRoute.home
        }
        changeLayout { layout -> layout.copy(dashboards = layout.dashboards.filterNot { it.id == dashboardId }) }
    }

    open fun addCustomSection(title: String?) =
        changeLayout { layout ->
            val current = _pageState.value.route
            if (current.kind != DashboardRouteKind.Custom) return@changeLayout layout
            val section = CustomSection(newDashboardId(), title?.trim()?.takeIf(String::isNotEmpty))
            layout.copy(
                dashboards =
                    layout.dashboards.map {
                        if (it.id == current.id) it.copy(sections = it.sections + section) else it
                    },
            )
        }

    open fun renameCustomSection(
        sectionId: String,
        title: String?,
    ) = changeLayout { layout ->
        updateCustomSection(layout, _pageState.value.route.id, sectionId) {
            it.copy(title = title?.trim()?.takeIf(String::isNotEmpty))
        }
    }

    open fun removeCustomSection(sectionId: String) =
        changeLayout { layout ->
            val current = _pageState.value.route
            layout.copy(
                dashboards =
                    layout.dashboards.map { dashboard ->
                        if (dashboard.id == current.id) {
                            dashboard.copy(sections = dashboard.sections.filterNot { it.id == sectionId })
                        } else {
                            dashboard
                        }
                    },
            )
        }

    /** Explicit reset of every saved page layout (the way out of an unsupported layout file). */
    @NativeCoroutines
    open suspend fun resetPageLayouts() {
        layoutDraft.value = null
        layoutUndo.value = emptyList()
        operationError.value = null
        homeLayoutRepository.reset()
    }

    // MARK: - Room cards

    /** Moves a room card on Home. The order covers every room, hidden ones included. */
    open fun moveRoom(
        areaId: String,
        toIndex: Int,
    ) = changeLayout { layout ->
        val visible = _pageState.value.rooms.map { it.areaId }
        val from = visible.indexOf(areaId)
        if (from < 0) return@changeLayout layout
        val moved = DashboardGridEngine.moved(visible, from, toIndex)
        layout.copy(roomOrder = moved + _pageState.value.hiddenRooms.map { it.areaId })
    }

    open fun setRoomHidden(
        areaId: String,
        hidden: Boolean,
    ) = changeLayout { layout ->
        layout.copy(
            hiddenRooms = if (hidden) (layout.hiddenRooms + areaId).distinct() else layout.hiddenRooms - areaId,
        )
    }

    open fun setRoomCardSize(
        areaId: String,
        size: WidgetSize,
    ) = changeRoomCard(areaId) { it.copy(size = size.takeIf { size in ROOM_CARD_SIZES }) }

    /** Sets the room's icon (an `mdi:` name), or null for the Home Assistant area icon. */
    open fun setRoomCardIcon(
        areaId: String,
        icon: String?,
    ) = changeRoomCard(areaId) { it.copy(icon = icon?.takeIf(String::isNotBlank)) }

    open fun setRoomCardAccent(
        areaId: String,
        accent: RoomAccent?,
    ) = changeRoomCard(areaId) { it.copy(accent = accent) }

    /** Picks the sensor shown as the room's temperature or humidity; null is automatic. */
    open fun setRoomSensor(
        areaId: String,
        kind: RoomSensorKind,
        entityId: String?,
    ) {
        val identity = entityId?.let { pageSource.resolved[it]?.dynamicIdentity() ?: return }
        changeRoomCard(areaId) {
            when (kind) {
                RoomSensorKind.Temperature -> it.copy(temperatureSensor = identity)
                RoomSensorKind.Humidity -> it.copy(humiditySensor = identity)
            }
        }
    }

    /** Sets the card's one-tap buttons: entity IDs, or [ROOM_LIGHTS_BUTTON]. At most four. */
    open fun setRoomButtons(
        areaId: String,
        entityIds: List<String>,
    ) {
        val identities =
            entityIds
                .mapNotNull { id ->
                    if (id == ROOM_LIGHTS_BUTTON) id else pageSource.resolved[id]?.dynamicIdentity()
                }.distinct()
                .take(MAX_ROOM_BUTTONS)
        changeRoomCard(areaId) { it.copy(quickButtons = identities) }
    }

    /** Back to automatic choices for this room's card. */
    open fun resetRoomCard(areaId: String) =
        changeLayout { layout -> layout.copy(roomCards = layout.roomCards - areaId) }

    /** What the Customise Room sheet offers for [areaId], with the current choices. */
    open fun roomCustomisation(areaId: String): DashboardRoomCustomisationUiState? {
        val area = pageSource.areas.firstOrNull { it.id == areaId } ?: return null
        val options = currentLayout().roomCards[areaId] ?: RoomCardOptions()
        val members =
            pageSource.resolved.values
                .filter { it.area?.id == areaId && it.discoverable() && !it.advanced() }
        val byIdentity = members.associateBy { it.dynamicIdentity() }
        val candidates =
            resolver.candidates(members.associateBy { it.state.entityId }).filter { !it.isGroup }

        fun sensors(deviceClass: String) =
            candidates.filter {
                it.domain == "sensor" && it.deviceClass == deviceClass &&
                    pageSource.resolved[it.entityId]
                        ?.state
                        ?.state
                        ?.toDoubleOrNull() != null
            }
        val buttonDomains = setOf("light", "switch", "input_boolean", "fan", "cover", "lock")
        return DashboardRoomCustomisationUiState(
            areaId = areaId,
            title = area.name,
            options = options,
            temperatureSensors = sensors("temperature"),
            humiditySensors = sensors("humidity"),
            buttonDevices = candidates.filter { it.domain in buttonDomains && factory.canRender(it.entityId) },
            temperatureSensorEntityId = options.temperatureSensor?.let { byIdentity[it]?.state?.entityId },
            humiditySensorEntityId = options.humiditySensor?.let { byIdentity[it]?.state?.entityId },
            buttonEntityIds =
                (options.quickButtons ?: listOf(ROOM_LIGHTS_BUTTON)).mapNotNull { id ->
                    if (id == ROOM_LIGHTS_BUTTON) id else byIdentity[id]?.state?.entityId
                },
            hasLights = members.any { domain(it.state.entityId) == "light" },
        )
    }

    private fun changeRoomCard(
        areaId: String,
        transform: (RoomCardOptions) -> RoomCardOptions,
    ) = changeLayout { layout ->
        if (pageSource.areas.none { it.id == areaId }) return@changeLayout layout
        val next = transform(layout.roomCards[areaId] ?: RoomCardOptions())
        layout.copy(
            roomCards =
                if (next ==
                    RoomCardOptions()
                ) {
                    layout.roomCards - areaId
                } else {
                    layout.roomCards + (areaId to next)
                },
        )
    }

    // MARK: - Commands

    /**
     * Activates a scene from the Home scenes row. Scenes only: scripts can require inputs, which
     * the scenes row has no way to ask for.
     */
    open fun activateScene(identity: String) {
        if (connectionState.value !is ConnectionState.Connected || layoutDraft.value != null) {
            return
        }
        val instance = activeInstanceId.value ?: return
        val owner = homeAssistantRepository.overviewOwner.value ?: return
        if (owner.instanceId != instance) return
        val scene =
            _pageState.value.scenes.firstOrNull { it.identity == identity && !it.isScript && it.isAvailable } ?: return
        val key = sceneActionKey(identity)
        if (deviceJobs[key]?.isActive == true) return
        val token = Any()
        deviceTokens[key] = token

        fun current() =
            activeInstanceId.value == instance && homeAssistantRepository.overviewOwner.value == owner &&
                deviceTokens[key] === token

        actions.value = actions.value +
            (key to CardActionState(CardActionStatus.Pending, "Sending request", phase = DashboardCommandPhase.Sending))
        val job =
            viewModelScope.launch(start = CoroutineStart.LAZY) {
                try {
                    homeAssistantRepository.executeOverviewRoutine(owner, identity, scene.entityId) {
                        current() && layoutDraft.value == null
                    }
                    if (current()) actions.value = actions.value - key
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    if (current()) {
                        actions.value = actions.value + (
                            key to
                                CardActionState(
                                    CardActionStatus.Failed,
                                    error.message ?: "Scene did not start",
                                    phase = DashboardCommandPhase.Failed,
                                )
                        )
                    }
                } finally {
                    if (deviceTokens[key] === token) deviceJobs.remove(key)
                }
            }
        deviceJobs[key] = job
        job.start()
    }

    /** Turns off every light in a room straight from its Home room card. */
    open fun turnOffRoomLights(areaId: String) = setRoomLights(areaId, false)

    /** Turns every light in a room on or off from its room card. */
    open fun setRoomLights(
        areaId: String,
        on: Boolean,
    ) {
        // The room's own lights, including ones hidden on its page: hiding is a layout choice,
        // and the room card counts them. Devices added from other rooms are not included.
        val lights = pagesComposer.roomLights(pageSource.resolved, areaId).map { it.state.entityId }
        setEntitiesPower("room:$areaId", lights, on)
    }

    /** Runs a section's bulk action, e.g. turning off every light in a room. */
    open fun runBulkAction(sectionId: String) {
        val section = pageSection(sectionId) ?: return
        val action = section.bulkAction ?: return
        // Every device the label counts, including ones hidden on this page.
        setEntitiesPower(sectionId, action.entityIds, action.turnOn)
    }

    /** Switches devices that may have no widget on the current page (hidden, or on another page). */
    private fun setEntitiesPower(
        scope: String,
        entityIds: List<String>,
        on: Boolean,
    ) {
        if (layoutDraft.value != null) return
        val targets =
            entityIds.mapNotNull { id ->
                val entity = pageSource.resolved[id] ?: return@mapNotNull null
                if ((entity.state.state == "on") == on) return@mapNotNull null
                DashboardItem("bulk:$scope:$id", id, factory.richestVariant(id, entity), 0)
            }
        // Kept (bounded) so Retry still finds the items of earlier bulk commands.
        commandItems =
            (commandItems.filterNot { old -> targets.any { it.id == old.id } } + targets).takeLast(MAX_COMMAND_ITEMS)
        targets.forEach { setPower(it.id, on) }
    }

    fun primaryAction(itemId: String) = performAction(itemId, DashboardAction.Primary)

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
    ) = performAction(itemId, DashboardAction.SetPower(on))

    fun setLightColor(
        itemId: String,
        hue: Double,
        saturation: Double,
    ) = performAction(itemId, DashboardAction.SetLightColor(hue, saturation))

    fun setLightRGB(
        itemId: String,
        red: Double,
        green: Double,
        blue: Double,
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
        setLightColor(itemId, (hue + 360) % 360, if (top == 0.0) 0.0 else delta / top * 100)
    }

    fun setLightTemperature(
        itemId: String,
        kelvin: Double,
    ) = performAction(itemId, DashboardAction.SetLightTemperature(kelvin))

    fun setTemperatureRange(
        itemId: String,
        low: Double,
        high: Double,
    ) = performAction(itemId, DashboardAction.SetTemperatureRange(low, high))

    fun retryAction(itemId: String) {
        val id = activeItems().firstOrNull { it.id == itemId }?.entityId ?: return
        val key = "entity:$id"
        if (actions.value[key]?.canRetry != true) return
        retryActions[key]?.let { performAction(itemId, it) }
    }

    fun dismissActionError(itemId: String) {
        val id = activeItems().firstOrNull { it.id == itemId }?.entityId ?: return
        val key = "entity:$id"
        if (actions.value[key]?.status != CardActionStatus.Failed) return
        retryActions.remove(key)
        actions.value = actions.value - key
    }

    private fun performAction(
        itemId: String,
        requested: DashboardAction,
    ) {
        if (layoutDraft.value != null || connectionState.value !is ConnectionState.Connected) {
            return
        }
        val instance = activeInstanceId.value ?: return
        val item = activeItems().firstOrNull { it.id == itemId } ?: return
        val id = item.entityId
        val entity = pageSource.resolved[id] ?: return
        val key = "entity:$id"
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
        deviceJobs.remove(key)?.cancel()
        retryActions.remove(key)

        fun current() = activeInstanceId.value == instance && deviceTokens[key] === token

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
                    executeService(dispatcher.serviceCall(card, action))
                    if (!current()) return@launch
                    update(DashboardCommandPhase.AwaitingDevice)
                    val confirmed =
                        withTimeout(CONFIRMATION_TIMEOUT_MS) {
                            combine(
                                entityStates,
                                connectionState,
                                activeInstanceId,
                            ) { states, connection, active ->
                                val latest = states.firstOrNull { it.entityId == id }?.let { entity.copy(state = it) }
                                when {
                                    active != instance || connection !is ConnectionState.Connected ||
                                        latest?.available() != true -> false

                                    (action != DashboardAction.Stop || latest.state != entity.state) &&
                                        action.confirmedBy(latest) -> true

                                    else -> null
                                }
                            }.first { it != null } == true
                        }
                    if (confirmed) {
                        update(DashboardCommandPhase.Idle)
                    } else {
                        update(
                            DashboardCommandPhase.Unconfirmed,
                            "Outcome unknown. Check the device before trying again.",
                        )
                    }
                } catch (_: TimeoutCancellationException) {
                    update(DashboardCommandPhase.Unconfirmed, "Device did not confirm. Outcome unknown.")
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    val rejected =
                        error is OverviewRequestRejectedException ||
                            (error is ClientRequestException && error.response.status.value != HTTP_TIMEOUT)
                    // A rejected lock command is never offered for retry: locks are confirmed each time.
                    val retry = rejected && !id.startsWith("lock.")
                    if (current() && retry) retryActions[key] = action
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

    // MARK: - Layout helpers

    private fun activeItems(): List<DashboardItem> = pagesComposer.items + offscreenComposer.items + commandItems

    private fun currentLayout(): HomeLayout =
        layoutDraft.value
            ?: pageSource.connectionId?.let { homeLayoutRepository.layout(ConnectionId(it)) }
            ?: HomeLayout()

    private fun pageInput(route: DashboardRoute): DashboardPagesComposer.Input =
        DashboardPagesComposer.Input(
            resolved = pageSource.resolved,
            areas = pageSource.areas,
            layout = currentLayout(),
            route = route,
            actions = actions.value,
            isEditing = false,
            canUndo = false,
            isLoading = pageSource.isLoading,
        )

    private fun pageSection(sectionId: String): DashboardPageSectionUiState? =
        _pageState.value.sections.firstOrNull { it.id == sectionId }

    /** While editing, changes join the draft and its undo stack; otherwise they are saved at once. */
    private fun changeLayout(transform: (HomeLayout) -> HomeLayout) {
        val draft = layoutDraft.value
        if (draft != null) {
            val next = transform(draft)
            if (next == draft) return
            layoutUndo.value = (layoutUndo.value + draft).takeLast(MAX_UNDO_STATES)
            layoutDraft.value = next
            return
        }
        val connectionId = pageSource.connectionId ?: return
        val current = currentLayout()
        val next = transform(current)
        if (next == current) return
        viewModelScope.launch {
            try {
                homeLayoutRepository.save(ConnectionId(connectionId), next)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                operationError.value = error.message ?: "Layout could not be saved"
            }
        }
    }

    /** Applies [transform] to the overrides of a Room or Category page. */
    private fun HomeLayout.withOverrides(
        route: DashboardRoute,
        transform: (PageOverrides) -> PageOverrides,
    ): HomeLayout =
        when (route.kind) {
            DashboardRouteKind.Room -> {
                val areaId = route.id ?: return this
                copy(rooms = rooms + (areaId to transform(rooms[areaId] ?: PageOverrides())))
            }

            DashboardRouteKind.Category -> {
                val category = DashboardCategory.entries.firstOrNull { it.name == route.id } ?: return this
                copy(categories = categories + (category to transform(categories[category] ?: PageOverrides())))
            }

            else -> {
                this
            }
        }

    private fun pinnedFavourites(layout: HomeLayout): List<PinnedWidget> {
        layout.favourites?.let { return it }
        val home =
            if (_pageState.value.route.kind == DashboardRouteKind.Home) {
                _pageState.value
            } else {
                offscreenComposer.compose(pageInput(DashboardRoute.home))
            }
        return home.sections
            .firstOrNull { it.id == FAVOURITES_SECTION }
            ?.widgets
            .orEmpty()
            .map { PinnedWidget(it.id, it.card.entityId) }
    }

    /** Writes a Room or Category page's widget order to its overrides. */
    private fun withSectionWidgets(
        layout: HomeLayout,
        section: DashboardPageSectionUiState,
        widgets: List<DashboardWidgetUiState>,
    ): HomeLayout {
        val current = _pageState.value.route
        val pins = widgets.map { widget -> PinnedWidget(widget.id, widget.card.entityId, widget.size) }
        return when (current.kind) {
            DashboardRouteKind.Room -> {
                layout.withOverrides(current) { it.copy(order = pins.map(PinnedWidget::identity)) }
            }

            DashboardRouteKind.Category -> {
                // One order for the whole category: other room groups keep their place.
                val order =
                    _pageState.value.sections.flatMap {
                        if (it.id == section.id) pins.map(PinnedWidget::identity) else it.widgets.map { w -> w.id }
                    }
                layout.withOverrides(current) { it.copy(order = order) }
            }

            // Home and custom sections edit their stored pins directly (storedPins).
            DashboardRouteKind.Home, DashboardRouteKind.Custom -> {
                layout
            }
        }
    }

    /**
     * The saved pins behind a Home or custom section, including pins whose device is not shown
     * right now. Home's suggestions become real pins on the first change. Null for other pages.
     */
    private fun storedPins(
        layout: HomeLayout,
        sectionId: String,
    ): List<PinnedWidget>? {
        val route = _pageState.value.route
        return when (route.kind) {
            DashboardRouteKind.Home -> {
                pinnedFavourites(layout)
            }

            DashboardRouteKind.Custom -> {
                layout.dashboards
                    .firstOrNull { it.id == route.id }
                    ?.sections
                    ?.firstOrNull { it.id == sectionId }
                    ?.widgets
            }

            else -> {
                null
            }
        }
    }

    private fun withStoredPins(
        layout: HomeLayout,
        sectionId: String,
        pins: List<PinnedWidget>,
    ): HomeLayout {
        val route = _pageState.value.route
        return when (route.kind) {
            DashboardRouteKind.Home -> layout.copy(favourites = pins)
            DashboardRouteKind.Custom -> updateCustomSection(layout, route.id, sectionId) { it.copy(widgets = pins) }
            else -> layout
        }
    }

    private fun updateCustomSection(
        layout: HomeLayout,
        dashboardId: String?,
        sectionId: String,
        transform: (CustomSection) -> CustomSection,
    ): HomeLayout =
        layout.copy(
            dashboards =
                layout.dashboards.map { dashboard ->
                    if (dashboard.id != dashboardId) {
                        dashboard
                    } else {
                        dashboard.copy(
                            sections = dashboard.sections.map { if (it.id == sectionId) transform(it) else it },
                        )
                    }
                },
        )

    private companion object {
        const val MAX_UNDO_STATES = 50
        const val MAX_COMMAND_ITEMS = 100
        const val MAX_NAME_LENGTH = 50
        const val CONFIRMATION_TIMEOUT_MS = 10_000L
        const val HTTP_TIMEOUT = 408
        const val FAVOURITES_SECTION = "favourites"
        const val MAX_ROOM_BUTTONS = 4
        val ROOM_CARD_SIZES = setOf(WidgetSize.Small, WidgetSize.Wide, WidgetSize.Large)
    }
}

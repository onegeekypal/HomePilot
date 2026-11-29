package pl.onegeekypal.homepilot.dashboard

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import pl.onegeekypal.homepilot.homeassistant.ActiveConnectionOwner
import pl.onegeekypal.homepilot.homeassistant.ScriptFieldEligibility
import pl.onegeekypal.homepilot.homeassistant.dataModels.AreaInfo
import pl.onegeekypal.homepilot.homeassistant.dataModels.ConnectionState
import pl.onegeekypal.homepilot.homeassistant.dataModels.DeviceRegistryEntry
import pl.onegeekypal.homepilot.homeassistant.dataModels.EntityRegistryEntry
import pl.onegeekypal.homepilot.homeassistant.dataModels.EntityState

/**
 * Turns the Home Assistant snapshot, the stored dashboards and the edit session into dashboard UI state.
 *
 * Owns the caches that survive between projections (the last complete snapshot, dynamic block
 * composition and favourite origins). Not thread-safe: call it from one coroutine, as the ViewModel does.
 */
internal class DashboardProjection(
    private val factory: DashboardEntityCardFactory,
    private val resolver: DashboardEntityResolver,
) {
    private val projector = DashboardCardProjector(factory)
    internal val dynamicComposer = DashboardDynamicComposer(factory, resolver)
    internal val dynamicPreviewProjector = DashboardCardProjector(factory)
    internal var dynamicInstance: String? = null
        private set
    private var dynamicOwner: ActiveConnectionOwner? = null
    internal var dynamicGeneration: Long = -1
        private set
    internal var lastPreviewSnapshot: HomeAssistantSnapshot? = null
        private set
    private var previewRevision = 0L
    private var cachedSnapshot: HomeAssistantSnapshot? = null
    internal var dynamicResolved: Map<String, ResolvedEntity> = emptyMap()
        private set
    internal var dynamicItems: List<DashboardItem> = emptyList()
        private set
    internal var favouriteOrigins: Map<String, FavouriteOrigin> = emptyMap()
        private set
    internal val dynamicDetailItems = mutableMapOf<String, List<DashboardItem>>()

    fun project(
        base: DashboardBase,
        actionStates: Map<String, CardActionState>,
        eligibility: Map<String, ScriptFieldEligibility>,
        session: DashboardEditSession?,
        isSaving: Boolean,
        repositoryError: String?,
        feedback: EditorFeedback,
    ): Pair<DashboardUiState, DashboardEditorState> {
        val instance = base.owner?.connectionId?.let(base.document.connections::get)
        if (dynamicOwner != base.owner || dynamicInstance != base.instanceId ||
            dynamicGeneration != base.snapshot.generation
        ) {
            if (dynamicOwner != base.owner || dynamicInstance != base.instanceId) cachedSnapshot = null
            dynamicOwner = base.owner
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
        // Runs on every entity state change: keep this linear in the number of entities.
        val stateIds = snapshot.states.mapTo(HashSet(snapshot.states.size)) { it.entityId }
        val resolved =
            resolver.resolve(
                snapshot.states +
                    snapshot.entities
                        .filter { entry -> entry.entityId !in stateIds }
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
                session.owner == base.owner && dashboards.any { it.id == draft.id }
            } ?: persistedActive
        val isEditing = session != null && active?.id == session.dashboardId && base.owner == session.owner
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
                                ownedSnapshot.commandsReady &&
                                base.connectionState is ConnectionState.Connected &&
                                (!entityId.startsWith("script.") || scriptStatus == ScriptFieldEligibility.Eligible),
                            when {
                                entity == null -> {
                                    "Unavailable: entity not found"
                                }

                                !overviewFavouriteAvailable(entity) -> {
                                    "Unavailable"
                                }

                                base.connectionState !is ConnectionState.Connected -> {
                                    "Offline"
                                }

                                ownedSnapshot.hasCompleted && !ownedSnapshot.commandsReady -> {
                                    "Updating room and device information…"
                                }

                                else -> {
                                    routineState?.message ?: eligibilityMessage
                                }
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
        // candidates() filters before a stable sort, so the basic list is the full list minus advanced entries.
        val catalogCandidates = resolver.candidates(resolved, includeAdvanced = true)
        val candidates =
            if (active == null) emptyList() else catalogCandidates.filterNot(DashboardEntityCandidate::isAdvanced)
        val discoverableEntityIdsByDevice =
            resolved.values
                .filter { it.device != null && it.discoverable() }
                .groupBy({ requireNotNull(it.device).id }, { it.state.entityId })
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
                    !ownedSnapshot.registry.isLoading && ownedSnapshot.registry.error == null &&
                    ownedSnapshot.commandsReady,
            discoveryNotice =
                when {
                    base.connectionState !is ConnectionState.Connected -> {
                        "Offline. Preview data may be unavailable or stale. Dashboards will populate when connected."
                    }

                    ownedSnapshot.registry.error != null -> {
                        ownedSnapshot.registry.error
                    }

                    ownedSnapshot.refreshNotice != null -> {
                        ownedSnapshot.refreshNotice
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
                catalogCandidates = catalogCandidates,
                registryLoading = base.snapshot.registry.isLoading,
                registryError = base.snapshot.registry.error,
                devices =
                    base.snapshot.devices
                        .filter { !it.disabled && it.disabledBy == null }
                        .map { device ->
                            DashboardDeviceCandidate(
                                device.id,
                                device.nameByUser ?: device.name ?: device.id,
                                discoverableEntityIdsByDevice[device.id].orEmpty(),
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
}

internal data class FavouriteOrigin(
    val dashboardId: String,
    val blockId: String,
    val identity: String,
    val entityId: String,
)

internal fun overviewFavouriteAvailable(entity: ResolvedEntity): Boolean =
    entity.available() || (
        entity.state.entityId.startsWith("scene.") && entity.state.state == "unknown" &&
            entity.registry?.disabled != true && entity.registry?.disabledBy == null &&
            entity.device?.disabled != true && entity.device?.disabledBy == null
    )

internal fun routineActionKey(
    dashboardId: String,
    identity: String,
): String = "routine:${dashboardId.length}:$dashboardId$identity"

internal data class HomeAssistantSnapshot(
    val states: List<EntityState>,
    val entities: List<EntityRegistryEntry>,
    val devices: List<DeviceRegistryEntry>,
    val areas: List<AreaInfo>,
    val registry: pl.onegeekypal.homepilot.homeassistant.RegistrySyncState =
        pl.onegeekypal.homepilot.homeassistant
            .RegistrySyncState(),
    val instanceId: String? = null,
    val generation: Long = -1,
    /** Live states and the last complete registry batch belong to the current connection. */
    val hasCompleted: Boolean = false,
    val systemTemperatureUnit: String? = null,
    /** No registry refresh is running or failed, so the repository will accept overview commands. */
    val commandsReady: Boolean = false,
    /** Non-blocking notice shown while the last good registry is displayed after a failed refresh. */
    val refreshNotice: String? = null,
)

internal data class DashboardBase(
    val instanceId: String?,
    val owner: ActiveConnectionOwner?,
    val connectionState: ConnectionState,
    val snapshot: HomeAssistantSnapshot,
    val document: DashboardStoreDocument,
)

internal data class EditorFeedback(
    val operationError: String?,
    val saveError: String?,
    val sessionNotice: String?,
    val initializationError: String?,
)

internal data class DashboardEditSession(
    val owner: ActiveConnectionOwner,
    val dashboardId: String,
    val original: DashboardDefinition,
    val draft: DashboardDefinition,
    val undoStack: List<DashboardDefinition> = emptyList(),
)

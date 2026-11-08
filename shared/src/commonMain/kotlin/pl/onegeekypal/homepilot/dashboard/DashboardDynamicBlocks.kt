package pl.onegeekypal.homepilot.dashboard

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.Serializable

@Serializable
enum class DashboardRoomDesign { Ledger, Panels, DeviceGrid }

@Serializable
data class DashboardDynamicRoomOverride(
    val deviceLayout: DashboardResponsiveLayout? = null,
    val presentation: DashboardDynamicPresentation? = null,
    val cardPresentation: DashboardDynamicCardPresentation? = null,
    val collapsible: Boolean? = null,
    val roomDesign: DashboardRoomDesign? = null,
)

data class DashboardDynamicRoomOptions(
    val deviceLayout: DashboardResponsiveLayout,
    val presentation: DashboardDynamicPresentation,
    val cardPresentation: DashboardDynamicCardPresentation,
    val collapsible: Boolean,
    val roomDesign: DashboardRoomDesign = DashboardRoomDesign.Panels,
)

@Serializable
enum class DashboardDynamicSourceKind { Room, Rooms, Category, Unassigned }

@Serializable
enum class DashboardEntitySelectionMode { ShowAll, ShowNone, Pick }

/** An allowlist, not a snapshot of generated cards. Identities survive temporary membership changes. */
@Serializable
data class DashboardUnassignedSelection(
    val mode: DashboardEntitySelectionMode = DashboardEntitySelectionMode.ShowAll,
    val selectedIdentities: List<String> = emptyList(),
) {
    fun includes(identity: String): Boolean =
        when (mode) {
            DashboardEntitySelectionMode.ShowAll -> true
            DashboardEntitySelectionMode.ShowNone -> false
            DashboardEntitySelectionMode.Pick -> identity in selectedIdentities
        }
}

@Serializable
enum class DashboardDynamicPresentation {
    Compact,
    Standard,
    Detailed,
    Categories,
    RoomSummaries,
    RoomControls,
    ExpandedRooms,
}

@Serializable
enum class DashboardDynamicLayout { Grid, HorizontalScroll, List }

@Serializable
enum class DashboardDynamicCardPresentation { Automatic, Compact, Control, Detailed }

@Serializable
data class DashboardDynamicSource(
    val kind: DashboardDynamicSourceKind,
    val areaId: String? = null,
    val domain: String = "light",
)

@Serializable
data class DashboardDynamicOverrides(
    val favoriteEntities: List<String> = emptyList(),
    val hiddenEntities: List<String> = emptyList(),
    val entityOrder: List<String> = emptyList(),
    val hiddenRooms: List<String> = emptyList(),
    val roomOrder: List<String> = emptyList(),
    val presentationOverrides: Map<String, CardVariant> = emptyMap(),
    val roomOverrides: Map<String, DashboardDynamicRoomOverride> = emptyMap(),
)

/** Persisted intent only. Generated membership and cards never enter the dashboard document. */
@Serializable
data class DashboardDynamicBlockDefinition(
    val source: DashboardDynamicSource,
    val presentation: DashboardDynamicPresentation = DashboardDynamicPresentation.Standard,
    // Decode-only schema 14 fields. canonicalized() removes them before writing.
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val layout: DashboardDynamicLayout? = null,
    val roomLayout: DashboardResponsiveLayout? = null,
    val deviceLayout: DashboardResponsiveLayout? = null,
    val roomPresentation: DashboardDynamicPresentation = DashboardDynamicPresentation.Standard,
    val roomsCollapsible: Boolean = false,
    val roomDesign: DashboardRoomDesign = DashboardRoomDesign.Panels,
    val groupByRoom: Boolean = false,
    val cardPresentation: DashboardDynamicCardPresentation = DashboardDynamicCardPresentation.Automatic,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val showAll: Boolean? = null,
    val aggregateActions: Boolean = true,
    val overrides: DashboardDynamicOverrides = DashboardDynamicOverrides(),
    val unassignedSelection: DashboardUnassignedSelection = DashboardUnassignedSelection(),
) {
    val isHiddenBySelection: Boolean
        get() =
            source.kind == DashboardDynamicSourceKind.Unassigned &&
                unassignedSelection.mode == DashboardEntitySelectionMode.ShowNone

    fun withSelectionMode(mode: DashboardEntitySelectionMode) =
        copy(unassignedSelection = unassignedSelection.copy(mode = mode))

    /** Caller must supply a complete, current eligible snapshot; the ViewModel enforces readiness. */
    internal fun withEntityVisible(
        identity: String,
        visible: Boolean,
        eligible: List<String>,
    ): DashboardDynamicBlockDefinition {
        require(identity in eligible) { "Device is no longer available for selection" }
        val selected =
            when (unassignedSelection.mode) {
                DashboardEntitySelectionMode.ShowAll -> eligible
                DashboardEntitySelectionMode.ShowNone -> emptyList()
                DashboardEntitySelectionMode.Pick -> unassignedSelection.selectedIdentities
            }.toMutableSet()
        if (visible) selected.add(identity) else selected.remove(identity)
        return copy(
            unassignedSelection = DashboardUnassignedSelection(DashboardEntitySelectionMode.Pick, selected.toList()),
        )
    }

    fun withSource(
        kind: DashboardDynamicSourceKind,
        areaId: String?,
    ): DashboardDynamicBlockDefinition {
        val next = DashboardDynamicSource(kind, if (kind == DashboardDynamicSourceKind.Room) areaId else null)
        return if (next == source) {
            this
        } else {
            copy(
                source = next,
                presentation =
                    if (kind ==
                        DashboardDynamicSourceKind.Rooms
                    ) {
                        DashboardDynamicPresentation.RoomSummaries
                    } else {
                        DashboardDynamicPresentation.Standard
                    },
                roomLayout =
                    if (kind == DashboardDynamicSourceKind.Rooms && roomLayout == null &&
                        layout == null
                    ) {
                        defaultDynamicRoomLayout()
                    } else {
                        roomLayout
                    },
                overrides = DashboardDynamicOverrides(),
                unassignedSelection = DashboardUnassignedSelection(),
            )
        }
    }

    fun withPresentation(value: DashboardDynamicPresentation) = canonicalized().copy(presentation = value)

    fun withRoomLayout(value: DashboardDynamicLayout) =
        copy(roomLayout = dynamicLayout(value, resolvedRoomLayout().preferredColumns()))

    fun withDeviceLayout(value: DashboardDynamicLayout) =
        copy(deviceLayout = dynamicLayout(value, resolvedDeviceLayout().preferredColumns()))

    fun withRoomColumns(value: Int) = copy(roomLayout = resolvedRoomLayout().withColumns(value))

    fun withDeviceColumns(value: Int) = copy(deviceLayout = resolvedDeviceLayout().withColumns(value))

    fun withRoomLayout(
        windowClass: DashboardWindowClass,
        value: DashboardDynamicLayout,
    ) = copy(roomLayout = resolvedRoomLayout().withLayout(windowClass, value))

    fun withDeviceLayout(
        windowClass: DashboardWindowClass,
        value: DashboardDynamicLayout,
    ) = copy(deviceLayout = resolvedDeviceLayout().withLayout(windowClass, value))

    fun withRoomColumns(
        windowClass: DashboardWindowClass,
        value: Int,
    ) = copy(roomLayout = resolvedRoomLayout().withColumns(windowClass, value))

    fun withDeviceColumns(
        windowClass: DashboardWindowClass,
        value: Int,
    ) = copy(deviceLayout = resolvedDeviceLayout().withColumns(windowClass, value))

    fun withRoomLayoutFollowing(windowClass: DashboardWindowClass) =
        copy(roomLayout = resolvedRoomLayout().following(windowClass))

    fun withDeviceLayoutFollowing(windowClass: DashboardWindowClass) =
        copy(deviceLayout = resolvedDeviceLayout().following(windowClass))

    fun withRoomArrangementFollowing(windowClass: DashboardWindowClass) =
        copy(roomLayout = resolvedRoomLayout().followingArrangement(windowClass))

    fun withDeviceArrangementFollowing(windowClass: DashboardWindowClass) =
        copy(deviceLayout = resolvedDeviceLayout().followingArrangement(windowClass))

    fun withRoomColumnsFollowing(windowClass: DashboardWindowClass) =
        copy(roomLayout = resolvedRoomLayout().followingColumns(windowClass))

    fun withDeviceColumnsFollowing(windowClass: DashboardWindowClass) =
        copy(deviceLayout = resolvedDeviceLayout().followingColumns(windowClass))

    fun withRoomPresentation(value: DashboardDynamicPresentation) = copy(roomPresentation = value)

    fun withRoomsCollapsible(value: Boolean) = copy(roomsCollapsible = value)

    fun withRoomDesign(value: DashboardRoomDesign) = copy(roomDesign = value)

    fun withGrouping(value: Boolean) = copy(groupByRoom = value)

    fun withCardPresentation(value: DashboardDynamicCardPresentation) = copy(cardPresentation = value)

    fun withAggregateActions(value: Boolean) = copy(aggregateActions = value)

    fun withFavorite(
        identity: String,
        value: Boolean,
    ) = copy(overrides = overrides.copy(favoriteEntities = overrides.favoriteEntities.setting(identity, value)))

    fun withHidden(
        identity: String,
        value: Boolean,
    ) = copy(overrides = overrides.copy(hiddenEntities = overrides.hiddenEntities.setting(identity, value)))

    fun withRoomHidden(
        areaId: String,
        value: Boolean,
    ) = copy(overrides = overrides.copy(hiddenRooms = overrides.hiddenRooms.setting(areaId, value)))

    fun withRoomOrder(areaIds: List<String>) = copy(overrides = overrides.copy(roomOrder = areaIds.distinct()))

    fun withEntityOrder(identities: List<String>) =
        copy(overrides = overrides.copy(entityOrder = identities.distinct()))

    fun withEntityPresentation(
        identity: String,
        variant: CardVariant?,
    ) = copy(
        overrides =
            overrides.copy(
                presentationOverrides =
                    if (variant ==
                        null
                    ) {
                        overrides.presentationOverrides - identity
                    } else {
                        overrides.presentationOverrides +
                            (identity to variant)
                    },
            ),
    )

    fun resolvedRoomLayout(): DashboardResponsiveLayout =
        roomLayout ?: dynamicLayout(
            if (source.kind == DashboardDynamicSourceKind.Rooms &&
                presentation == DashboardDynamicPresentation.RoomSummaries
            ) {
                layout ?: DashboardDynamicLayout.Grid
            } else {
                DashboardDynamicLayout.List
            },
        )

    fun resolvedDeviceLayout(): DashboardResponsiveLayout =
        deviceLayout ?: dynamicLayout(
            if (source.kind == DashboardDynamicSourceKind.Rooms &&
                presentation == DashboardDynamicPresentation.RoomSummaries
            ) {
                DashboardDynamicLayout.Grid
            } else {
                layout ?: DashboardDynamicLayout.Grid
            },
        )

    fun roomOptions(areaId: String): DashboardDynamicRoomOptions {
        val override = overrides.roomOverrides[areaId]
        return DashboardDynamicRoomOptions(
            override?.deviceLayout ?: resolvedDeviceLayout(),
            override?.presentation
                ?: if (source.kind == DashboardDynamicSourceKind.Rooms) roomPresentation else presentation,
            override?.cardPresentation ?: cardPresentation,
            override?.collapsible ?: roomsCollapsible,
            override?.roomDesign ?: roomDesign,
        )
    }

    fun withRoomDeviceLayout(
        areaId: String,
        value: DashboardDynamicLayout,
    ) = updateRoom(areaId) {
        it.copy(deviceLayout = dynamicLayout(value, roomOptions(areaId).deviceLayout.preferredColumns()))
    }

    fun withRoomDeviceColumns(
        areaId: String,
        value: Int,
    ) = updateRoom(areaId) {
        it.copy(deviceLayout = roomOptions(areaId).deviceLayout.withColumns(value))
    }

    fun withRoomDeviceLayout(
        areaId: String,
        windowClass: DashboardWindowClass,
        value: DashboardDynamicLayout,
    ) = updateRoom(areaId) {
        it.copy(deviceLayout = roomOptions(areaId).deviceLayout.withLayout(windowClass, value))
    }

    fun withRoomDeviceColumns(
        areaId: String,
        windowClass: DashboardWindowClass,
        value: Int,
    ) = updateRoom(areaId) {
        it.copy(deviceLayout = roomOptions(areaId).deviceLayout.withColumns(windowClass, value))
    }

    fun withRoomDeviceLayoutFollowing(
        areaId: String,
        windowClass: DashboardWindowClass,
    ): DashboardDynamicBlockDefinition {
        val layout = overrides.roomOverrides[areaId]?.deviceLayout ?: return this
        return updateRoom(areaId) { it.copy(deviceLayout = layout.following(windowClass)) }
    }

    fun withRoomDeviceArrangementFollowing(
        areaId: String,
        windowClass: DashboardWindowClass,
    ): DashboardDynamicBlockDefinition {
        val layout = overrides.roomOverrides[areaId]?.deviceLayout ?: return this
        return updateRoom(areaId) { it.copy(deviceLayout = layout.followingArrangement(windowClass)) }
    }

    fun withRoomDeviceColumnsFollowing(
        areaId: String,
        windowClass: DashboardWindowClass,
    ): DashboardDynamicBlockDefinition {
        val layout = overrides.roomOverrides[areaId]?.deviceLayout ?: return this
        return updateRoom(areaId) { it.copy(deviceLayout = layout.followingColumns(windowClass)) }
    }

    fun withRoomDeviceLayoutFollowingBlockDefaults(areaId: String) = updateRoom(areaId) { it.copy(deviceLayout = null) }

    fun withRoomContentPresentation(
        areaId: String,
        value: DashboardDynamicPresentation,
    ) = updateRoom(areaId) {
        it.copy(presentation = value)
    }

    fun withRoomCardPresentation(
        areaId: String,
        value: DashboardDynamicCardPresentation,
    ) = updateRoom(areaId) {
        it.copy(cardPresentation = value)
    }

    fun withRoomCollapsible(
        areaId: String,
        value: Boolean,
    ) = updateRoom(areaId) { it.copy(collapsible = value) }

    fun withRoomDesignOverride(
        areaId: String,
        value: DashboardRoomDesign,
    ) = updateRoom(areaId) {
        it.copy(roomDesign = value)
    }

    fun resetRoomOptions(areaId: String) =
        copy(
            overrides =
                overrides.copy(
                    roomOverrides =
                        overrides.roomOverrides - areaId,
                ),
        )

    private fun updateRoom(
        areaId: String,
        transform: (DashboardDynamicRoomOverride) -> DashboardDynamicRoomOverride,
    ): DashboardDynamicBlockDefinition {
        val next = transform(overrides.roomOverrides[areaId] ?: DashboardDynamicRoomOverride())
        val roomOverrides =
            if (next ==
                DashboardDynamicRoomOverride()
            ) {
                overrides.roomOverrides - areaId
            } else {
                overrides.roomOverrides +
                    (areaId to next)
            }
        return copy(overrides = overrides.copy(roomOverrides = roomOverrides))
    }

    internal fun canonicalized(): DashboardDynamicBlockDefinition =
        copy(
            roomLayout = resolvedRoomLayout(),
            deviceLayout = resolvedDeviceLayout(),
            layout = null,
            showAll = null,
        )

    fun validationError(): String? = runCatching { requireValid() }.exceptionOrNull()?.message

    internal fun requireValid() {
        require(source.kind != DashboardDynamicSourceKind.Room || !source.areaId.isNullOrBlank()) { "Choose a room" }
        require(source.kind != DashboardDynamicSourceKind.Category || source.domain == "light") {
            "Only Lights is supported currently"
        }
        val roomPresentations =
            listOf(
                DashboardDynamicPresentation.RoomSummaries,
                DashboardDynamicPresentation.RoomControls,
                DashboardDynamicPresentation.ExpandedRooms,
            )
        require((source.kind == DashboardDynamicSourceKind.Rooms) == (presentation in roomPresentations)) {
            "Choose a presentation supported by this source"
        }
        require(roomPresentation !in roomPresentations) { "Choose a device presentation for rooms" }
        validateDynamicLayout(resolvedRoomLayout())
        validateDynamicLayout(resolvedDeviceLayout())
        overrides.roomOverrides.forEach { (areaId, override) ->
            require(areaId.isNotBlank()) { "Room identity is required" }
            override.deviceLayout?.let(::validateDynamicLayout)
            require(override.presentation !in roomPresentations) { "Choose a device presentation for this room" }
        }
        if (source.kind == DashboardDynamicSourceKind.Rooms &&
            presentation != DashboardDynamicPresentation.RoomSummaries
        ) {
            val layouts = listOf(resolvedDeviceLayout()) + overrides.roomOverrides.values.mapNotNull { it.deviceLayout }
            DashboardWindowClass.entries.forEach { window ->
                require(
                    resolvedRoomLayout().resolved(window).flow != DashboardLayoutFlow.HorizontalScroll ||
                        layouts.none { it.resolved(window).flow == DashboardLayoutFlow.HorizontalScroll },
                ) {
                    "Horizontally scrolling rooms cannot contain horizontal device scrolling at ${window.name}. Choose Grid or List for devices."
                }
            }
        }
    }
}

/** Default only for new room collections; persisted arrangements retain their original intent. */
internal fun defaultDynamicRoomLayout(): DashboardResponsiveLayout =
    DashboardResponsiveLayout(
        phone = DashboardBreakpointLayout(DashboardLayoutFlow.Stack, 1),
        smallTablet = DashboardBreakpointOverride(DashboardLayoutFlow.Wrap, 2),
        largeTablet = DashboardBreakpointOverride(DashboardLayoutFlow.Wrap, 3),
    )

internal fun dynamicLayout(
    layout: DashboardDynamicLayout,
    columns: Int = 2,
): DashboardResponsiveLayout =
    DashboardResponsiveLayout(
        DashboardBreakpointLayout(
            when (layout) {
                DashboardDynamicLayout.Grid -> DashboardLayoutFlow.Wrap
                DashboardDynamicLayout.HorizontalScroll -> DashboardLayoutFlow.HorizontalScroll
                DashboardDynamicLayout.List -> DashboardLayoutFlow.Stack
            },
            if (layout == DashboardDynamicLayout.List) 1 else columns.coerceIn(1, 2),
        ),
    )

private fun DashboardResponsiveLayout.withColumns(value: Int): DashboardResponsiveLayout =
    withColumns(DashboardWindowClass.Narrow, value)

private fun DashboardResponsiveLayout.withLayout(
    windowClass: DashboardWindowClass,
    value: DashboardDynamicLayout,
): DashboardResponsiveLayout {
    val flow = value.flow
    return (
        when (windowClass) {
            DashboardWindowClass.Narrow -> {
                copy(
                    phone =
                        phone.copy(
                            flow = flow,
                            itemsAcross =
                                if (flow ==
                                    DashboardLayoutFlow.Stack
                                ) {
                                    1
                                } else {
                                    phone.itemsAcross
                                },
                        ),
                )
            }

            DashboardWindowClass.Regular, DashboardWindowClass.Wide -> {
                updateOverride(windowClass) { current ->
                    DashboardBreakpointOverride(
                        flow,
                        if (flow ==
                            DashboardLayoutFlow.Stack
                        ) {
                            1
                        } else {
                            current?.itemsAcross
                        },
                    )
                }
            }
        }
    ).normalizedStackColumns()
}

private fun DashboardResponsiveLayout.withColumns(
    windowClass: DashboardWindowClass,
    value: Int,
): DashboardResponsiveLayout =
    (
        when (windowClass) {
            DashboardWindowClass.Narrow -> {
                copy(
                    phone =
                        phone.copy(
                            itemsAcross =
                                if (phone.flow ==
                                    DashboardLayoutFlow.Stack
                                ) {
                                    1
                                } else {
                                    value.coerceIn(1, windowClass.maxItemsAcross)
                                },
                        ),
                )
            }

            DashboardWindowClass.Regular, DashboardWindowClass.Wide -> {
                updateOverride(windowClass) { current ->
                    DashboardBreakpointOverride(current?.flow, value.coerceIn(1, windowClass.maxItemsAcross))
                }
            }
        }
    ).normalizedStackColumns()

private fun DashboardResponsiveLayout.following(windowClass: DashboardWindowClass): DashboardResponsiveLayout =
    updateOverride(windowClass) { null }.normalizedStackColumns()

private fun DashboardResponsiveLayout.followingArrangement(
    windowClass: DashboardWindowClass,
): DashboardResponsiveLayout =
    updateOverride(windowClass) { current ->
        current?.copy(flow = null).takeUnless {
            it?.itemsAcross == null
        }
    }.normalizedStackColumns()

private fun DashboardResponsiveLayout.followingColumns(windowClass: DashboardWindowClass): DashboardResponsiveLayout =
    updateOverride(windowClass) { current ->
        current?.copy(itemsAcross = null).takeUnless {
            it?.flow == null
        }
    }.normalizedStackColumns()

private fun DashboardResponsiveLayout.normalizedStackColumns(): DashboardResponsiveLayout {
    var normalized =
        if (phone.flow == DashboardLayoutFlow.Stack &&
            phone.itemsAcross != 1
        ) {
            copy(phone = phone.copy(itemsAcross = 1))
        } else {
            this
        }
    if (normalized.resolved(DashboardWindowClass.Regular).let {
            it.flow == DashboardLayoutFlow.Stack &&
                it.itemsAcross != 1
        }
    ) {
        normalized =
            normalized.copy(
                smallTablet = (normalized.smallTablet ?: DashboardBreakpointOverride()).copy(itemsAcross = 1),
            )
    }
    if (normalized.resolved(DashboardWindowClass.Wide).let {
            it.flow == DashboardLayoutFlow.Stack && it.itemsAcross != 1
        }
    ) {
        normalized =
            normalized.copy(
                largeTablet = (normalized.largeTablet ?: DashboardBreakpointOverride()).copy(itemsAcross = 1),
            )
    }
    return normalized
}

private fun DashboardResponsiveLayout.updateOverride(
    windowClass: DashboardWindowClass,
    transform: (DashboardBreakpointOverride?) -> DashboardBreakpointOverride?,
): DashboardResponsiveLayout =
    when (windowClass) {
        DashboardWindowClass.Narrow -> this
        DashboardWindowClass.Regular -> copy(smallTablet = transform(smallTablet))
        DashboardWindowClass.Wide -> copy(largeTablet = transform(largeTablet))
    }

private val DashboardDynamicLayout.flow: DashboardLayoutFlow
    get() =
        when (this) {
            DashboardDynamicLayout.Grid -> DashboardLayoutFlow.Wrap
            DashboardDynamicLayout.HorizontalScroll -> DashboardLayoutFlow.HorizontalScroll
            DashboardDynamicLayout.List -> DashboardLayoutFlow.Stack
        }

private fun DashboardResponsiveLayout.preferredColumns(): Int =
    if (phone.flow ==
        DashboardLayoutFlow.Stack
    ) {
        2
    } else {
        phone.itemsAcross
    }

private fun validateDynamicLayout(layout: DashboardResponsiveLayout) {
    DashboardWindowClass.entries.forEach { window ->
        val breakpoint = layout.resolved(window)
        require(
            breakpoint.flow in
                listOf(DashboardLayoutFlow.Stack, DashboardLayoutFlow.Wrap, DashboardLayoutFlow.HorizontalScroll),
        ) { "Choose Grid, Horizontal Scroll, or List" }
        require(breakpoint.itemsAcross in 1..window.maxItemsAcross) { "Invalid column count for ${window.name}" }
        require(breakpoint.flow != DashboardLayoutFlow.Stack || breakpoint.itemsAcross == 1) { "List uses one column" }
    }
}

private fun List<String>.setting(
    id: String,
    value: Boolean,
): List<String> =
    if (value) {
        (this + id).distinct()
    } else {
        this -
            id
    }

internal fun Map<String, InstanceDashboards>.canonicalizeDynamicBlocks(): Map<String, InstanceDashboards> {
    fun normalize(block: DashboardContainerDefinition): DashboardContainerDefinition =
        block.copy(
            dynamicDefinition = block.dynamicDefinition?.canonicalized(),
            children = block.children.map(::normalize),
        )
    return mapValues { (_, instance) ->
        instance.copy(
            dashboards =
                instance.dashboards.map { dashboard ->
                    dashboard.copy(containers = dashboard.containers.map(::normalize))
                },
        )
    }
}

internal fun DashboardDefinition.requireValidDynamicLayoutNesting() {
    fun visit(
        block: DashboardContainerDefinition,
        horizontalAncestors: Set<DashboardWindowClass>,
    ) {
        block.dynamicDefinition?.let { definition ->
            definition.requireValid()
            val devices =
                listOf(definition.resolvedDeviceLayout()) +
                    definition.overrides.roomOverrides.values
                        .mapNotNull { it.deviceLayout }
            horizontalAncestors.forEach { window ->
                val roomsScroll =
                    definition.source.kind == DashboardDynamicSourceKind.Rooms &&
                        definition.resolvedRoomLayout().resolved(window).flow == DashboardLayoutFlow.HorizontalScroll
                val devicesScroll =
                    definition.presentation != DashboardDynamicPresentation.RoomSummaries &&
                        devices.any { it.resolved(window).flow == DashboardLayoutFlow.HorizontalScroll }
                require(!roomsScroll && !devicesScroll) {
                    "A dynamic block inside a horizontal Section cannot also scroll horizontally at ${window.name}."
                }
            }
        }
        val nextAncestors =
            horizontalAncestors +
                if (block.blockType.isSection) {
                    DashboardWindowClass.entries.filter {
                        block.effectiveResponsiveLayout().resolved(it).flow == DashboardLayoutFlow.HorizontalScroll
                    }
                } else {
                    emptyList()
                }
        block.children.forEach { visit(it, nextAncestors) }
    }
    containers.forEach { visit(it, emptySet()) }
}

enum class DashboardEntityRelevance { Primary, Secondary, Diagnostic, Hidden }

data class DashboardDynamicEntityOption(
    val identity: String,
    val entityId: String,
    val title: String,
    val relevance: DashboardEntityRelevance,
    val favorite: Boolean,
    val hidden: Boolean,
    val variants: List<CardVariant>,
)

data class DashboardDynamicRoomOption(
    val areaId: String,
    val title: String,
    val hidden: Boolean,
)

data class DashboardDynamicRoomUiState(
    val id: String,
    val areaId: String,
    val title: String,
    val summary: String,
    val options: DashboardDynamicRoomOptions,
    val section: DashboardContainerUiState,
    val icon: String? = null,
    val temperature: String? = null,
    val activeLightCount: Int? = null,
    val alert: String? = null,
    val unavailableCount: Int = 0,
)

/** Dashboard content and a complete details container. No dashboard expansion mode is attached. */
data class DashboardDynamicGroupUiState(
    val id: String,
    val title: String,
    val areaId: String?,
    val summary: String,
    val container: DashboardContainerUiState,
    val allContainer: DashboardContainerUiState,
    val totalCount: Int,
)

data class DashboardDynamicBlockUiState(
    val blockId: String,
    val definition: DashboardDynamicBlockDefinition,
    val title: String,
    val summary: String,
    val areaId: String?,
    val groups: List<DashboardDynamicGroupUiState>,
    val entities: List<DashboardDynamicEntityOption>,
    val rooms: List<DashboardDynamicRoomOption>,
    val totalCount: Int,
    val canTurnOff: Boolean,
    val isStale: Boolean,
    val roomCompositions: List<DashboardDynamicRoomUiState> = emptyList(),
    val roomsContainer: DashboardContainerUiState? = null,
)

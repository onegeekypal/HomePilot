package pl.onegeekypal.homepilot.dashboard

/** A catalog entry creates a normal, independently editable dashboard. No live template linkage. */
enum class DashboardTemplate(
    val title: String,
    val subtitle: String,
) {
    HomeOverview("Home overview", "Room summaries, lights by room, and devices without a room."),
    RoomsAndDevices("Rooms & devices", "Expanded device controls grouped by room, plus unassigned devices."),
    Lights("Lights", "Lighting controls grouped by room, including lights with no room."),
    Blank("Blank", "Start empty and build your own dashboard."),
}

data class DashboardTemplateDraft(
    val connectionId: String,
    val activationGeneration: Long,
    val template: DashboardTemplate,
    val dashboard: DashboardDefinition,
) {
    fun withUnassignedDefinition(definition: DashboardDynamicBlockDefinition): DashboardTemplateDraft {
        require(definition.source.kind == DashboardDynamicSourceKind.Unassigned)
        definition.requireValid()
        return copy(
            dashboard =
                dashboard.copy(
                    containers =
                        dashboard.containers.map {
                            if (it.dynamicDefinition?.source?.kind == DashboardDynamicSourceKind.Unassigned) {
                                it.copy(dynamicDefinition = definition)
                            } else {
                                it
                            }
                        },
                ),
        )
    }
}

internal fun dashboardFromTemplate(
    template: DashboardTemplate,
    name: String,
): DashboardDefinition {
    val rooms =
        DashboardDynamicBlockDefinition(
            source = DashboardDynamicSource(DashboardDynamicSourceKind.Rooms),
            presentation =
                if (template == DashboardTemplate.RoomsAndDevices) {
                    DashboardDynamicPresentation.ExpandedRooms
                } else {
                    DashboardDynamicPresentation.RoomSummaries
                },
            roomPresentation =
                if (template == DashboardTemplate.RoomsAndDevices) {
                    DashboardDynamicPresentation.Detailed
                } else {
                    DashboardDynamicPresentation.Standard
                },
            roomLayout = defaultDynamicRoomLayout(),
        )
    val lights =
        DashboardDynamicBlockDefinition(
            source = DashboardDynamicSource(DashboardDynamicSourceKind.Category),
            groupByRoom = true,
        )
    val unassigned =
        DashboardDynamicBlockDefinition(
            source = DashboardDynamicSource(DashboardDynamicSourceKind.Unassigned),
        )
    val definitions =
        when (template) {
            DashboardTemplate.HomeOverview -> listOf(rooms, lights, unassigned)
            DashboardTemplate.RoomsAndDevices -> listOf(rooms, unassigned)
            DashboardTemplate.Lights -> listOf(lights)
            DashboardTemplate.Blank -> emptyList()
        }
    return DashboardDefinition(
        id = newDashboardId(),
        name = name,
        rank = 0,
        containers =
            (
                (
                    if (template == DashboardTemplate.HomeOverview) {
                        DashboardOverviewKind.entries.map { overviewBlock(it, newDashboardId()) }
                    } else {
                        emptyList()
                    }
                ) +
                    definitions.map { definition ->
                        DashboardContainerDefinition(
                            id = newDashboardId(),
                            rank = 0,
                            dynamicDefinition = definition.canonicalized(),
                            responsiveLayout =
                                DashboardResponsiveLayout(
                                    DashboardBreakpointLayout(DashboardLayoutFlow.Wrap, 2),
                                ),
                        )
                    }
            ).mapIndexed { index, block -> block.copy(rank = index.toLong() * DASHBOARD_RANK_STEP) },
    )
}

internal fun suggestedDashboardName(
    base: String,
    names: List<String>,
): String {
    fun used(name: String) = names.any { it.trim().equals(name, ignoreCase = true) }
    val trimmed = base.trim().take(50)
    if (!used(trimmed)) return trimmed
    var number = 2
    while (true) {
        val suffix = " ${number++}"
        val candidate = trimmed.take(50 - suffix.length) + suffix
        if (!used(candidate)) return candidate
    }
}

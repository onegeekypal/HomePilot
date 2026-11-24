package pl.onegeekypal.homepilot.dashboard

internal fun overviewBlock(
    kind: DashboardOverviewKind,
    id: String,
): DashboardContainerDefinition =
    DashboardContainerDefinition(
        id = id,
        title =
            when (kind) {
                DashboardOverviewKind.HomeAtAGlance -> "Home at a glance"
                DashboardOverviewKind.NeedsAttention -> "Needs attention"
                DashboardOverviewKind.Favourites -> "Favourites"
            },
        rank = 0,
        overviewDefinition = DashboardOverviewDefinition(kind),
        responsiveLayout = DashboardResponsiveLayout(DashboardBreakpointLayout(DashboardLayoutFlow.Wrap, 2)),
    )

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

internal fun DashboardStoreDocument.upgradeHomeOverviewSections(): DashboardStoreDocument =
    copy(
        instances =
            instances.mapValues { (_, instance) ->
                instance.copy(
                    dashboards =
                        instance.dashboards.map { dashboard ->
                            if (!dashboard.name.trim().equals("Home", ignoreCase = true)) return@map dashboard
                            dashboard.overviewPreferences.requireValid()
                            val existing = dashboard.allBlocks()
                            val kinds = existing.mapNotNull { it.overviewDefinition?.kind }.toSet()
                            val ids = existing.map { it.id }.toMutableSet()
                            val additions =
                                DashboardOverviewKind.entries.filterNot { it in kinds }.map { kind ->
                                    val base = "home-overview-${kind.name}"
                                    var id = base
                                    var suffix = 2
                                    while (id in ids) id = "$base-${suffix++}"
                                    check(ids.add(id))
                                    overviewBlock(kind, id).also { it.requireValidOverviewContent() }
                                }
                            if (additions.isEmpty()) {
                                dashboard
                            } else {
                                dashboard.copy(
                                    containers =
                                        (additions + dashboard.containers.sortedBy { it.rank }).mapIndexed {
                                            index,
                                            block,
                                            ->
                                            block.copy(rank = index.toLong() * DASHBOARD_RANK_STEP)
                                        },
                                )
                            }
                        },
                )
            },
    )

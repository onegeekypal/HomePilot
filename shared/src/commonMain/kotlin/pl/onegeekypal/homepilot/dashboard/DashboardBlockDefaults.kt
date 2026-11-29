package pl.onegeekypal.homepilot.dashboard

// Default blocks, labels and layout conversions used when the dashboard ViewModel creates or edits blocks.

internal fun defaultBlock(type: DashboardBlockType): DashboardContainerDefinition =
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
        -> {
            DashboardContainerDefinition(
                id = newDashboardId(),
                rank = 0,
                blockType = DashboardBlockType.VerticalSection,
                responsiveLayout = DashboardResponsiveLayout(DashboardBreakpointLayout(DashboardLayoutFlow.Stack)),
            )
        }
    }

internal fun normalizeTitle(title: String?): String? =
    title?.trim()?.takeIf(String::isNotEmpty)?.also {
        require(it.length <= 50) { "Container title must contain at most 50 characters" }
    }

internal fun DashboardFragmentType.canonicalLayoutPreset(): ContainerLayoutPreset =
    when (this) {
        DashboardFragmentType.QuickActions -> ContainerLayoutPreset.ControlRow
        DashboardFragmentType.AtAGlance -> ContainerLayoutPreset.AdaptiveGrid
        DashboardFragmentType.DeviceSpotlight -> ContainerLayoutPreset.FeaturePanel
        DashboardFragmentType.Metrics -> ContainerLayoutPreset.StatusList
        DashboardFragmentType.Browse -> ContainerLayoutPreset.HorizontalStrip
    }

internal fun DashboardFragmentType.typeLabel(): String =
    when (this) {
        DashboardFragmentType.QuickActions -> "Quick Actions"
        DashboardFragmentType.AtAGlance -> "At a Glance"
        DashboardFragmentType.DeviceSpotlight -> "Device Spotlight"
        DashboardFragmentType.Metrics -> "Metrics"
        DashboardFragmentType.Browse -> "Browse"
    }

internal fun ContainerLayoutPreset.typeLabel(): String =
    when (this) {
        ContainerLayoutPreset.AdaptiveGrid -> "Adaptive Grid"
        ContainerLayoutPreset.ControlRow -> "Control Row"
        ContainerLayoutPreset.HorizontalStrip -> "Horizontal Strip"
        ContainerLayoutPreset.StatusList -> "Status List"
        ContainerLayoutPreset.FeaturePanel -> "Feature Panel"
        ContainerLayoutPreset.AutoFit -> "Auto Fit"
    }

internal fun DashboardCollectionFlow.asDashboardLayoutFlow(): DashboardLayoutFlow =
    when (this) {
        DashboardCollectionFlow.Expand -> DashboardLayoutFlow.Wrap
        DashboardCollectionFlow.VerticalScroll -> DashboardLayoutFlow.VerticalScroll
        DashboardCollectionFlow.HorizontalScroll -> DashboardLayoutFlow.HorizontalScroll
    }

internal fun DashboardLayoutFlow.normalizedAcross(itemsAcross: Int): Int =
    if (this == DashboardLayoutFlow.Stack || this == DashboardLayoutFlow.VerticalScroll) 1 else itemsAcross

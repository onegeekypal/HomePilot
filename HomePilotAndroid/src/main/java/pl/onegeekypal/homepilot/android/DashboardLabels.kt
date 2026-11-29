package pl.onegeekypal.homepilot.android

import pl.onegeekypal.homepilot.dashboard.ContainerFlow
import pl.onegeekypal.homepilot.dashboard.ContainerLayoutPreset
import pl.onegeekypal.homepilot.dashboard.DashboardBlockType
import pl.onegeekypal.homepilot.dashboard.DashboardCardSize
import pl.onegeekypal.homepilot.dashboard.DashboardCollectionFlow
import pl.onegeekypal.homepilot.dashboard.DashboardContainerUiState
import pl.onegeekypal.homepilot.dashboard.DashboardDynamicSourceKind
import pl.onegeekypal.homepilot.dashboard.DashboardFragmentType
import pl.onegeekypal.homepilot.dashboard.DashboardHeaderActionType
import pl.onegeekypal.homepilot.dashboard.DashboardHeadingSize
import pl.onegeekypal.homepilot.dashboard.DashboardWindowClass

internal val ContainerLayoutPreset.displayName: String
    get() =
        when (this) {
            ContainerLayoutPreset.AdaptiveGrid -> "Adaptive grid"
            ContainerLayoutPreset.ControlRow -> "Control row"
            ContainerLayoutPreset.HorizontalStrip -> "Horizontal strip"
            ContainerLayoutPreset.StatusList -> "Status list"
            ContainerLayoutPreset.FeaturePanel -> "Feature panel"
            ContainerLayoutPreset.AutoFit -> "Auto fit"
        }

internal fun cardHeightMatchingHelp(size: DashboardCardSize): String =
    when (size) {
        DashboardCardSize.Small -> "Small matches a 1-row Control Grid."
        DashboardCardSize.Medium -> "Medium matches a 2-row Control Grid."
        DashboardCardSize.Large -> "Large matches a 3-row Control Grid."
    }

internal val DashboardFragmentType.displayName: String
    get() =
        when (this) {
            DashboardFragmentType.QuickActions -> "Quick Actions"
            DashboardFragmentType.AtAGlance -> "At a Glance"
            DashboardFragmentType.DeviceSpotlight -> "Device Spotlight"
            DashboardFragmentType.Metrics -> "Metrics"
            DashboardFragmentType.Browse -> "Browse"
        }

internal val DashboardFragmentType.description: String
    get() =
        when (this) {
            DashboardFragmentType.QuickActions -> "Direct controls for lights, switches, and fans"
            DashboardFragmentType.AtAGlance -> "Security and device state at a glance"
            DashboardFragmentType.DeviceSpotlight -> "One full-size climate, cover, or lock control"
            DashboardFragmentType.Metrics -> "A compact list of sensor readings"
            DashboardFragmentType.Browse -> "A compact rail of controllable devices"
        }

private fun DashboardFragmentType.supports(domain: String): Boolean =
    when (this) {
        DashboardFragmentType.QuickActions -> domain in setOf("light", "switch", "input_boolean", "fan")
        DashboardFragmentType.AtAGlance -> domain in setOf("binary_sensor", "lock", "cover", "climate")
        DashboardFragmentType.DeviceSpotlight -> domain in setOf("climate", "cover", "lock")
        DashboardFragmentType.Metrics -> domain == "sensor"
        DashboardFragmentType.Browse ->
            domain in
                setOf("light", "switch", "input_boolean", "fan", "cover", "climate", "lock")
    }

internal fun DashboardBlockType.displayName(): String =
    when (this) {
        DashboardBlockType.Heading -> "Heading"
        DashboardBlockType.CardGrid -> "Control Grid"
        DashboardBlockType.CardCollection -> "Device Collection"
        DashboardBlockType.FeatureCard -> "Featured Control"
        DashboardBlockType.VerticalSection -> "Section"
        DashboardBlockType.HorizontalSection -> "Section"
    }

internal fun DashboardBlockType.description(): String =
    when (this) {
        DashboardBlockType.Heading -> "A text heading. It does not contain cards or blocks."
        DashboardBlockType.CardGrid -> "A fixed-capacity group of cards, arranged in rows."
        DashboardBlockType.CardCollection -> "A flexible collection of cards that can wrap or scroll."
        DashboardBlockType.FeatureCard -> "One card with more space for its content."
        DashboardBlockType.VerticalSection,
        DashboardBlockType.HorizontalSection,
        -> "A group of child blocks. Add cards inside those blocks."
    }

internal fun DashboardContainerUiState.inspectorExplanation(): String =
    dynamicBlock?.let { dynamic ->
        when (dynamic.definition.source.kind) {
            DashboardDynamicSourceKind.Room -> "Devices discovered from one Home Assistant room."
            DashboardDynamicSourceKind.Rooms -> "Discovered rooms, shown as summaries or expanded controls."
            DashboardDynamicSourceKind.Category -> "Light controls discovered from Home Assistant."
            DashboardDynamicSourceKind.Unassigned -> "Non-light controls and sensors without a Home Assistant room."
        }
    } ?: blockType.description()

internal fun DashboardContainerUiState.contentSummary(): String =
    cardCapacity?.let { capacity -> "${cards.size} of $capacity cards" }
        ?: "${cards.size} ${if (cards.size == 1) "card" else "cards"}"

private fun DashboardContainerUiState.inspectorLayoutSummary(): String =
    when (blockType) {
        DashboardBlockType.CardGrid -> "$gridCapacity cards • responsive wrap"
        DashboardBlockType.CardCollection -> "Responsive • ${cardSize.displayName()}"
        DashboardBlockType.FeatureCard -> cardSize.displayName()
        DashboardBlockType.Heading -> headingSize.displayName()
        DashboardBlockType.VerticalSection, DashboardBlockType.HorizontalSection,
        -> "${children.size} blocks"
    }

internal fun DashboardCollectionFlow.displayName(): String =
    when (this) {
        DashboardCollectionFlow.Expand -> "Expand"
        DashboardCollectionFlow.VerticalScroll -> "Vertical scroll"
        DashboardCollectionFlow.HorizontalScroll -> "Horizontal scroll"
    }

internal fun DashboardCardSize.displayName(): String =
    when (this) {
        DashboardCardSize.Small -> "Small"
        DashboardCardSize.Medium -> "Medium"
        DashboardCardSize.Large -> "Large"
    }

internal fun DashboardHeadingSize.displayName(): String =
    when (this) {
        DashboardHeadingSize.Small -> "Small"
        DashboardHeadingSize.Medium -> "Medium"
        DashboardHeadingSize.Large -> "Large"
    }

private fun DashboardBlockType.acceptsCards(): Boolean =
    this in setOf(DashboardBlockType.CardGrid, DashboardBlockType.CardCollection, DashboardBlockType.FeatureCard)

internal fun compatibleParentTargets(
    block: DashboardContainerUiState,
    allContainers: List<DashboardContainerUiState>,
): List<DashboardContainerUiState> {
    val currentParentId = allContainers.firstOrNull { it.children.any { child -> child.id == block.id } }?.id
    return allContainers.filter { target ->
        target.id != block.id &&
            target.id != currentParentId &&
            !block.containsBlock(target.id) &&
            target.acceptsChildBlock(block)
    }
}

private fun DashboardContainerUiState.acceptsChildBlock(block: DashboardContainerUiState): Boolean =
    blockType.isSection && !isSectionChildCapacityReached

private fun DashboardContainerUiState.containsBlock(id: String): Boolean =
    this.id == id || children.any { it.containsBlock(id) }

internal val DashboardHeaderActionType.displayName: String
    get() =
        when (this) {
            DashboardHeaderActionType.Toggle -> "Toggle"
            DashboardHeaderActionType.TurnOn -> "Turn on"
            DashboardHeaderActionType.TurnOff -> "Turn off"
            DashboardHeaderActionType.Open -> "Open"
            DashboardHeaderActionType.Close -> "Close"
            DashboardHeaderActionType.Stop -> "Stop"
            DashboardHeaderActionType.Lock -> "Lock"
            DashboardHeaderActionType.Unlock -> "Unlock"
        }

internal val DashboardWindowClass.previewName: String
    get() =
        when (this) {
            DashboardWindowClass.Narrow -> "Phone"
            DashboardWindowClass.Regular -> "Small Tablet"
            DashboardWindowClass.Wide -> "Large Tablet"
        }

internal val ContainerFlow.displayName: String
    get() = name.lowercase().replaceFirstChar { it.uppercase() }

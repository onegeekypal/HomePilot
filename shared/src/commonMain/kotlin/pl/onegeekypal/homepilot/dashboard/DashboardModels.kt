package pl.onegeekypal.homepilot.dashboard

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

const val DASHBOARD_SCHEMA_VERSION = 20
const val DASHBOARD_RANK_STEP = 1024L

@Serializable(with = DashboardStoreDocumentSerializer::class)
data class DashboardStoreDocument(
    val schemaVersion: Int = DASHBOARD_SCHEMA_VERSION,
    val connections: Map<String, InstanceDashboards> = emptyMap(),
)

@Serializable
data class InstanceDashboards(
    val activeDashboardId: String,
    val dashboards: List<DashboardDefinition>,
)

@Serializable
data class DashboardDefinition(
    val id: String,
    val name: String,
    val scope: DashboardScope = DashboardScope.All,
    val rank: Long,
    val containers: List<DashboardContainerDefinition> = emptyList(),
    val overviewPreferences: DashboardOverviewPreferences = DashboardOverviewPreferences(),
)

@Serializable
data class DashboardContainerDefinition(
    val id: String,
    val title: String? = null,
    val rank: Long,
    val blockType: DashboardBlockType = DashboardBlockType.CardCollection,
    val subtitle: String? = null,
    val headingSize: DashboardHeadingSize = DashboardHeadingSize.Medium,
    val gridRows: Int = 1,
    val gridColumns: Int = 2,
    val collectionFlow: DashboardCollectionFlow = DashboardCollectionFlow.Expand,
    val cardSize: DashboardCardSize = DashboardCardSize.Small,
    val visibleRows: Int = 2,
    val sectionAxis: DashboardSectionAxis = DashboardSectionAxis.Vertical,
    val sectionHorizontalMode: DashboardSectionHorizontalMode = DashboardSectionHorizontalMode.Scroll,
    val sectionFixedBlockCount: Int = 2,
    val sectionNarrowLayout: DashboardSectionNarrowLayout = DashboardSectionNarrowLayout.Stack,
    val responsiveLayout: DashboardResponsiveLayout? = null,
    val gridCapacity: Int? = null,
    val isCollapsible: Boolean = false,
    val headerIcon: String? = null,
    val headerItems: List<DashboardHeaderItem> = emptyList(),
    val children: List<DashboardContainerDefinition> = emptyList(),
    val layoutPreset: ContainerLayoutPreset = ContainerLayoutPreset.AdaptiveGrid,
    val fragmentType: DashboardFragmentType? = null,
    val items: List<DashboardItem> = emptyList(),
    val dynamicDefinition: DashboardDynamicBlockDefinition? = null,
    val overviewDefinition: DashboardOverviewDefinition? = null,
)

@Serializable
enum class DashboardBlockType {
    Heading,
    CardGrid,
    CardCollection,
    FeatureCard,
    VerticalSection,
    HorizontalSection,
    ;

    val isSection: Boolean
        get() =
            this == VerticalSection || this == HorizontalSection
}

@Serializable
enum class DashboardHeadingSize {
    Small,
    Medium,
    Large,
}

@Serializable
enum class DashboardCardSize {
    Small,
    Medium,
    Large,
}

val DashboardCardSize.rowSpan: Int
    get() =
        when (this) {
            DashboardCardSize.Small -> 1
            DashboardCardSize.Medium -> 2
            DashboardCardSize.Large -> 3
        }

object DashboardCardHeightLattice {
    const val GAP_POINTS: Int = 12
    const val SMALL_POINTS: Int = 112
    const val MEDIUM_POINTS: Int = 236
    const val LARGE_POINTS: Int = 360

    fun points(size: DashboardCardSize): Int =
        when (size) {
            DashboardCardSize.Small -> SMALL_POINTS
            DashboardCardSize.Medium -> MEDIUM_POINTS
            DashboardCardSize.Large -> LARGE_POINTS
        }

    fun blockHeight(rowSpan: Int): Int {
        val rows = rowSpan.coerceIn(1, 3)
        return rows * SMALL_POINTS + (rows - 1) * GAP_POINTS
    }
}

@Serializable
enum class DashboardCollectionFlow {
    Expand,
    VerticalScroll,
    HorizontalScroll,
}

@Serializable
enum class DashboardSectionAxis {
    Vertical,
    Horizontal,
}

@Serializable
enum class DashboardSectionHorizontalMode {
    Scroll,
    Fixed,
}

@Serializable
enum class DashboardSectionNarrowLayout {
    Stack,
    Scroll,
}

@Serializable
enum class DashboardLayoutFlow {
    Stack,
    Wrap,
    HorizontalScroll,
    VerticalScroll,
}

@Serializable
data class DashboardBreakpointLayout(
    val flow: DashboardLayoutFlow,
    val itemsAcross: Int = 1,
)

@Serializable
data class DashboardBreakpointOverride(
    val flow: DashboardLayoutFlow? = null,
    val itemsAcross: Int? = null,
)

@Serializable
data class DashboardResponsiveLayout(
    val phone: DashboardBreakpointLayout,
    val smallTablet: DashboardBreakpointOverride? = null,
    val largeTablet: DashboardBreakpointOverride? = null,
) {
    fun resolved(windowClass: DashboardWindowClass): DashboardBreakpointLayout {
        val small = phone.applying(smallTablet)
        val large = small.applying(largeTablet)
        return when (windowClass) {
            DashboardWindowClass.Narrow -> phone
            DashboardWindowClass.Regular -> small
            DashboardWindowClass.Wide -> large
        }
    }

    private fun DashboardBreakpointLayout.applying(override: DashboardBreakpointOverride?): DashboardBreakpointLayout =
        override?.let {
            copy(
                flow = it.flow ?: flow,
                itemsAcross = it.itemsAcross ?: itemsAcross,
            )
        } ?: this
}

@Serializable
data class DashboardHeaderItem(
    val id: String,
    val entityId: String,
    val kind: DashboardHeaderItemKind,
    val action: DashboardHeaderActionType? = null,
    val label: String? = null,
)

/** Runtime-only presentation for a persisted header item. */
data class DashboardHeaderItemUiState(
    val id: String,
    val entityId: String,
    val kind: DashboardHeaderItemKind,
    val action: DashboardHeaderActionType? = null,
    val label: String? = null,
    val displayState: String? = null,
)

@Serializable
enum class DashboardHeaderItemKind {
    Status,
    Action,
}

const val DASHBOARD_HEADER_ITEM_LIMIT = 5

fun DashboardContainerDefinition.effectiveHeaderItems(): List<DashboardHeaderItem> = headerItems

@Serializable
enum class DashboardHeaderActionType {
    Toggle,
    TurnOn,
    TurnOff,
    Open,
    Close,
    Stop,
    Lock,
    Unlock,
}

fun DashboardBlockType.displayName(): String =
    when (this) {
        DashboardBlockType.Heading -> "Heading"
        DashboardBlockType.CardGrid -> "Card Grid"
        DashboardBlockType.CardCollection -> "Card Collection"
        DashboardBlockType.FeatureCard -> "Feature Card"
        DashboardBlockType.VerticalSection -> "Vertical Section"
        DashboardBlockType.HorizontalSection -> "Horizontal Section"
    }

fun DashboardContainerDefinition.cardCapacity(): Int? =
    when (blockType) {
        DashboardBlockType.CardGrid -> {
            gridCapacity?.coerceIn(1, 9)
                ?: (gridRows.coerceIn(1, 3) * gridColumns.coerceIn(1, 3))
        }

        DashboardBlockType.FeatureCard -> {
            1
        }

        else -> {
            null
        }
    }

fun DashboardContainerDefinition.acceptsCards(): Boolean =
    dynamicDefinition == null &&
        blockType in
        setOf(DashboardBlockType.CardGrid, DashboardBlockType.CardCollection, DashboardBlockType.FeatureCard)

fun DashboardContainerDefinition.allBlocks(): List<DashboardContainerDefinition> =
    listOf(this) + children.flatMap { it.allBlocks() }

fun DashboardDefinition.allBlocks(): List<DashboardContainerDefinition> = containers.flatMap { it.allBlocks() }

fun DashboardDefinition.allItems(): List<DashboardItem> = allBlocks().flatMap { it.items }

internal fun DashboardContainerDefinition.hasBlockingWarning(): Boolean =
    (isCollapsible && title.isNullOrBlank()) ||
        (blockType == DashboardBlockType.CardGrid && cardCapacity()?.let { items.size > it } == true)

fun DashboardHeaderActionType.supports(domain: String): Boolean =
    when (domain) {
        "light", "switch", "input_boolean", "fan" -> {
            this in
                setOf(
                    DashboardHeaderActionType.Toggle,
                    DashboardHeaderActionType.TurnOn,
                    DashboardHeaderActionType.TurnOff,
                )
        }

        "cover" -> {
            this in
                setOf(DashboardHeaderActionType.Open, DashboardHeaderActionType.Close, DashboardHeaderActionType.Stop)
        }

        "lock" -> {
            this in setOf(DashboardHeaderActionType.Lock, DashboardHeaderActionType.Unlock)
        }

        else -> {
            false
        }
    }

@Serializable
sealed interface DashboardScope {
    @Serializable
    data object All : DashboardScope

    @Serializable
    data class Area(
        val areaId: String,
    ) : DashboardScope
}

@Serializable
data class DashboardItem(
    val id: String,
    val rank: Long,
    val content: DashboardCardContentDefinition? = null,
) {
    constructor(
        id: String,
        entityId: String,
        variant: CardVariant,
        rank: Long,
        options: CardOptions = CardOptions(),
    ) : this(
        id = id,
        rank = rank,
        content = DashboardCardContentDefinition.entity(entityId, variant, options),
    )

    val contentType: DashboardCardContentType
        get() = content?.type ?: DashboardCardContentType.Entity

    val entityContent: DashboardEntityCardDefinition?
        get() = content?.entity

    val entityId: String
        get() = requireNotNull(entityContent) { "Card is not an entity card" }.entityId

    val variant: CardVariant
        get() = requireNotNull(entityContent) { "Card is not an entity card" }.variant

    val options: CardOptions
        get() = requireNotNull(entityContent) { "Card is not an entity card" }.options

    fun withEntityVariant(variant: CardVariant): DashboardItem =
        copy(
            content =
                requireNotNull(
                    content,
                ).copy(entity = requireNotNull(entityContent).copy(variant = variant)),
        )

    fun withEntityOptions(options: CardOptions): DashboardItem =
        copy(
            content =
                requireNotNull(
                    content,
                ).copy(entity = requireNotNull(entityContent).copy(options = options)),
        )
}

@Serializable
enum class DashboardCardContentType {
    Entity,
    DeviceOverview,
    EntitiesList,
    GroupControl,
    Gauge,
}

/** Persisted card-family union. Add future family payloads here without changing block geometry. */
@Serializable
data class DashboardCardContentDefinition(
    val type: DashboardCardContentType,
    val entity: DashboardEntityCardDefinition? = null,
    val deviceOverview: DashboardDeviceOverviewDefinition? = null,
    val entitiesList: DashboardEntitiesListDefinition? = null,
    val groupControl: DashboardGroupControlDefinition? = null,
    val gauge: DashboardGaugeDefinition? = null,
) {
    companion object {
        fun entity(
            entityId: String,
            variant: CardVariant,
            options: CardOptions = CardOptions(),
        ) = DashboardCardContentDefinition(
            type = DashboardCardContentType.Entity,
            entity = DashboardEntityCardDefinition(entityId, variant, options),
        )
    }
}

@Serializable
data class DashboardEntityCardDefinition(
    val entityId: String,
    val variant: CardVariant,
    val options: CardOptions = CardOptions(),
)

@Serializable
data class CardOptions(
    val titleOverride: String? = null,
    val showName: Boolean = true,
    val showState: Boolean = true,
)

@Serializable
enum class CardVariant {
    Toggle,
    Status,
    Value,
    Brightness,
    Speed,
    Position,
    Thermostat,
    Security,
}

@Serializable
enum class ContainerLayoutPreset {
    AdaptiveGrid,
    ControlRow,
    HorizontalStrip,
    StatusList,
    FeaturePanel,
    AutoFit,
}

@Serializable
enum class DashboardFragmentType {
    QuickActions,
    AtAGlance,
    DeviceSpotlight,
    Metrics,
    Browse,
    ;

    companion object {
        fun forPreset(preset: ContainerLayoutPreset): DashboardFragmentType =
            when (preset) {
                ContainerLayoutPreset.ControlRow -> QuickActions
                ContainerLayoutPreset.AdaptiveGrid, ContainerLayoutPreset.AutoFit -> AtAGlance
                ContainerLayoutPreset.FeaturePanel -> DeviceSpotlight
                ContainerLayoutPreset.StatusList -> Metrics
                ContainerLayoutPreset.HorizontalStrip -> Browse
            }
    }
}

fun DashboardContainerDefinition.effectiveFragmentType(): DashboardFragmentType =
    fragmentType ?: DashboardFragmentType.forPreset(layoutPreset)

enum class DashboardWindowClass {
    Narrow,
    Regular,
    Wide,
}

fun dashboardWindowClassForWidth(availableWidth: Double): DashboardWindowClass =
    when {
        availableWidth < 600.0 -> DashboardWindowClass.Narrow
        availableWidth < 840.0 -> DashboardWindowClass.Regular
        else -> DashboardWindowClass.Wide
    }

val DashboardWindowClass.maxItemsAcross: Int
    get() =
        when (this) {
            DashboardWindowClass.Narrow -> 2
            DashboardWindowClass.Regular -> 4
            DashboardWindowClass.Wide -> 6
        }

fun DashboardContainerDefinition.effectiveResponsiveLayout(): DashboardResponsiveLayout =
    responsiveLayout ?: defaultResponsiveLayout()

/** Defaults also serve newly constructed blocks with no explicit responsive overrides. */
internal fun DashboardContainerDefinition.defaultResponsiveLayout(): DashboardResponsiveLayout =
    when (blockType) {
        DashboardBlockType.CardGrid -> {
            val phone = DashboardBreakpointLayout(DashboardLayoutFlow.Wrap, gridColumns.coerceIn(1, 2))
            val tablet = DashboardBreakpointLayout(DashboardLayoutFlow.Wrap, gridColumns.coerceIn(1, 4))
            DashboardResponsiveLayout(phone = phone, smallTablet = phone.overrideTo(tablet))
        }

        DashboardBlockType.CardCollection -> {
            val columns = if (collectionFlow == DashboardCollectionFlow.VerticalScroll) 1 else gridColumns
            val phone = DashboardBreakpointLayout(collectionFlow.dashboardLayoutFlow, columns.coerceIn(1, 2))
            val tablet = DashboardBreakpointLayout(collectionFlow.dashboardLayoutFlow, columns.coerceIn(1, 4))
            DashboardResponsiveLayout(phone = phone, smallTablet = phone.overrideTo(tablet))
        }

        DashboardBlockType.VerticalSection,
        DashboardBlockType.HorizontalSection,
        -> {
            val phone =
                if (sectionAxis == DashboardSectionAxis.Vertical ||
                    sectionNarrowLayout == DashboardSectionNarrowLayout.Stack
                ) {
                    DashboardBreakpointLayout(DashboardLayoutFlow.Stack)
                } else {
                    DashboardBreakpointLayout(
                        DashboardLayoutFlow.HorizontalScroll,
                        sectionFixedBlockCount.coerceIn(1, 2),
                    )
                }
            val tablet =
                if (sectionAxis == DashboardSectionAxis.Vertical) {
                    DashboardBreakpointLayout(DashboardLayoutFlow.Stack)
                } else {
                    DashboardBreakpointLayout(
                        flow =
                            if (sectionHorizontalMode == DashboardSectionHorizontalMode.Scroll) {
                                DashboardLayoutFlow.HorizontalScroll
                            } else {
                                DashboardLayoutFlow.Wrap
                            },
                        itemsAcross = sectionFixedBlockCount.coerceIn(1, 4),
                    )
                }
            DashboardResponsiveLayout(
                phone = phone,
                smallTablet = phone.overrideTo(tablet),
            )
        }

        DashboardBlockType.Heading,
        DashboardBlockType.FeatureCard,
        -> {
            DashboardResponsiveLayout(DashboardBreakpointLayout(DashboardLayoutFlow.Stack))
        }
    }

private val DashboardCollectionFlow.dashboardLayoutFlow: DashboardLayoutFlow
    get() =
        when (this) {
            DashboardCollectionFlow.Expand -> DashboardLayoutFlow.Wrap
            DashboardCollectionFlow.VerticalScroll -> DashboardLayoutFlow.VerticalScroll
            DashboardCollectionFlow.HorizontalScroll -> DashboardLayoutFlow.HorizontalScroll
        }

internal fun DashboardBreakpointLayout.overrideTo(target: DashboardBreakpointLayout): DashboardBreakpointOverride? =
    DashboardBreakpointOverride(
        flow = target.flow.takeIf { it != flow },
        itemsAcross = target.itemsAcross.takeIf { it != itemsAcross },
    ).takeUnless { it.flow == null && it.itemsAcross == null }

internal fun DashboardContainerDefinition.requireValidResponsiveLayout() {
    val layout = effectiveResponsiveLayout()
    DashboardWindowClass.entries.forEach { windowClass ->
        val resolved = layout.resolved(windowClass)
        require(resolved.itemsAcross in 1..windowClass.maxItemsAcross) {
            "${windowClass.name} supports 1 to ${windowClass.maxItemsAcross} items across"
        }
        require(
            blockType.supports(resolved.flow),
        ) { "${resolved.flow.name} is not supported by ${blockType.displayName()}" }
        if (resolved.flow == DashboardLayoutFlow.Stack || resolved.flow == DashboardLayoutFlow.VerticalScroll) {
            require(resolved.itemsAcross == 1) { "${resolved.flow.name} uses one item across" }
        }
    }
}

private fun DashboardBlockType.supports(flow: DashboardLayoutFlow): Boolean =
    when (this) {
        DashboardBlockType.CardGrid -> {
            flow == DashboardLayoutFlow.Wrap
        }

        DashboardBlockType.CardCollection -> {
            flow in
                setOf(
                    DashboardLayoutFlow.Wrap,
                    DashboardLayoutFlow.HorizontalScroll,
                    DashboardLayoutFlow.VerticalScroll,
                )
        }

        DashboardBlockType.VerticalSection,
        DashboardBlockType.HorizontalSection,
        -> {
            flow in setOf(DashboardLayoutFlow.Stack, DashboardLayoutFlow.Wrap, DashboardLayoutFlow.HorizontalScroll)
        }

        DashboardBlockType.Heading,
        DashboardBlockType.FeatureCard,
        -> {
            flow == DashboardLayoutFlow.Stack
        }
    }

enum class ContainerFlow {
    Wrap,
    Horizontal,
    Vertical,
    List,
    Feature,
}

enum class ContainerWidthPolicy {
    Adaptive,
    Fixed,
    Fill,
}

data class ContainerLayoutSpec(
    val columns: Int,
    val flow: ContainerFlow,
    val cardSize: DashboardCardSize,
    val widthPolicy: ContainerWidthPolicy,
    val rowSpan: Int = cardSize.rowSpan,
    val reservedRows: Int = 0,
)

data class ResponsiveContainerLayouts(
    val narrow: ContainerLayoutSpec,
    val regular: ContainerLayoutSpec,
    val wide: ContainerLayoutSpec,
) {
    fun forWindow(windowClass: DashboardWindowClass): ContainerLayoutSpec =
        when (windowClass) {
            DashboardWindowClass.Narrow -> narrow
            DashboardWindowClass.Regular -> regular
            DashboardWindowClass.Wide -> wide
        }
}

object DashboardResponsiveResolver {
    fun resolve(block: DashboardContainerDefinition): ResponsiveContainerLayouts =
        ResponsiveContainerLayouts(
            narrow = resolve(block, DashboardWindowClass.Narrow),
            regular = resolve(block, DashboardWindowClass.Regular),
            wide = resolve(block, DashboardWindowClass.Wide),
        )

    private fun resolve(
        block: DashboardContainerDefinition,
        windowClass: DashboardWindowClass,
    ): ContainerLayoutSpec {
        val profile = block.effectiveResponsiveLayout().resolved(windowClass)
        val columns = profile.itemsAcross.coerceIn(1, windowClass.maxItemsAcross)
        return when (block.blockType) {
            DashboardBlockType.CardGrid -> {
                ContainerLayoutSpec(
                    columns = columns,
                    flow = ContainerFlow.Wrap,
                    cardSize = DashboardCardSize.Small,
                    widthPolicy = ContainerWidthPolicy.Adaptive,
                    reservedRows = (block.cardCapacity().orEmptyCapacity() + columns - 1) / columns,
                )
            }

            DashboardBlockType.CardCollection -> {
                val flow =
                    when (profile.flow) {
                        DashboardLayoutFlow.HorizontalScroll -> ContainerFlow.Horizontal
                        DashboardLayoutFlow.VerticalScroll -> ContainerFlow.Vertical
                        DashboardLayoutFlow.Stack, DashboardLayoutFlow.Wrap -> ContainerFlow.Wrap
                    }
                ContainerLayoutSpec(
                    columns = if (flow == ContainerFlow.Vertical) 1 else columns,
                    flow = flow,
                    cardSize = block.cardSize,
                    widthPolicy =
                        if (flow ==
                            ContainerFlow.Horizontal
                        ) {
                            ContainerWidthPolicy.Fixed
                        } else {
                            ContainerWidthPolicy.Adaptive
                        },
                )
            }

            DashboardBlockType.FeatureCard -> {
                ContainerLayoutSpec(1, ContainerFlow.Feature, block.cardSize, ContainerWidthPolicy.Fill)
            }

            DashboardBlockType.VerticalSection,
            DashboardBlockType.HorizontalSection,
            -> {
                ContainerLayoutSpec(
                    columns = if (profile.flow == DashboardLayoutFlow.Stack) 1 else columns,
                    flow =
                        when (profile.flow) {
                            DashboardLayoutFlow.Wrap -> ContainerFlow.Wrap
                            DashboardLayoutFlow.HorizontalScroll -> ContainerFlow.Horizontal
                            DashboardLayoutFlow.Stack, DashboardLayoutFlow.VerticalScroll -> ContainerFlow.List
                        },
                    cardSize = DashboardCardSize.Medium,
                    widthPolicy =
                        if (profile.flow ==
                            DashboardLayoutFlow.HorizontalScroll
                        ) {
                            ContainerWidthPolicy.Fixed
                        } else {
                            ContainerWidthPolicy.Fill
                        },
                )
            }

            DashboardBlockType.Heading -> {
                ContainerLayoutSpec(1, ContainerFlow.List, DashboardCardSize.Medium, ContainerWidthPolicy.Fill)
            }
        }
    }

    private fun Int?.orEmptyCapacity(): Int = this?.coerceIn(1, 9) ?: 1

    fun resolve(fragment: DashboardFragmentType): ResponsiveContainerLayouts =
        resolve(
            when (fragment) {
                DashboardFragmentType.QuickActions -> ContainerLayoutPreset.ControlRow
                DashboardFragmentType.AtAGlance -> ContainerLayoutPreset.AdaptiveGrid
                DashboardFragmentType.DeviceSpotlight -> ContainerLayoutPreset.FeaturePanel
                DashboardFragmentType.Metrics -> ContainerLayoutPreset.StatusList
                DashboardFragmentType.Browse -> ContainerLayoutPreset.HorizontalStrip
            },
        )

    fun resolve(preset: ContainerLayoutPreset): ResponsiveContainerLayouts =
        when (preset) {
            ContainerLayoutPreset.AdaptiveGrid -> {
                layouts(grid(2), grid(3), grid(4))
            }

            ContainerLayoutPreset.ControlRow -> {
                layouts(
                    wrap(1, DashboardCardSize.Large),
                    wrap(2, DashboardCardSize.Large),
                    wrap(2, DashboardCardSize.Large),
                )
            }

            ContainerLayoutPreset.HorizontalStrip -> {
                layouts(horizontal(2), horizontal(3), horizontal(4))
            }

            ContainerLayoutPreset.StatusList -> {
                layouts(list(), list(), list())
            }

            ContainerLayoutPreset.FeaturePanel -> {
                layouts(feature(), feature(), feature())
            }

            ContainerLayoutPreset.AutoFit -> {
                layouts(
                    grid(2, DashboardCardSize.Small),
                    grid(3, DashboardCardSize.Medium),
                    grid(4, DashboardCardSize.Large),
                )
            }
        }

    private fun layouts(
        narrow: ContainerLayoutSpec,
        regular: ContainerLayoutSpec,
        wide: ContainerLayoutSpec,
    ) = ResponsiveContainerLayouts(narrow, regular, wide)

    private fun grid(
        columns: Int,
        cardSize: DashboardCardSize = DashboardCardSize.Medium,
    ) = ContainerLayoutSpec(columns, ContainerFlow.Wrap, cardSize, ContainerWidthPolicy.Adaptive)

    private fun wrap(
        columns: Int,
        cardSize: DashboardCardSize,
    ) = ContainerLayoutSpec(columns, ContainerFlow.Wrap, cardSize, ContainerWidthPolicy.Fill)

    private fun horizontal(columns: Int) =
        ContainerLayoutSpec(
            columns,
            ContainerFlow.Horizontal,
            DashboardCardSize.Small,
            ContainerWidthPolicy.Fixed,
        )

    private fun list() = ContainerLayoutSpec(1, ContainerFlow.List, DashboardCardSize.Small, ContainerWidthPolicy.Fill)

    private fun feature() =
        ContainerLayoutSpec(1, ContainerFlow.Feature, DashboardCardSize.Large, ContainerWidthPolicy.Fill)
}

object DashboardFragmentRules {
    fun supports(
        fragment: DashboardFragmentType,
        entityId: String,
    ): Boolean =
        when (fragment) {
            DashboardFragmentType.QuickActions -> {
                entityId.domain() in setOf("light", "switch", "input_boolean", "fan")
            }

            DashboardFragmentType.AtAGlance -> {
                entityId.domain() in setOf("binary_sensor", "lock", "cover", "climate")
            }

            DashboardFragmentType.DeviceSpotlight -> {
                entityId.domain() in setOf("climate", "cover", "lock")
            }

            DashboardFragmentType.Metrics -> {
                entityId.domain() == "sensor"
            }

            DashboardFragmentType.Browse -> {
                entityId.domain() in
                    setOf("light", "switch", "input_boolean", "fan", "cover", "climate", "lock")
            }
        }

    fun allowsMore(
        fragment: DashboardFragmentType,
        currentCount: Int,
    ): Boolean = fragment != DashboardFragmentType.DeviceSpotlight || currentCount == 0

    private fun String.domain(): String = substringBefore('.', missingDelimiterValue = "")
}

enum class DashboardCardKind {
    Light,
    Toggle,
    Fan,
    Cover,
    Climate,
    Lock,
    Sensor,
    BinarySensor,
    Unsupported,
    Unavailable,
}

enum class CardActionStatus {
    Idle,
    Pending,
    Failed,
}

enum class DashboardPrimaryActionPlacement {
    None,
    WholeCard,
    Inline,
}

enum class DashboardCardActionRole { Standard, Security }

data class DashboardCardActionDescriptor(
    val label: String,
    val role: DashboardCardActionRole = DashboardCardActionRole.Standard,
    val requiresConfirmation: Boolean = false,
)

data class DashboardCardPresentationSpec(
    val primaryActionPlacement: DashboardPrimaryActionPlacement,
    val showsVariantControl: Boolean,
    val showsSupportingControls: Boolean,
    val offersMoreControls: Boolean,
    val primaryAction: DashboardCardActionDescriptor? = null,
)

/** Routes universal card interaction policy to the selected card family. */
object DashboardCardPresentationPolicy {
    fun resolve(
        card: DashboardCard,
        size: DashboardCardSize,
    ): DashboardCardPresentationSpec =
        when (card.contentType) {
            DashboardCardContentType.Entity -> DashboardEntityCardPresentationPolicy.resolve(card, size)
            else -> DashboardCardPresentationSpec(DashboardPrimaryActionPlacement.None, false, false, true)
        }
}

private object DashboardEntityCardPresentationPolicy {
    fun resolve(
        card: DashboardCard,
        size: DashboardCardSize,
    ): DashboardCardPresentationSpec {
        requireNotNull(card.entityCard) { "Entity card content is missing" }
        val primaryAction = card.primaryActionDescriptor()
        val primaryPlacement =
            when {
                primaryAction == null -> DashboardPrimaryActionPlacement.None

                card.kind == DashboardCardKind.Cover &&
                    size != DashboardCardSize.Small -> DashboardPrimaryActionPlacement.None

                else -> DashboardPrimaryActionPlacement.Inline
            }
        val hasVariantControl =
            when (card.kind) {
                DashboardCardKind.Light -> {
                    card.variant == CardVariant.Brightness
                }

                DashboardCardKind.Fan -> {
                    card.variant == CardVariant.Speed
                }

                DashboardCardKind.Cover -> {
                    true
                }

                DashboardCardKind.Climate -> {
                    card.variant == CardVariant.Thermostat ||
                        (card.variant == CardVariant.Status && card.modes.isNotEmpty())
                }

                else -> {
                    false
                }
            }
        val hasSupportingControls =
            (card.kind == DashboardCardKind.Cover && card.variant == CardVariant.Position) ||
                (
                    card.kind == DashboardCardKind.Climate && card.variant == CardVariant.Thermostat &&
                        card.modes.isNotEmpty()
                )
        val showsVariantControl = size != DashboardCardSize.Small && hasVariantControl
        val showsSupportingControls = size == DashboardCardSize.Large && hasSupportingControls
        return DashboardCardPresentationSpec(
            primaryActionPlacement = primaryPlacement,
            showsVariantControl = showsVariantControl,
            showsSupportingControls = showsSupportingControls,
            offersMoreControls =
                (hasVariantControl && !showsVariantControl) ||
                    (hasSupportingControls && !showsSupportingControls),
            primaryAction = primaryAction,
        )
    }

    private fun DashboardCard.primaryActionDescriptor(): DashboardCardActionDescriptor? =
        when (kind) {
            DashboardCardKind.Light, DashboardCardKind.Toggle, DashboardCardKind.Fan -> {
                isOn?.let { DashboardCardActionDescriptor(if (it) "Turn off" else "Turn on") }
            }

            DashboardCardKind.Cover -> {
                when (entityCard?.reportedState) {
                    "open", "opening" -> DashboardCardActionDescriptor("Close").takeIf { entityCard.canClose }
                    "closed", "closing" -> DashboardCardActionDescriptor("Open").takeIf { entityCard.canOpen }
                    else -> null
                }
            }

            DashboardCardKind.Lock -> {
                when (entityCard?.reportedState) {
                    "locked" -> DashboardCardActionDescriptor("Unlock", DashboardCardActionRole.Security, true)
                    "unlocked" -> DashboardCardActionDescriptor("Lock", DashboardCardActionRole.Security)
                    else -> null
                }
            }

            else -> {
                null
            }
        }
}

/**
 * Generic runtime card envelope consumed by block layouts and native card frames.
 * Family-specific state belongs in a typed payload such as [entityCard]; card height never does.
 */
data class DashboardCard(
    val itemId: String,
    val contentType: DashboardCardContentType,
    val title: String,
    val subtitle: String? = null,
    val displayState: String,
    val entityCard: DashboardEntityCardUiState? = null,
    val composite: DashboardCompositeCardUiState? = null,
    val gaugeState: DashboardGaugeUiState? = null,
    val isActive: Boolean = false,
    val actionStatus: CardActionStatus = CardActionStatus.Idle,
    val actionError: String? = null,
    val semanticTitle: String = title,
    val semanticState: String = displayState,
) {
    constructor(
        itemId: String,
        entityId: String,
        kind: DashboardCardKind,
        title: String,
        subtitle: String? = null,
        displayState: String,
        variant: CardVariant,
        isOn: Boolean? = null,
        value: Double? = null,
        unit: String? = null,
        percentage: Int? = null,
        modes: List<String> = emptyList(),
        selectedMode: String? = null,
        actionStatus: CardActionStatus = CardActionStatus.Idle,
        actionError: String? = null,
        semanticTitle: String = title,
        semanticState: String = displayState,
    ) : this(
        itemId = itemId,
        contentType = DashboardCardContentType.Entity,
        title = title,
        subtitle = subtitle,
        displayState = displayState,
        entityCard =
            DashboardEntityCardUiState(
                entityId = entityId,
                kind = kind,
                variant = variant,
                isOn = isOn,
                value = value,
                unit = unit,
                percentage = percentage,
                modes = modes,
                selectedMode = selectedMode,
                reportedState = displayState,
            ),
        isActive = isOn == true,
        actionStatus = actionStatus,
        actionError = actionError,
        semanticTitle = semanticTitle,
        semanticState = semanticState,
    )

    val entityId: String
        get() = entityCard?.entityId.orEmpty()

    val kind: DashboardCardKind
        get() = entityCard?.kind ?: DashboardCardKind.Unsupported

    val variant: CardVariant
        get() = entityCard?.variant ?: CardVariant.Status

    val isOn: Boolean?
        get() = entityCard?.isOn

    val value: Double?
        get() = entityCard?.value

    val unit: String?
        get() = entityCard?.unit

    val percentage: Int?
        get() = entityCard?.percentage

    val modes: List<String>
        get() = entityCard?.modes.orEmpty()

    val selectedMode: String?
        get() = entityCard?.selectedMode
}

data class DashboardEntityCardUiState(
    val entityId: String,
    val kind: DashboardCardKind,
    val variant: CardVariant,
    val isOn: Boolean? = null,
    val value: Double? = null,
    val unit: String? = null,
    val percentage: Int? = null,
    val modes: List<String> = emptyList(),
    val selectedMode: String? = null,
    val canOpen: Boolean = true,
    val canClose: Boolean = true,
    val canStop: Boolean = true,
    val light: DashboardLightState? = null,
    val climate: DashboardClimateState? = null,
    val speedStep: Double = 1.0,
    val deviceClass: String? = null,
    val reportedState: String = "",
    val commandPhase: DashboardCommandPhase = DashboardCommandPhase.Idle,
    val canRetry: Boolean = false,
)

data class DashboardContainerUiState(
    val id: String,
    val title: String?,
    val rank: Long,
    val layoutPreset: ContainerLayoutPreset,
    val fragmentType: DashboardFragmentType,
    val responsiveLayouts: ResponsiveContainerLayouts,
    val responsiveLayout: DashboardResponsiveLayout =
        DashboardResponsiveLayout(DashboardBreakpointLayout(DashboardLayoutFlow.Stack)),
    val cards: List<DashboardCard>,
    val blockType: DashboardBlockType = DashboardBlockType.CardCollection,
    val subtitle: String? = null,
    val headingSize: DashboardHeadingSize = DashboardHeadingSize.Medium,
    val gridRows: Int = 1,
    val gridColumns: Int = 2,
    val gridCapacity: Int = 2,
    val collectionFlow: DashboardCollectionFlow = DashboardCollectionFlow.Expand,
    val cardSize: DashboardCardSize = DashboardCardSize.Small,
    val visibleRows: Int = 2,
    val sectionAxis: DashboardSectionAxis = DashboardSectionAxis.Vertical,
    val sectionHorizontalMode: DashboardSectionHorizontalMode = DashboardSectionHorizontalMode.Scroll,
    val sectionFixedBlockCount: Int = 2,
    val sectionNarrowLayout: DashboardSectionNarrowLayout = DashboardSectionNarrowLayout.Stack,
    val isCollapsible: Boolean = false,
    val headerIcon: String? = null,
    val headerItems: List<DashboardHeaderItemUiState> = emptyList(),
    val children: List<DashboardContainerUiState> = emptyList(),
    val cardCapacity: Int? = null,
    val isCardCapacityReached: Boolean = false,
    val sectionChildCapacity: Int? = null,
    val isSectionChildCapacityReached: Boolean = false,
    val hasBlockingWarning: Boolean = false,
    val dynamicBlock: DashboardDynamicBlockUiState? = null,
    val overviewKind: DashboardOverviewKind? = null,
    val overview: DashboardOverviewProjection? = null,
    val overviewFavourites: List<DashboardOverviewFavourite> = emptyList(),
    val roomAreaId: String? = null,
    val dynamicOwnerBlockId: String? = null,
    val roomDesign: DashboardRoomDesign? = null,
)

enum class DashboardBlockKind {
    Container,
}

data class DashboardBlockUiState(
    val id: String,
    val rank: Long,
    val kind: DashboardBlockKind,
    val typeLabel: String,
    val container: DashboardContainerUiState? = null,
    val blockType: DashboardBlockType = DashboardBlockType.CardCollection,
)

data class DashboardSummary(
    val id: String,
    val name: String,
    val rank: Long,
    val itemCount: Int,
)

data class DashboardEntityCandidate(
    val entityId: String,
    val title: String,
    val domain: String,
    val areaId: String?,
    val areaName: String?,
    val deviceId: String? = null,
    val deviceName: String? = null,
    val deviceType: String = "Sensors",
    val isAdvanced: Boolean = false,
    val isGroup: Boolean = false,
    val unit: String? = null,
    val numeric: Boolean = false,
    val canToggle: Boolean = false,
    val deviceClass: String? = null,
    val isAvailable: Boolean = true,
    /** Runtime capabilities used by discovery and recommendation UI; never persisted in dashboard documents. */
    val presentationVariants: List<CardVariant> = emptyList(),
    val identity: String = "",
)

data class DashboardUiState(
    val dashboards: List<DashboardSummary> = emptyList(),
    val activeDashboardId: String? = null,
    val activeDashboardName: String = "Home",
    val rootContainers: List<DashboardContainerUiState> = emptyList(),
    val allContainers: List<DashboardContainerUiState> = emptyList(),
    val blocks: List<DashboardBlockUiState> = emptyList(),
    val cards: List<DashboardCard> = emptyList(),
    val isLoading: Boolean = true,
    val isEditing: Boolean = false,
    val hasDraftChanges: Boolean = false,
    val canUndo: Boolean = false,
    val isSaving: Boolean = false,
    val isConnected: Boolean = false,
    val globalError: String? = null,
    val instanceId: String? = null,
    val connectionId: String? = null,
    val canSelectDynamicEntities: Boolean = false,
    val discoveryNotice: String? = null,
    val previewRevision: Long = 0,
    val canRetryInitialization: Boolean = false,
    val overviewPreferences: DashboardOverviewPreferences = DashboardOverviewPreferences(),
)

data class DashboardEditorState(
    val candidates: List<DashboardEntityCandidate> = emptyList(),
    val catalogCandidates: List<DashboardEntityCandidate> = emptyList(),
    val registryLoading: Boolean = false,
    val registryError: String? = null,
    val devices: List<DashboardDeviceCandidate> = emptyList(),
    val areas: List<DashboardAreaOption> = emptyList(),
    val domains: List<String> = emptyList(),
    val usedEntityIds: List<String> = emptyList(),
    val scopeMismatchItemIds: List<String> = emptyList(),
    val layoutPresets: List<ContainerLayoutPreset> = ContainerLayoutPreset.entries,
    val error: String? = null,
    val saveError: String? = null,
    val sessionNotice: String? = null,
)

/** Swift-friendly result for dashboard-list mutations whose errors must remain attached to their UI action. */
data class DashboardMutationResult(
    val succeeded: Boolean,
    val createdId: String? = null,
    val errorMessage: String? = null,
)

data class DashboardAreaOption(
    val id: String,
    val name: String,
)

internal data class CardActionState(
    val status: CardActionStatus = CardActionStatus.Idle,
    val message: String? = null,
    val results: List<DashboardCommandResult> = emptyList(),
    val phase: DashboardCommandPhase = DashboardCommandPhase.Idle,
    val canRetry: Boolean = false,
    val members: Map<String, CardActionState> = emptyMap(),
)

object DashboardStoreDocumentSerializer : KSerializer<DashboardStoreDocument> {
    override val descriptor: SerialDescriptor = DashboardStoreDocumentV20.serializer().descriptor

    override fun serialize(
        encoder: Encoder,
        value: DashboardStoreDocument,
    ) {
        val jsonEncoder = encoder as? JsonEncoder ?: throw SerializationException("Dashboard storage requires JSON")
        if (value.schemaVersion != DASHBOARD_SCHEMA_VERSION) {
            throw SerializationException("Cannot encode an unsupported dashboard schema")
        }
        jsonEncoder.encodeSerializableValue(
            DashboardStoreDocumentV20.serializer(),
            DashboardStoreDocumentV20(
                connections = value.connections.canonicalizeDynamicBlocks(),
            ),
        )
    }

    override fun deserialize(decoder: Decoder): DashboardStoreDocument {
        val jsonDecoder = decoder as? JsonDecoder ?: throw SerializationException("Dashboard storage requires JSON")
        val element = jsonDecoder.decodeJsonElement()
        val version = element.jsonObject["schemaVersion"]?.jsonPrimitive
        if (version == null || version.isString || version.intOrNull != DASHBOARD_SCHEMA_VERSION) {
            throw SerializationException(
                "Unsupported dashboard format; explicitly reset development dashboard data to continue",
            )
        }
        // KStore's decoder may ignore unknown fields. Persisted dashboards must not:
        // old fields and unknown block identities are rejected instead of silently lost.
        val strictJson = kotlinx.serialization.json.Json(jsonDecoder.json) { ignoreUnknownKeys = false }
        val document = strictJson.decodeFromJsonElement<DashboardStoreDocumentV20>(element)
        val connections = document.connections.canonicalizeDynamicBlocks()
        connections.values.forEach { instance ->
            instance.dashboards.forEach { dashboard ->
                dashboard.allItems().forEach { item ->
                    requireNotNull(item.content) { "Card content is missing" }.requireValidContent()
                }
            }
        }
        return DashboardStoreDocument(connections = connections)
    }
}

@Serializable
private data class DashboardStoreDocumentV20(
    @EncodeDefault(EncodeDefault.Mode.ALWAYS)
    val schemaVersion: Int = DASHBOARD_SCHEMA_VERSION,
    val connections: Map<String, InstanceDashboards> = emptyMap(),
)

@OptIn(ExperimentalUuidApi::class)
internal fun newDashboardId(): String = Uuid.random().toString()

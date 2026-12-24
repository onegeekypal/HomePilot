package pl.onegeekypal.homepurser.dashboard

import kotlinx.serialization.Serializable
import kotlin.math.floor

/**
 * Widget footprint on the dashboard grid, in grid units (columns × rows).
 * Shapes are fixed so every page reads as one tidy grid, like home-screen widgets.
 */
@Serializable
enum class WidgetSize(
    val columns: Int,
    val rows: Int,
) {
    /** Icon and value. Scenes, readings, simple toggles. */
    Mini(1, 1),

    /** Icon, name and state. The standard tile. */
    Small(2, 1),

    /** Identity plus one inline control. */
    Wide(4, 1),

    /** One hero control: thermostat, big brightness bar, lock. */
    Large(2, 2),

    /** Large content with room to breathe: groups, rooms, media. */
    Hero(4, 2),
}

/** Where one widget sits, in grid units. [index] refers to the input order. */
data class WidgetPlacement(
    val index: Int,
    val column: Int,
    val row: Int,
    val columns: Int,
    val rows: Int,
)

/** A packed grid for one available width. Point values let platforms place views directly. */
data class WidgetGridLayout(
    val columns: Int,
    val rowCount: Int,
    val unit: Double,
    val gap: Double,
    val placements: List<WidgetPlacement>,
) {
    val totalHeight: Double
        get() = if (rowCount == 0) 0.0 else rowCount * unit + (rowCount - 1) * gap

    fun xOf(placement: WidgetPlacement): Double = placement.column * (unit + gap)

    fun yOf(placement: WidgetPlacement): Double = placement.row * (unit + gap)

    fun widthOf(placement: WidgetPlacement): Double = placement.columns * unit + (placement.columns - 1) * gap

    fun heightOf(placement: WidgetPlacement): Double = placement.rows * unit + (placement.rows - 1) * gap
}

/**
 * The one grid every dashboard page uses, on both platforms.
 *
 * Units are square and about [TARGET_UNIT] points; phones get 4 columns, tablets more.
 * Packing is deterministic first-fit in reading order: each widget takes the first free spot
 * that fits it, so small widgets fill holes left by large ones and the grid stays dense.
 */
object DashboardGridEngine {
    const val TARGET_UNIT: Double = 84.0
    const val GAP: Double = 10.0
    const val MIN_COLUMNS: Int = 4
    const val MAX_COLUMNS: Int = 12

    /** Columns for an available width: never fewer than 4, always even so 2-wide widgets pair up. */
    fun columns(availableWidth: Double): Int {
        val fitting = floor((availableWidth + GAP) / (TARGET_UNIT + GAP)).toInt()
        val even = fitting - fitting % 2
        return even.coerceIn(MIN_COLUMNS, MAX_COLUMNS)
    }

    fun unit(
        availableWidth: Double,
        columns: Int,
    ): Double = ((availableWidth - GAP * (columns - 1)) / columns).coerceAtLeast(0.0)

    fun layout(
        sizes: List<WidgetSize>,
        availableWidth: Double,
    ): WidgetGridLayout {
        val columns = columns(availableWidth)
        val placements = pack(sizes, columns)
        val rows = placements.maxOfOrNull { it.row + it.rows } ?: 0
        return WidgetGridLayout(columns, rows, unit(availableWidth, columns), GAP, placements)
    }

    fun pack(
        sizes: List<WidgetSize>,
        columns: Int,
    ): List<WidgetPlacement> {
        val width = maxOf(1, columns)
        val occupied = mutableListOf<BooleanArray>()

        fun free(
            row: Int,
            column: Int,
            spanColumns: Int,
            spanRows: Int,
        ): Boolean {
            if (column + spanColumns > width) return false
            for (r in row until row + spanRows) {
                val line = occupied.getOrNull(r) ?: continue
                for (c in column until column + spanColumns) if (line[c]) return false
            }
            return true
        }

        return sizes.mapIndexed { index, size ->
            val spanColumns = minOf(size.columns, width)
            val spanRows = size.rows
            var row = 0
            var column = 0
            search@ while (true) {
                for (c in 0..width - spanColumns) {
                    if (free(row, c, spanColumns, spanRows)) {
                        column = c
                        break@search
                    }
                }
                row++
            }
            while (occupied.size < row + spanRows) occupied += BooleanArray(width)
            for (r in row until row + spanRows) for (c in column until column + spanColumns) occupied[r][c] = true
            WidgetPlacement(index, column, row, spanColumns, spanRows)
        }
    }

    /** Order after dragging the widget at [from] onto position [to]; used for live reflow. */
    fun <T> moved(
        items: List<T>,
        from: Int,
        to: Int,
    ): List<T> {
        if (from !in items.indices) return items
        val result = items.toMutableList()
        val item = result.removeAt(from)
        result.add(to.coerceIn(0, result.size), item)
        return result
    }
}

/** What a widget offers at each size. Platforms render; this decides. */
data class WidgetSpec(
    val supportedSizes: List<WidgetSize>,
    val defaultSize: WidgetSize,
    /** The icon's one-tap action, or null when the icon only opens details. */
    val quickAction: DashboardCardActionDescriptor?,
    /** The single adjustment Wide and Large widgets show inline. */
    val inlineControl: WidgetInlineControl,
)

enum class WidgetInlineControl { IdentityOnly, Brightness, Speed, Position, Temperature, CoverButtons, Lock, Value }

/**
 * What a widget shows at one size. Every size has fixed slots, so nothing stacks or clips:
 * Mini is icon and value, Small is icon and two lines, Wide adds a control or graph on the right,
 * Large is a header over one hero visual, Hero adds a graph or secondary controls.
 */
enum class WidgetContent {
    /** Mini: icon and one short value. */
    Badge,

    /** Small: icon, name and one state line. */
    Label,

    /** Small: the reading large, then the name. Sensors and thermostats. */
    Reading,

    /** Wide: identity and a horizontal level bar (brightness, speed, position). */
    LevelBar,

    /** Wide: identity, position bar when known, and open, stop and close buttons. */
    CoverBar,

    /** Wide: identity, how long it has been in this state, and a switch. */
    Switch,

    /** Wide: current reading and a target stepper. */
    Stepper,

    /** Wide: lock state and a Lock or Unlock button. */
    LockButton,

    /** Large: a big round lock that shows the state and locks or unlocks. */
    LockPad,

    /** Wide: the reading and its last 24 hours as a line. */
    Sparkline,

    /** Wide: state, how long, and the last 24 hours as an on/off strip. */
    Timeline,

    /** Large: identity beside a tall vertical level (brightness, speed). */
    Slab,

    /** Large: a blind whose slats show the position, with open, stop and close buttons. */
    BlindVisual,

    /** Large: a dial with current and target temperature, and − / + buttons. */
    Dial,

    /** Large: the reading large, its 24-hour line, and the 24-hour low and high. */
    ValueGraph,

    /** Hero: dial beside the 24-hour temperature line, with mode buttons. */
    DialGraph,

    /** Hero: a full-width 24-hour chart with axis labels. */
    Chart,
    ;

    /** Content that draws the last 24 hours and needs history from Home Assistant. */
    val needsHistory: Boolean
        get() = this == Sparkline || this == Timeline || this == ValueGraph || this == DialGraph || this == Chart
}

object WidgetSpecs {
    private val compact = listOf(WidgetSize.Mini, WidgetSize.Small)

    fun spec(card: DashboardCard): WidgetSpec {
        val quick = card.quickAction()
        val entity = card.entityCard
        return when (card.kind) {
            DashboardCardKind.Light -> {
                val dimmable = card.isDimmable
                WidgetSpec(
                    if (dimmable) {
                        listOf(WidgetSize.Mini, WidgetSize.Small, WidgetSize.Wide, WidgetSize.Large)
                    } else {
                        listOf(WidgetSize.Mini, WidgetSize.Small, WidgetSize.Wide)
                    },
                    WidgetSize.Small,
                    quick,
                    if (dimmable) WidgetInlineControl.Brightness else WidgetInlineControl.IdentityOnly,
                )
            }

            DashboardCardKind.Fan -> {
                WidgetSpec(
                    listOf(WidgetSize.Mini, WidgetSize.Small, WidgetSize.Wide, WidgetSize.Large),
                    WidgetSize.Small,
                    quick,
                    WidgetInlineControl.Speed,
                )
            }

            DashboardCardKind.Cover -> {
                WidgetSpec(
                    listOf(WidgetSize.Small, WidgetSize.Wide, WidgetSize.Large),
                    WidgetSize.Small,
                    quick,
                    if (card.percentage != null) WidgetInlineControl.Position else WidgetInlineControl.CoverButtons,
                )
            }

            DashboardCardKind.Climate -> {
                WidgetSpec(
                    listOf(WidgetSize.Small, WidgetSize.Wide, WidgetSize.Large, WidgetSize.Hero),
                    WidgetSize.Large,
                    null,
                    if (entity?.climate?.supportsTarget == false) {
                        WidgetInlineControl.Value
                    } else {
                        WidgetInlineControl.Temperature
                    },
                )
            }

            DashboardCardKind.Lock -> {
                WidgetSpec(
                    listOf(WidgetSize.Mini, WidgetSize.Small, WidgetSize.Wide, WidgetSize.Large),
                    WidgetSize.Small,
                    quick,
                    WidgetInlineControl.Lock,
                )
            }

            DashboardCardKind.Toggle -> {
                WidgetSpec(
                    listOf(WidgetSize.Mini, WidgetSize.Small, WidgetSize.Wide),
                    WidgetSize.Small,
                    quick,
                    WidgetInlineControl.IdentityOnly,
                )
            }

            DashboardCardKind.Sensor -> {
                WidgetSpec(
                    if (card.value != null) WidgetSize.entries.toList() else compact,
                    // Small by default: a reading needs its name next to it to mean anything.
                    WidgetSize.Small,
                    null,
                    WidgetInlineControl.Value,
                )
            }

            DashboardCardKind.BinarySensor -> {
                WidgetSpec(
                    listOf(WidgetSize.Mini, WidgetSize.Small, WidgetSize.Wide),
                    WidgetSize.Small,
                    null,
                    WidgetInlineControl.IdentityOnly,
                )
            }

            DashboardCardKind.Unsupported, DashboardCardKind.Unavailable -> {
                WidgetSpec(compact, WidgetSize.Small, null, WidgetInlineControl.IdentityOnly)
            }
        }
    }

    /**
     * Generated Room and Category pages show numeric readings Wide, so their 24-hour line is
     * visible without setup. Home and custom dashboards keep the compact default.
     */
    fun generatedPageDefault(card: DashboardCard): WidgetSize =
        if (card.kind == DashboardCardKind.Sensor && card.value != null) WidgetSize.Wide else spec(card).defaultSize

    /**
     * What [card] shows at [size]. Sizes a kind does not offer can still appear (larger text grows
     * a widget one size), so every combination maps to sensible content.
     */
    fun content(
        card: DashboardCard,
        size: WidgetSize,
    ): WidgetContent {
        val kind = card.kind
        val numeric = kind == DashboardCardKind.Sensor && card.value != null
        return when (size) {
            WidgetSize.Mini -> {
                WidgetContent.Badge
            }

            WidgetSize.Small -> {
                if (kind == DashboardCardKind.Climate || numeric) WidgetContent.Reading else WidgetContent.Label
            }

            WidgetSize.Wide -> {
                when (kind) {
                    DashboardCardKind.Light -> {
                        if (card.isDimmable) WidgetContent.LevelBar else WidgetContent.Switch
                    }

                    DashboardCardKind.Fan -> {
                        WidgetContent.LevelBar
                    }

                    DashboardCardKind.Toggle -> {
                        WidgetContent.Switch
                    }

                    DashboardCardKind.Cover -> {
                        WidgetContent.CoverBar
                    }

                    DashboardCardKind.Climate -> {
                        if (card.supportsTarget) WidgetContent.Stepper else WidgetContent.Sparkline
                    }

                    DashboardCardKind.Lock -> {
                        WidgetContent.LockButton
                    }

                    DashboardCardKind.Sensor -> {
                        if (numeric) WidgetContent.Sparkline else WidgetContent.Label
                    }

                    DashboardCardKind.BinarySensor -> {
                        WidgetContent.Timeline
                    }

                    else -> {
                        WidgetContent.Label
                    }
                }
            }

            WidgetSize.Large, WidgetSize.Hero -> {
                val hero = size == WidgetSize.Hero
                when (kind) {
                    DashboardCardKind.Light -> {
                        if (card.isDimmable) WidgetContent.Slab else WidgetContent.Switch
                    }

                    DashboardCardKind.Fan -> {
                        WidgetContent.Slab
                    }

                    DashboardCardKind.Toggle -> {
                        WidgetContent.Switch
                    }

                    DashboardCardKind.Cover -> {
                        WidgetContent.BlindVisual
                    }

                    DashboardCardKind.Climate -> {
                        if (hero) WidgetContent.DialGraph else WidgetContent.Dial
                    }

                    DashboardCardKind.Lock -> {
                        WidgetContent.LockPad
                    }

                    DashboardCardKind.Sensor -> {
                        when {
                            !numeric -> WidgetContent.Label
                            hero -> WidgetContent.Chart
                            else -> WidgetContent.ValueGraph
                        }
                    }

                    DashboardCardKind.BinarySensor -> {
                        WidgetContent.Timeline
                    }

                    else -> {
                        WidgetContent.Label
                    }
                }
            }
        }
    }

    /** The requested size when supported, otherwise the supported size closest in area. */
    fun fit(
        card: DashboardCard,
        requested: WidgetSize?,
    ): WidgetSize {
        val spec = spec(card)
        val wanted = requested ?: return spec.defaultSize
        if (wanted in spec.supportedSizes) return wanted
        val area = wanted.columns * wanted.rows
        return spec.supportedSizes.minBy { kotlin.math.abs(it.columns * it.rows - area) * 10 + it.ordinal }
    }

    /**
     * At accessibility text sizes a widget takes the next larger shape instead of clipping.
     * Mini → Small, Small → Wide, Large → Hero; Wide and Hero already span the phone width.
     */
    fun accessible(size: WidgetSize): WidgetSize =
        when (size) {
            WidgetSize.Mini -> WidgetSize.Small
            WidgetSize.Small -> WidgetSize.Wide
            WidgetSize.Large -> WidgetSize.Hero
            WidgetSize.Wide, WidgetSize.Hero -> size
        }
}

private val DashboardCard.isDimmable: Boolean
    get() = entityCard?.light?.supportsBrightness == true || variant == CardVariant.Brightness

private val DashboardCard.supportsTarget: Boolean
    get() = entityCard?.climate?.supportsTarget != false

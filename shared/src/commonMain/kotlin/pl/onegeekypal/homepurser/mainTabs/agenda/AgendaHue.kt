package pl.onegeekypal.homepurser.mainTabs.agenda

import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * A calendar colour composed for one appearance, as opaque ARGB colours (0xAARRGGBB)
 * rather than an alpha wash, so contrast doesn't depend on what is underneath.
 *
 * Dark: a deep fill of the hue with a light tint of the same hue for text.
 * Light: a pale fill with a dark shade of the hue for text.
 * Every text colour is guaranteed at least 4.5:1 on its fill for any source colour and any
 * surface: when the tinted ink falls short it is pushed toward black or white until it reads
 * (DESIGN.md, Agenda). Common calendar hues keep their tinted ink untouched.
 */
data class AgendaHueColors(
    /** The calendar colour itself, for dots and legend swatches. */
    val swatch: Long,
    val fill: Long,
    val pastFill: Long,
    val text: Long,
    val pastText: Long,
    /** Times and notes: the text colour nudged toward the fill, never a generic gray. */
    val secondaryText: Long,
    val pastSecondaryText: Long,
    /** Event edge: a touch lighter than the fill in dark mode, a touch deeper in light. */
    val rim: Long,
    /** Text drawn on the bare card (outlined to-dos): the tinted ink, readable on the surface. */
    val surfaceText: Long,
)

object AgendaHuePalette {
    /** The default calendar blue, used when a colour can't be read. */
    const val DEFAULT_HEX = "#4A90D9"

    private const val MIN_TEXT_CONTRAST = 4.5

    /** [surfaceArgb] is the card colour the events sit on in that appearance. */
    fun colors(
        baseHex: String,
        surfaceArgb: Long,
        dark: Boolean,
    ): AgendaHueColors {
        val base = Rgb.fromHex(baseHex)
        val surface = Rgb.fromArgb(surfaceArgb)
        val fill = surface.mix(base, if (dark) 0.38 else 0.20)
        val pastFill = surface.mix(base, if (dark) 0.22 else 0.10)
        val ink = (if (dark) base.mix(Rgb.WHITE, 0.74) else base.mix(Rgb.BLACK, 0.62)).readableOn(fill)
        val pastInk = ink.readableOn(pastFill).readableMix(pastFill, 0.08)
        val rim = if (dark) fill.mix(Rgb.WHITE, 0.16) else fill.mix(base, 0.35)
        return AgendaHueColors(
            swatch = base.argb,
            fill = fill.argb,
            pastFill = pastFill.argb,
            text = ink.argb,
            pastText = pastInk.argb,
            secondaryText = ink.readableMix(fill, 0.12).argb,
            pastSecondaryText = pastInk.readableMix(pastFill, 0.12).argb,
            rim = rim.argb,
            surfaceText = ink.readableOn(surface).argb,
        )
    }

    /** WCAG 2 contrast ratio between two opaque ARGB colours (1–21). */
    fun contrast(
        argbA: Long,
        argbB: Long,
    ): Double {
        val a = Rgb.fromArgb(argbA).luminance()
        val b = Rgb.fromArgb(argbB).luminance()
        return (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
    }

    /** sRGB components in 0–1. */
    private data class Rgb(
        val r: Double,
        val g: Double,
        val b: Double,
    ) {
        /** Linear mix in sRGB: [amount] 0 keeps this, 1 gives [other]. */
        fun mix(
            other: Rgb,
            amount: Double,
        ): Rgb {
            val t = amount.coerceIn(0.0, 1.0)
            return Rgb(r + (other.r - r) * t, g + (other.g - g) * t, b + (other.b - b) * t)
        }

        /**
         * This colour, or the least mix toward black or white (whichever contrasts more with
         * [fill]) that reaches 4.5:1 on it. One of the two always reaches at least 4.58:1.
         */
        fun readableOn(fill: Rgb): Rgb {
            if (contrast(argb, fill.argb) >= MIN_TEXT_CONTRAST) return this
            val extreme = if (contrast(WHITE.argb, fill.argb) >= contrast(BLACK.argb, fill.argb)) WHITE else BLACK
            var t = 0.0
            while (t < 1.0 && contrast(mix(extreme, t).argb, fill.argb) < MIN_TEXT_CONTRAST) t += 0.02
            return mix(extreme, t)
        }

        /** [mix] toward [fill], backing off until text of the result still reaches 4.5:1 on it. */
        fun readableMix(
            fill: Rgb,
            amount: Double,
        ): Rgb {
            var t = amount
            while (t > 0 && contrast(mix(fill, t).argb, fill.argb) < MIN_TEXT_CONTRAST) t -= 0.01
            return mix(fill, t.coerceAtLeast(0.0))
        }

        val argb: Long
            get() =
                0xFF000000L or
                    (channel(r).toLong() shl 16) or
                    (channel(g).toLong() shl 8) or
                    channel(b).toLong()

        fun luminance(): Double = 0.2126 * linear(r) + 0.7152 * linear(g) + 0.0722 * linear(b)

        companion object {
            val WHITE = Rgb(1.0, 1.0, 1.0)
            val BLACK = Rgb(0.0, 0.0, 0.0)

            /** "#4A90D9" or "4A90D9"; anything unreadable becomes [DEFAULT_HEX]. */
            fun fromHex(hex: String): Rgb {
                val value = hex.removePrefix("#").takeIf { it.length == 6 }?.toLongOrNull(16) ?: 0x4A90D9L
                return fromArgb(value)
            }

            fun fromArgb(argb: Long) =
                Rgb(
                    ((argb shr 16) and 0xFF) / 255.0,
                    ((argb shr 8) and 0xFF) / 255.0,
                    (argb and 0xFF) / 255.0,
                )

            private fun channel(value: Double) = (value.coerceIn(0.0, 1.0) * 255).roundToInt()

            private fun linear(c: Double) = if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
    }
}

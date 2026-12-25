package pl.onegeekypal.homepurser.background

import kotlin.math.PI
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToLong
import kotlin.math.sin

/** Top colour of the sky wash (ARGB) for each appearance. Platforms pick one by environment. */
data class BackgroundColor(
    val light: Long,
    val dark: Long,
    val lightIncreasedContrast: Long,
    val darkIncreasedContrast: Long,
)

/**
 * The Sky light palette from DESIGN.md, Backgrounds. Colours are defined in OKLCH and
 * converted to sRGB here so both platforms draw identical values.
 */
object SkyPalette {
    /** Where the wash is solid and where it has faded into the canvas, as fractions of the height. */
    const val SOLID_UNTIL = 0.08
    const val FADED_BY = 0.42

    /** Canvas tokens the wash fades into (DESIGN.md, Surface). */
    const val CANVAS_LIGHT = 0xFFF2F4F7L
    const val CANVAS_DARK = 0xFF0F1115L

    private const val LIGHT_MIN_LIGHTNESS = 0.925
    private const val INCREASED_CONTRAST_KEEP = 0.6
    private const val DARK_WEATHER_DIMMING = 1.4

    private data class Stop(
        val lightness: Double,
        val chroma: Double,
    )

    private data class Phase(
        val hue: Double,
        val light: Stop,
        val dark: Stop,
    )

    private val phases =
        mapOf(
            SkyPhase.Dawn to Phase(12.0, Stop(0.935, 0.040), Stop(0.310, 0.055)),
            SkyPhase.Day to Phase(238.0, Stop(0.935, 0.042), Stop(0.320, 0.080)),
            SkyPhase.Dusk to Phase(305.0, Stop(0.925, 0.040), Stop(0.310, 0.080)),
            SkyPhase.Night to Phase(272.0, Stop(0.928, 0.030), Stop(0.280, 0.070)),
        )

    fun colors(mood: SkyMood): BackgroundColor =
        BackgroundColor(
            light = topColor(mood, dark = false, increasedContrast = false),
            dark = topColor(mood, dark = true, increasedContrast = false),
            lightIncreasedContrast = topColor(mood, dark = false, increasedContrast = true),
            darkIncreasedContrast = topColor(mood, dark = true, increasedContrast = true),
        )

    fun topColor(
        mood: SkyMood,
        dark: Boolean,
        increasedContrast: Boolean,
    ): Long {
        val phase = phases.getValue(mood.phase)
        val base = if (dark) phase.dark else phase.light
        val (weatherChroma, weatherLightness, weatherHue) =
            when (mood.weather) {
                SkyWeather.Clear -> Triple(1.0, 0.0, 0.0)
                SkyWeather.Overcast -> Triple(0.35, -0.008, 0.0)
                SkyWeather.Rain -> Triple(0.55, -0.018, -12.0)
            }
        val (seasonChroma, seasonHue) =
            when (mood.season) {
                SkySeason.Summer -> 1.1 to 6.0
                SkySeason.Winter -> 0.85 to -6.0
                SkySeason.Spring, SkySeason.Autumn -> 1.0 to 0.0
            }
        var lightness = base.lightness + weatherLightness * (if (dark) DARK_WEATHER_DIMMING else 1.0)
        if (!dark) lightness = max(lightness, LIGHT_MIN_LIGHTNESS)
        var chroma = base.chroma * weatherChroma * seasonChroma
        if (increasedContrast) {
            val canvasLightness = oklabLightness(if (dark) CANVAS_DARK else CANVAS_LIGHT)
            lightness = canvasLightness + (lightness - canvasLightness) * INCREASED_CONTRAST_KEEP
            chroma *= INCREASED_CONTRAST_KEEP
        }
        return oklchToArgb(lightness, chroma, phase.hue + weatherHue + seasonHue)
    }

    internal fun oklchToArgb(
        lightness: Double,
        chroma: Double,
        hueDegrees: Double,
    ): Long {
        val a = chroma * cos(hueDegrees * PI / 180)
        val b = chroma * sin(hueDegrees * PI / 180)
        val l = (lightness + 0.3963377774 * a + 0.2158037573 * b).pow(3)
        val m = (lightness - 0.1055613458 * a - 0.0638541728 * b).pow(3)
        val s = (lightness - 0.0894841775 * a - 1.2914855480 * b).pow(3)
        val red = 4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s
        val green = -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s
        val blue = -0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s
        return 0xFF000000L or (encode(red) shl 16) or (encode(green) shl 8) or encode(blue)
    }

    internal fun oklabLightness(argb: Long): Double {
        val r = linear(argb shr 16)
        val g = linear(argb shr 8)
        val b = linear(argb)
        val l = 0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b
        val m = 0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b
        val s = 0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b
        return 0.2104542553 * cbrt(l) + 0.7936177850 * cbrt(m) - 0.0040720433 * cbrt(s)
    }

    /** WCAG 2.x contrast ratio between two opaque ARGB colours. */
    internal fun contrast(
        first: Long,
        second: Long,
    ): Double {
        val a = luminance(first)
        val b = luminance(second)
        return (max(a, b) + 0.05) / (minOf(a, b) + 0.05)
    }

    private fun luminance(argb: Long): Double =
        0.2126 * linear(argb shr 16) + 0.7152 * linear(argb shr 8) + 0.0722 * linear(argb)

    private fun linear(channel: Long): Double {
        val v = (channel and 0xFF) / 255.0
        return if (v <= 0.04045) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
    }

    private fun encode(linear: Double): Long {
        val v = linear.coerceIn(0.0, 1.0)
        val srgb = if (v <= 0.0031308) 12.92 * v else 1.055 * v.pow(1 / 2.4) - 0.055
        return (srgb * 255).roundToLong().coerceIn(0, 255)
    }
}

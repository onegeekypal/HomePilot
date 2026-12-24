package pl.onegeekypal.homepurser.background

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SkyPaletteTest {
    private val allMoods =
        SkyPhase.entries.flatMap { phase ->
            SkyWeather.entries.flatMap { weather ->
                SkySeason.entries.map { season -> SkyMood(phase, weather, season) }
            }
        }

    private data class Appearance(
        val name: String,
        val dark: Boolean,
        val increasedContrast: Boolean,
        val text: Long,
        val secondaryText: Long,
    )

    // Text and secondary text tokens from DESIGN.md, Surface and Increased contrast.
    private val appearances =
        listOf(
            Appearance("light", false, false, text = 0xFF14171C, secondaryText = 0xFF5B6472),
            Appearance("dark", true, false, text = 0xFFECEEF2, secondaryText = 0xFF9AA3B2),
            Appearance("light IC", false, true, text = 0xFF14171C, secondaryText = 0xFF4D5561),
            Appearance("dark IC", true, true, text = 0xFFECEEF2, secondaryText = 0xFFB3BAC5),
        )

    @Test
    fun textKeepsContrastOnEverySky() {
        for (appearance in appearances) {
            for (mood in allMoods) {
                val sky = SkyPalette.topColor(mood, appearance.dark, appearance.increasedContrast)
                val secondary = SkyPalette.contrast(appearance.secondaryText, sky)
                val text = SkyPalette.contrast(appearance.text, sky)
                assertTrue(secondary >= 4.5, "${appearance.name} $mood: secondary text $secondary:1")
                assertTrue(text >= 7.0, "${appearance.name} $mood: text $text:1")
            }
        }
    }

    @Test
    fun textKeepsContrastOnEveryPaletteColour() {
        for (appearance in appearances) {
            val palettes = BackgroundPaletteName.entries.map { it.name to AbstractPalettes.colors(it) }
            for ((palette, colors) in palettes + ("Plain" to AbstractPalettes.plain)) {
                assertEquals(3, colors.size)
                for (color in colors) {
                    val argb =
                        when {
                            appearance.dark && appearance.increasedContrast -> color.darkIncreasedContrast
                            appearance.dark -> color.dark
                            appearance.increasedContrast -> color.lightIncreasedContrast
                            else -> color.light
                        }
                    val secondary = SkyPalette.contrast(appearance.secondaryText, argb)
                    assertTrue(secondary >= 4.5, "${appearance.name} $palette: secondary text $secondary:1")
                }
            }
        }
    }

    @Test
    fun increasedContrastSitsCloserToTheCanvas() {
        for (mood in allMoods) {
            for (dark in listOf(false, true)) {
                val canvas = if (dark) SkyPalette.CANVAS_DARK else SkyPalette.CANVAS_LIGHT
                val normal = SkyPalette.contrast(canvas, SkyPalette.topColor(mood, dark, increasedContrast = false))
                val increased = SkyPalette.contrast(canvas, SkyPalette.topColor(mood, dark, increasedContrast = true))
                assertTrue(increased <= normal, "$mood dark=$dark")
            }
        }
    }

    @Test
    fun colorsAreOpaque() {
        val colors = SkyPalette.colors(SkyMood())
        listOf(colors.light, colors.dark, colors.lightIncreasedContrast, colors.darkIncreasedContrast).forEach {
            assertEquals(0xFF, (it shr 24).toInt() and 0xFF)
        }
    }

    @Test
    fun oklchRoundTripsKnownColours() {
        // Pure white and black at zero chroma.
        assertEquals(0xFFFFFFFFL, SkyPalette.oklchToArgb(1.0, 0.0, 0.0))
        assertEquals(0xFF000000L, SkyPalette.oklchToArgb(0.0, 0.0, 0.0))
    }
}

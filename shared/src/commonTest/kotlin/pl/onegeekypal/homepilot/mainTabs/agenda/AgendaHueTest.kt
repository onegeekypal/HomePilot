package pl.onegeekypal.homepilot.mainTabs.agenda

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AgendaHueTest {
    /** System palette plus Apple and Home Assistant defaults. */
    private val hues =
        listOf(
            "#FF3B30",
            "#FF9500",
            "#FFCC00",
            "#34C759",
            "#00C7BE",
            "#30B0C7",
            "#007AFF",
            "#5856D6",
            "#AF52DE",
            "#FF2D55",
            "#A2845E",
            "#4A90D9",
            "#8E8E93",
        )
    private val lightSurface = 0xFFFFFFFFL
    private val darkSurface = 0xFF1C1C1EL

    @Test
    fun textReadsOnEveryFillInBothThemes() {
        for (hex in hues) {
            for ((surface, dark) in listOf(lightSurface to false, darkSurface to true)) {
                val c = AgendaHuePalette.colors(hex, surface, dark)
                assertTrue(AgendaHuePalette.contrast(c.text, c.fill) >= 4.5, "$hex text, dark=$dark")
                assertTrue(AgendaHuePalette.contrast(c.secondaryText, c.fill) >= 4.5, "$hex secondary, dark=$dark")
                assertTrue(AgendaHuePalette.contrast(c.pastText, c.pastFill) >= 4.5, "$hex past text, dark=$dark")
            }
        }
    }

    @Test
    fun anyCalendarColourStaysReadableOnTheCardColours() {
        val levels = listOf(0x00, 0x20, 0x40, 0x60, 0x80, 0xA0, 0xC0, 0xE0, 0xFF)
        val hex = { v: Int -> v.toString(16).padStart(2, '0') }
        for (r in levels) {
            for (g in levels) {
                for (b in levels) {
                    val base = "#" + hex(r) + hex(g) + hex(b)
                    for ((surface, dark) in listOf(0xFFFFFFFFL to false, 0xFF1B1E24L to true)) {
                        val c = AgendaHuePalette.colors(base, surface, dark)
                        val pairs =
                            listOf(
                                c.text to c.fill,
                                c.secondaryText to c.fill,
                                c.pastText to c.pastFill,
                                c.pastSecondaryText to c.pastFill,
                            )
                        for ((text, fill) in pairs) {
                            assertTrue(AgendaHuePalette.contrast(text, fill) >= 4.5, "$base dark=$dark")
                        }
                    }
                }
            }
        }
    }

    @Test
    fun colorsAreOpaqueAndTheSwatchIsTheCalendarColour() {
        val c = AgendaHuePalette.colors("#007AFF", lightSurface, dark = false)
        assertEquals(0xFF007AFFL, c.swatch)
        for (argb in listOf(c.fill, c.pastFill, c.text, c.pastText, c.secondaryText, c.rim)) {
            assertEquals(0xFFL, argb shr 24)
        }
    }

    @Test
    fun pastFillIsPaler() {
        val c = AgendaHuePalette.colors("#FF3B30", lightSurface, dark = false)
        assertTrue(
            AgendaHuePalette.contrast(c.pastFill, lightSurface) < AgendaHuePalette.contrast(c.fill, lightSurface),
        )
    }

    @Test
    fun unreadableColoursFallBackToTheDefaultBlue() {
        assertEquals(0xFF4A90D9L, AgendaHuePalette.colors("not a colour", lightSurface, dark = false).swatch)
        assertEquals(0xFF4A90D9L, AgendaHuePalette.colors("#12", lightSurface, dark = false).swatch)
    }

    @Test
    fun contrastMatchesTheWcagExtremes() {
        assertEquals(21.0, AgendaHuePalette.contrast(0xFF000000L, 0xFFFFFFFFL), 0.01)
        assertEquals(1.0, AgendaHuePalette.contrast(0xFF777777L, 0xFF777777L), 0.0001)
    }
}

package pl.onegeekypal.homepurser.background

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class AbstractSceneTest {
    private fun frame(
        style: BackgroundStyle,
        seconds: Double,
        tiltX: Double = 0.0,
    ) = AbstractScene.frame(style, seconds, aspect = 2.1, tiltX = tiltX, tiltY = 0.0)

    @Test
    fun colourStaysOnItsSideOfTheFade() {
        for (style in BackgroundStyle.entries) {
            for (second in 0..140 step 7) {
                val frame = AbstractScene.frame(style, second.toDouble(), aspect = 2.1, tiltX = 1.0, tiltY = 1.0)
                assertTrue(frame.fadeStart < frame.fadeEnd, "$style fade order")
                frame.blobs.forEach {
                    assertTrue(it.colorIndex in 0..2, "$style blob colour")
                    assertTrue(it.alpha in 0f..1f, "$style blob alpha")
                    if (frame.fadeFromBottom) {
                        assertTrue(it.y > frame.fadeStart, "$style blob at ${it.y}")
                    } else {
                        assertTrue(it.y < frame.fadeEnd, "$style blob at ${it.y}")
                    }
                }
                frame.washColorIndex?.let { assertTrue(it in 0..2) }
                assertTrue(frame.washAlpha in 0f..1f)
            }
        }
    }

    @Test
    fun everyStyleMovesSlowly() {
        for (style in BackgroundStyle.entries) {
            assertNotEquals(frame(style, 0.0), frame(style, 5.0), "$style moves")
        }
    }

    @Test
    fun tiltLightFollowsTheTilt() {
        assertNotEquals(frame(BackgroundStyle.Tilt, 0.0, tiltX = 0.0), frame(BackgroundStyle.Tilt, 0.0, tiltX = 0.8))
    }

    @Test
    fun horizonGlowsFromTheBottom() {
        val frame = frame(BackgroundStyle.Horizon, 3.0)
        assertTrue(frame.fadeFromBottom)
        assertTrue(frame.blobs.all { it.y > 0.9f })
    }

    @Test
    fun auroraIsAChainOfSoftDots() {
        assertEquals(3 * AbstractScene.AURORA_SAMPLES, frame(BackgroundStyle.Aurora, 3.0).blobs.size)
    }

    @Test
    fun auroraDotsStillOverlapOnAWideScreen() {
        val dots = AbstractScene.frame(BackgroundStyle.Aurora, 3.0, aspect = 0.5, tiltX = 0.0, tiltY = 0.0).blobs
        val spacing = dots[1].x - dots[0].x
        assertTrue(dots[0].radius >= spacing * 2.9f)
    }

    @Test
    fun tiltIsReadRelativeToTheScreenInEveryRotation() {
        // Gravity along the device axes when the screen is held comfortably in each rotation.
        val held = listOf(0.0 to -0.7, -0.7 to 0.0, 0.0 to 0.7, 0.7 to 0.0)
        held.forEachIndexed { quarterTurns, (x, y) ->
            val tilt = AbstractScene.screenTilt(x, y, quarterTurns)
            assertEquals(0.0, tilt.x, 1e-9, "x at $quarterTurns")
            assertEquals(0.0, tilt.y, 1e-9, "y at $quarterTurns")
        }
        assertEquals(0.4, AbstractScene.screenTilt(0.2, -0.7, 0).x, 1e-9)
        assertEquals(0.4, AbstractScene.screenTilt(-0.7, -0.2, 1).x, 1e-9)
    }

    @Test
    fun everyPaletteHasThreeColoursAndATitle() {
        for (palette in BackgroundPaletteName.entries) {
            assertEquals(3, AbstractPalettes.colors(palette).size)
            assertTrue(palette.title.isNotBlank())
        }
        assertEquals(3, AbstractPalettes.plain.size)
    }
}

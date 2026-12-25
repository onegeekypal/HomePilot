package pl.onegeekypal.homepurser.background

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * A soft round field of one palette colour: full [alpha] at the centre, transparent at the
 * edge. Position is a fraction of the width ([x]) and height ([y]); [radius] is a fraction of
 * the width.
 */
data class SceneBlob(
    val x: Float,
    val y: Float,
    val radius: Float,
    val colorIndex: Int,
    val alpha: Float,
)

/**
 * One frame of a background. Draw over the canvas, in order: a full-screen wash of palette
 * colour [washColorIndex] at [washAlpha] (if any), the [blobs], then the canvas fade. The fade
 * runs from transparent at [fadeStart] to opaque canvas at [fadeEnd] (fractions of the height,
 * measured from the top). When [fadeFromBottom] is set it is reversed: opaque canvas at
 * [fadeStart], transparent at [fadeEnd], so colour shows only near the bottom edge.
 *
 * Normal alpha blending only, so nothing goes past a palette colour (DESIGN.md, Backgrounds).
 */
data class SceneFrame(
    val washColorIndex: Int?,
    val washAlpha: Float,
    val blobs: List<SceneBlob>,
    val fadeStart: Float,
    val fadeEnd: Float,
    val fadeFromBottom: Boolean,
)

/** Where Tilt light's pool leans, each axis in -1..1, relative to the screen. */
data class SceneTilt(
    val x: Double,
    val y: Double,
)

/**
 * The slow motion of every background style, shared so both platforms move alike. Each style
 * draws from a three-colour palette (`BackgroundState.palette`).
 */
object AbstractScene {
    /** At most this many frames a second. */
    const val FRAMES_PER_SECOND = 30

    /** The moment a frozen background (Reduce Motion, Low Power) shows. */
    const val STILL_SECONDS = 12.0

    /** How many soft dots make up one Aurora ribbon. */
    const val AURORA_SAMPLES = 41

    /** The smallest Aurora dot: three times the dot spacing, so wide screens show no beads. */
    private const val AURORA_MIN_RADIUS = 0.09

    /** The vertical gravity of a device held comfortably, which counts as no tilt. */
    private const val RESTING_GRAVITY_Y = -0.7

    private const val TOP_FADE_START = 0.28f
    private const val TOP_FADE_END = 0.55f

    /**
     * The frame at [seconds] for [style] on a surface [aspect] times taller than it is wide.
     * [tiltX] and [tiltY] are the device's tilt in -1..1 and only move Tilt light.
     */
    fun frame(
        style: BackgroundStyle,
        seconds: Double,
        aspect: Double,
        tiltX: Double,
        tiltY: Double,
    ): SceneFrame =
        when (style) {
            BackgroundStyle.Plain -> plain(seconds)
            BackgroundStyle.Sky -> sky(seconds)
            BackgroundStyle.Drift -> drift(seconds)
            BackgroundStyle.Aurora -> aurora(seconds, aspect.coerceIn(0.5, 3.0))
            BackgroundStyle.Horizon -> horizon(seconds)
            BackgroundStyle.Tilt -> tilt(seconds, tiltX.coerceIn(-1.0, 1.0), tiltY.coerceIn(-1.0, 1.0))
        }

    /**
     * Turns gravity into a tilt. [gravityX] and [gravityY] are in G along the device's own
     * axes, as Core Motion reports them (upright is y = -1). [quarterTurns] is how far the
     * screen is rotated from the device's natural orientation, as Android's `Surface.ROTATION_*`.
     */
    fun screenTilt(
        gravityX: Double,
        gravityY: Double,
        quarterTurns: Int,
    ): SceneTilt {
        val (x, y) =
            when (quarterTurns.mod(4)) {
                1 -> -gravityY to gravityX
                2 -> -gravityX to -gravityY
                3 -> gravityY to -gravityX
                else -> gravityX to gravityY
            }
        return SceneTilt((x * 2).coerceIn(-1.0, 1.0), ((y - RESTING_GRAVITY_Y) * 2).coerceIn(-1.0, 1.0))
    }

    private fun turn(
        seconds: Double,
        loop: Double,
    ): Double = 2 * PI * seconds / loop

    /** One faint neutral pool of light wandering across the top. */
    private fun plain(seconds: Double): SceneFrame {
        val t = turn(seconds, 80.0)
        val blob = SceneBlob(f(0.5 + 0.3 * sin(t)), f(0.08 + 0.04 * cos(t * 0.7)), 0.9f, 0, 1f)
        return topFrame(null, 0f, listOf(blob))
    }

    /** The sky wash, its lower edge breathing slowly. */
    private fun sky(seconds: Double): SceneFrame {
        val t = turn(seconds, 50.0)
        val breath = sin(t).toFloat()
        return SceneFrame(
            washColorIndex = 0,
            washAlpha = 1f,
            blobs = emptyList(),
            fadeStart = 0.08f + 0.03f * breath,
            fadeEnd = 0.42f + 0.05f * breath,
            fadeFromBottom = false,
        )
    }

    private fun drift(seconds: Double): SceneFrame {
        val t = turn(seconds, 60.0)
        val blobs =
            listOf(
                SceneBlob(f(0.25 + 0.18 * sin(t)), f(0.10 + 0.06 * cos(t * 1.3)), 0.75f, 0, 1f),
                SceneBlob(f(0.75 + 0.15 * cos(t * 0.8)), f(0.16 + 0.08 * sin(t)), 0.75f, 1, 1f),
                SceneBlob(f(0.50 + 0.22 * sin(t * 0.6 + 2)), f(0.30 + 0.06 * cos(t * 0.9)), 0.75f, 2, 1f),
            )
        return topFrame(1, 0.55f, blobs)
    }

    /**
     * Three ribbons, each a chain of overlapping soft dots along a slow wave. Overlap builds
     * the colour up smoothly, so the ribbon has no hard edge at any size.
     */
    private fun aurora(
        seconds: Double,
        aspect: Double,
    ): SceneFrame {
        val t = turn(seconds, 45.0)
        val radius = f(maxOf(0.06 * aspect, AURORA_MIN_RADIUS))
        val blobs =
            (0 until 3).flatMap { index ->
                val base = 0.11 + index * 0.09
                val wavelength = 1.1 + index * 0.3
                val phase = t * (if (index % 2 == 0) 1 else -1) + index * 1.7
                (0 until AURORA_SAMPLES).map { sample ->
                    val x = -0.1 + 1.2 * sample / (AURORA_SAMPLES - 1)
                    val y = base + 0.035 * sin(2 * PI * x / wavelength + phase)
                    SceneBlob(f(x), f(y), radius, index, 0.3f)
                }
            }
        return topFrame(null, 0f, blobs)
    }

    /** Colour rising from the bottom edge, its fields swelling and sliding slowly. */
    private fun horizon(seconds: Double): SceneFrame {
        val t = turn(seconds, 55.0)
        val blobs =
            (0 until 3).map { index ->
                val phase = t + index * 2 * PI / 3
                SceneBlob(f(0.2 + index * 0.3 + 0.12 * sin(phase)), f(1.04 - 0.04 * cos(phase * 1.3)), 0.8f, index, 1f)
            }
        return SceneFrame(
            washColorIndex = 1,
            washAlpha = 0.45f,
            blobs = blobs,
            fadeStart = 0.45f,
            fadeEnd = 0.78f,
            fadeFromBottom = true,
        )
    }

    /** A pool of light that follows the tilt, with a slow idle sway so it is never fully still. */
    private fun tilt(
        seconds: Double,
        tiltX: Double,
        tiltY: Double,
    ): SceneFrame {
        val t = turn(seconds, 30.0)
        val swayX = 0.04 * sin(t)
        val swayY = 0.015 * cos(t * 0.8)
        val blobs =
            listOf(
                SceneBlob(0.5f, 0.10f, 1.1f, 0, 0.8f),
                SceneBlob(f(0.5 + 0.28 * tiltX + swayX), f(0.14 + 0.06 * tiltY + swayY), 0.7f, 2, 1f),
            )
        return topFrame(null, 0f, blobs)
    }

    private fun topFrame(
        washColorIndex: Int?,
        washAlpha: Float,
        blobs: List<SceneBlob>,
    ) = SceneFrame(washColorIndex, washAlpha, blobs, TOP_FADE_START, TOP_FADE_END, fadeFromBottom = false)

    private fun f(value: Double): Float = value.toFloat()
}

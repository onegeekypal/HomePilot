package pl.onegeekypal.homepurser.android

import android.animation.ValueAnimator
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.PowerManager
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import pl.onegeekypal.homepurser.background.AbstractScene
import pl.onegeekypal.homepurser.background.BackgroundColor
import pl.onegeekypal.homepurser.background.BackgroundStyle

private const val NANOS_PER_SECOND = 1_000_000_000.0
private const val STANDARD_GRAVITY = SensorManager.GRAVITY_EARTH.toDouble()
private const val TILT_SMOOTHING = 0.15

/**
 * Every background style, drawn from the shared [AbstractScene] in the palette's three colours.
 * A new palette (a new sky, another palette, light/dark) crossfades over three seconds, or
 * instantly when animations are off.
 */
@Composable
fun SceneBackground(
    style: BackgroundStyle,
    palette: List<BackgroundColor>,
    modifier: Modifier = Modifier,
    still: Boolean = false,
) {
    val dark = isDarkBackground()
    val increasedContrast = rememberIncreasedContrast()
    val canvas = canvasColor()
    val colors = palette.map { Color(it.value(dark, increasedContrast)) }
    val animate = rememberOnResume { ValueAnimator.areAnimatorsEnabled() }
    Crossfade(
        targetState = style to colors,
        animationSpec = if (animate && !still) tween(CROSSFADE_MILLIS) else snap(),
        label = "background",
        modifier = modifier.background(canvas),
    ) { (shownStyle, shownColors) ->
        SceneCanvas(shownStyle, shownColors, canvas, still, Modifier.fillMaxSize())
    }
}

/**
 * Draws one style. Redraws at most 30 times a second while the screen is visible; holds a
 * still frame when animations are off, in battery saver, or when [still] is set (previews).
 */
@Composable
private fun SceneCanvas(
    style: BackgroundStyle,
    colors: List<Color>,
    canvas: Color,
    still: Boolean,
    modifier: Modifier,
) {
    val powerSave = rememberPowerSaveMode()
    val animate = rememberOnResume { ValueAnimator.areAnimatorsEnabled() }
    val frozen = still || !animate || powerSave

    var seconds by remember { mutableDoubleStateOf(AbstractScene.STILL_SECONDS) }
    LaunchedEffect(frozen) {
        seconds = AbstractScene.STILL_SECONDS
        if (frozen) return@LaunchedEffect
        val interval = NANOS_PER_SECOND / AbstractScene.FRAMES_PER_SECOND
        var last = 0L
        while (true) {
            // The frame clock stops while the app is not visible, so this pauses with it.
            withFrameNanos { now ->
                if (now - last >= interval) {
                    last = now
                    seconds = now / NANOS_PER_SECOND
                }
            }
        }
    }
    val tilt = rememberTilt(enabled = style == BackgroundStyle.Tilt && !frozen)

    Canvas(modifier) {
        drawRect(canvas)
        if (colors.size != 3 || size.width <= 0f) return@Canvas
        val aspect = (size.height / size.width).toDouble()
        val frame = AbstractScene.frame(style, seconds, aspect, tilt.first, tilt.second)
        frame.washColorIndex?.let { drawRect(colors[it].copy(alpha = frame.washAlpha)) }
        frame.blobs.forEach { blob ->
            val color = colors[blob.colorIndex]
            val center = Offset(blob.x * size.width, blob.y * size.height)
            val radius = blob.radius * size.width
            drawCircle(
                brush = Brush.radialGradient(listOf(color.copy(alpha = blob.alpha), Color.Transparent), center, radius),
                radius = radius,
                center = center,
            )
        }
        val clear = canvas.copy(alpha = 0f)
        drawRect(
            Brush.verticalGradient(
                frame.fadeStart to if (frame.fadeFromBottom) canvas else clear,
                frame.fadeEnd to if (frame.fadeFromBottom) clear else canvas,
                startY = 0f,
                endY = size.height,
            ),
        )
    }
}

/** A system setting, read again each time the app comes back, so a change applies at once. */
@Composable
internal fun <T> rememberOnResume(read: () -> T): T {
    var value by remember { mutableStateOf(read()) }
    LifecycleResumeEffect(Unit) {
        value = read()
        onPauseOrDispose {}
    }
    return value
}

/** Battery saver, kept current while the background is on screen. */
@Composable
private fun rememberPowerSaveMode(): Boolean {
    val context = LocalContext.current
    val powerManager = remember(context) { context.getSystemService(Context.POWER_SERVICE) as? PowerManager }
    var powerSave by remember { mutableStateOf(powerManager?.isPowerSaveMode == true) }
    DisposableEffect(context) {
        val receiver =
            object : BroadcastReceiver() {
                override fun onReceive(
                    context: Context,
                    intent: Intent,
                ) {
                    powerSave = powerManager?.isPowerSaveMode == true
                }
            }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        onDispose { context.unregisterReceiver(receiver) }
    }
    return powerSave
}

/** The device's tilt in -1..1 (x, y), smoothed, from the gravity sensor. Zero when not [enabled]. */
@Composable
private fun rememberTilt(enabled: Boolean): Pair<Double, Double> {
    val context = LocalContext.current
    var tilt by remember { mutableStateOf(0.0 to 0.0) }
    DisposableEffect(enabled, context) {
        val sensors = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val gravity = sensors?.getDefaultSensor(Sensor.TYPE_GRAVITY)
        if (!enabled || sensors == null || gravity == null) {
            tilt = 0.0 to 0.0
            return@DisposableEffect onDispose {}
        }
        val display = ContextCompat.getDisplayOrDefault(context)
        val listener =
            object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    // Android's axes point the other way from Core Motion's; flip both to match iOS.
                    val target =
                        AbstractScene.screenTilt(
                            gravityX = -event.values[0] / STANDARD_GRAVITY,
                            gravityY = -event.values[1] / STANDARD_GRAVITY,
                            quarterTurns = display.rotation,
                        )
                    val (oldX, oldY) = tilt
                    tilt =
                        (oldX + (target.x - oldX) * TILT_SMOOTHING) to (oldY + (target.y - oldY) * TILT_SMOOTHING)
                }

                override fun onAccuracyChanged(
                    sensor: Sensor,
                    accuracy: Int,
                ) = Unit
            }
        val periodMicros = 1_000_000 / AbstractScene.FRAMES_PER_SECOND
        sensors.registerListener(listener, gravity, periodMicros)
        onDispose {
            sensors.unregisterListener(listener)
            tilt = 0.0 to 0.0
        }
    }
    return tilt
}

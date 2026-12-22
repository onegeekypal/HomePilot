package pl.onegeekypal.homepilot.android

import android.app.UiModeManager
import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

/** The Material schemes the app uses, built from the DESIGN.md tokens (kept for tests). */
internal val FallbackLightColors: ColorScheme = LightTokens.toColorScheme()
internal val FallbackDarkColors: ColorScheme = DarkTokens.toColorScheme()

/**
 * HomePilot's theme: the DESIGN.md tokens on fixed neutral surfaces with a blue accent.
 * Colours do not follow the wallpaper (no Material You dynamic colour). Screens read
 * [HomePilotTheme.colors] for roles and surfaces, `MaterialTheme` for Material components,
 * [HomePilotType] for type roles, and [Radius] / [Space] for shape and spacing.
 */
@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val increasedContrast = rememberIncreasedContrast()
    val tokens = homePilotColors(darkTheme, increasedContrast)
    CompositionLocalProvider(LocalHomePilotColors provides tokens) {
        MaterialTheme(
            colorScheme = tokens.toColorScheme(),
            typography = homePilotTypography,
            shapes = homePilotShapes,
            content = content,
        )
    }
}

/** The system contrast setting (Android 14+); older versions have none. */
internal fun Context.prefersIncreasedContrast(): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
        (getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager)?.contrast?.let { it > 0f } == true

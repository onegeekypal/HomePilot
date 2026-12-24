package pl.onegeekypal.homepurser.android

import android.app.UiModeManager
import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

/**
 * HomePurser's theme: the DESIGN.md tokens on fixed neutral surfaces with a blue accent.
 * Colours do not follow the wallpaper (no Material You dynamic colour). Screens read
 * [HomePurserTheme.colors] for roles and surfaces, `MaterialTheme` for Material components,
 * [HomePurserType] for type roles, and [Radius] / [Space] for shape and spacing.
 */
@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val increasedContrast = rememberIncreasedContrast()
    val tokens = homePurserColors(darkTheme, increasedContrast)
    CompositionLocalProvider(LocalHomePurserColors provides tokens) {
        MaterialTheme(
            colorScheme = tokens.toColorScheme(),
            typography = homePurserTypography,
            shapes = homePurserShapes,
            content = content,
        )
    }
}

/** The system contrast setting (Android 14+); older versions have none. */
internal fun Context.prefersIncreasedContrast(): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
        (getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager)?.contrast?.let { it > 0f } == true

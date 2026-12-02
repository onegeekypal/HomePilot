package pl.onegeekypal.homepilot.android

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.math.max
import kotlin.math.min
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The fallback palette (devices without Material You) keeps text readable: WCAG AA,
 * 4.5:1, for every text-on-background pair the app draws, in light and dark.
 * Material You colours come from the system, which guarantees its own contrast.
 */
class ThemeContrastTest {
    private fun contrast(
        a: Color,
        b: Color,
    ): Double {
        val la = a.luminance().toDouble()
        val lb = b.luminance().toDouble()
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }

    private fun pairs(scheme: ColorScheme) =
        mapOf(
            "onPrimary on primary" to (scheme.onPrimary to scheme.primary),
            "onSurface on surface" to (scheme.onSurface to scheme.surface),
            "onSurfaceVariant on surface" to (scheme.onSurfaceVariant to scheme.surface),
            "onBackground on background" to (scheme.onBackground to scheme.background),
            // Text buttons and links are drawn in the accent on the page.
            "primary on surface" to (scheme.primary to scheme.surface),
            "primary on surfaceContainerLow" to (scheme.primary to scheme.surfaceContainerLow),
            "onPrimaryContainer on primaryContainer" to (scheme.onPrimaryContainer to scheme.primaryContainer),
            "onSecondaryContainer on secondaryContainer" to
                (scheme.onSecondaryContainer to scheme.secondaryContainer),
        )

    private fun assertReadable(
        name: String,
        scheme: ColorScheme,
    ) {
        for ((pair, colors) in pairs(scheme)) {
            val ratio = contrast(colors.first, colors.second)
            assertTrue(ratio >= 4.5, "$name: $pair is %.2f:1, below 4.5:1".format(ratio))
        }
    }

    @Test
    fun lightFallbackTextMeetsAa() = assertReadable("light", FallbackLightColors)

    @Test
    fun darkFallbackTextMeetsAa() = assertReadable("dark", FallbackDarkColors)
}

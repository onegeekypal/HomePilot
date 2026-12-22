package pl.onegeekypal.homepilot.android

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import kotlin.math.max
import kotlin.math.min
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The DESIGN.md palette keeps text readable in every appearance (light, dark, and both with
 * increased contrast): ink on a role fill at least 11:1, white on a glyph disc at least
 * 4.2:1 light and 3.3:1 dark (icons only), secondary text on a card at least 5.9:1, and
 * WCAG AA (4.5:1) for every other text-on-background pair the app draws.
 */
class ThemeContrastTest {
    private val appearances =
        mapOf(
            "light" to LightTokens,
            "dark" to DarkTokens,
            "light, increased contrast" to LightHighContrastTokens,
            "dark, increased contrast" to DarkHighContrastTokens,
        )

    private fun contrast(
        a: Color,
        b: Color,
    ): Double {
        val la = a.luminance().toDouble()
        val lb = b.luminance().toDouble()
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }

    private fun assertAtLeast(
        minimum: Double,
        name: String,
        foreground: Color,
        background: Color,
    ) {
        val ratio = contrast(foreground.compositeOver(background), background)
        assertTrue(ratio >= minimum, "$name is %.2f:1, below %.1f:1".format(ratio, minimum))
    }

    private fun HomePilotColors.roles() =
        mapOf(
            "primary" to primary,
            "lights" to lights,
            "heating" to heating,
            "secure" to secure,
            "attention" to attention,
            "sage" to roomSage,
            "terracotta" to roomTerracotta,
            "teal" to roomTeal,
            "plum" to roomPlum,
            "graphite" to roomGraphite,
        )

    @Test
    fun inkOnFillIsAtLeast11() {
        for ((appearance, tokens) in appearances) {
            for ((role, colors) in tokens.roles()) {
                assertAtLeast(11.0, "$appearance $role ink on fill", colors.ink, colors.fill)
            }
        }
    }

    @Test
    fun whiteOnGlyphDiscIsReadableForIcons() {
        for ((appearance, tokens) in appearances) {
            val minimum = if (tokens.isDark) 3.3 else 4.2
            for ((role, colors) in tokens.roles()) {
                assertAtLeast(minimum, "$appearance white on $role glyph", tokens.onGlyph, colors.glyph)
            }
        }
    }

    @Test
    fun surfaceTextIsReadable() {
        for ((appearance, tokens) in appearances) {
            assertAtLeast(5.9, "$appearance secondary text on card", tokens.textSecondary, tokens.card)
            for ((surface, color) in mapOf("card" to tokens.card, "canvas" to tokens.canvas)) {
                assertAtLeast(4.5, "$appearance text on $surface", tokens.text, color)
                assertAtLeast(4.5, "$appearance secondary text on $surface", tokens.textSecondary, color)
                assertAtLeast(4.5, "$appearance accent on $surface", tokens.accent, color)
                assertAtLeast(4.5, "$appearance attention text on $surface", tokens.attentionText, color)
            }
            assertAtLeast(4.5, "$appearance on-accent on accent", tokens.onAccent, tokens.accent)
        }
    }

    @Test
    fun materialSchemeTextMeetsAa() {
        for ((appearance, tokens) in appearances) {
            for ((pair, colors) in materialPairs(tokens.toColorScheme())) {
                assertAtLeast(4.5, "$appearance $pair", colors.first, colors.second)
            }
        }
    }

    private fun materialPairs(scheme: ColorScheme) =
        mapOf(
            "onPrimary on primary" to (scheme.onPrimary to scheme.primary),
            "onSurface on surface" to (scheme.onSurface to scheme.surface),
            "onSurfaceVariant on surface" to (scheme.onSurfaceVariant to scheme.surface),
            "onSurface on surfaceContainerHighest" to (scheme.onSurface to scheme.surfaceContainerHighest),
            "onBackground on background" to (scheme.onBackground to scheme.background),
            "primary on surface" to (scheme.primary to scheme.surface),
            "primary on surfaceContainerLow" to (scheme.primary to scheme.surfaceContainerLow),
            "onPrimaryContainer on primaryContainer" to (scheme.onPrimaryContainer to scheme.primaryContainer),
            "onSecondaryContainer on secondaryContainer" to
                (scheme.onSecondaryContainer to scheme.secondaryContainer),
            "error on surface" to (scheme.error to scheme.surface),
            "onError on error" to (scheme.onError to scheme.error),
            "onErrorContainer on errorContainer" to (scheme.onErrorContainer to scheme.errorContainer),
        )

    @Test
    fun themeDoesNotUseDynamicColour() {
        // The schemes are the fixed tokens, so the wallpaper cannot change them.
        assertTrue(FallbackLightColors.primary == LightTokens.accent)
        assertTrue(FallbackDarkColors.surface == DarkTokens.card)
    }
}

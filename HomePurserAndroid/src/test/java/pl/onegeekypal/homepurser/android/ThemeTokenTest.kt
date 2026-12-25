package pl.onegeekypal.homepurser.android

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import kotlin.math.max
import kotlin.math.min
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ThemeTokenTest {
    private val appearances =
        mapOf(
            DesignTokenSpec.Mode.Light to homePurserColors(dark = false, increasedContrast = false),
            DesignTokenSpec.Mode.Dark to homePurserColors(dark = true, increasedContrast = false),
            DesignTokenSpec.Mode.LightHighContrast to homePurserColors(dark = false, increasedContrast = true),
            DesignTokenSpec.Mode.DarkHighContrast to homePurserColors(dark = true, increasedContrast = true),
        )

    @Test
    fun paletteMatchesDesignInAllAppearances() {
        for ((mode, colors) in appearances) {
            DesignTokenSpec.assertMatches(mode, colors.designTokens())
            // The design contrast check uses white as the foreground on every glyph disc.
            assertEquals(Color.White, colors.onGlyph, mode.key)
        }
    }

    private fun HomePurserColors.designTokens(): Map<String, Color> =
        buildMap {
            val roles =
                mapOf(
                    "primary" to primary,
                    "lights" to lights,
                    "heating" to heating,
                    "secure" to secure,
                    "attention" to attention,
                    "roomSage" to roomSage,
                    "roomTerracotta" to roomTerracotta,
                    "roomTeal" to roomTeal,
                    "roomPlum" to roomPlum,
                    "roomGraphite" to roomGraphite,
                )
            for ((name, colors) in roles) {
                put("${name}Fill", colors.fill)
                put("${name}Glyph", colors.glyph)
                put("${name}Ink", colors.ink)
            }
            put("canvas", canvas)
            put("card", card)
            put("text", text)
            put("textSecondary", textSecondary)
            put("accent", accent)
            put("onAccent", onAccent)
            put("attentionText", attentionText)
            put("levelFill", levelFill)
        }

    // Material's derived text colours are outside the canonical palette check.
    @Test
    fun materialSchemeTextMeetsAa() {
        for ((appearance, tokens) in appearances) {
            for ((pair, colors) in materialPairs(tokens.toColorScheme())) {
                val (foreground, background) = colors
                val foregroundLuminance = foreground.compositeOver(background).luminance().toDouble()
                val backgroundLuminance = background.luminance().toDouble()
                val ratio =
                    (max(foregroundLuminance, backgroundLuminance) + 0.05) /
                        (min(foregroundLuminance, backgroundLuminance) + 0.05)
                assertTrue(ratio >= 4.5, "${appearance.key} $pair is %.2f:1, below 4.5:1".format(ratio))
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
}

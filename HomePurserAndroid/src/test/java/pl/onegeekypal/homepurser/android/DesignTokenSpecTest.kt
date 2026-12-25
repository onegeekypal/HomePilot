package pl.onegeekypal.homepurser.android

import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** The exported DESIGN.md tokens load, and [DesignTokenSpec.assertMatches] catches drift. */
class DesignTokenSpecTest {
    @Test
    fun loadsEveryTokenInEveryMode() {
        val tokens = DesignTokenSpec.tokens
        assertTrue("primaryFill" in tokens && "textSecondary" in tokens && "roomGraphiteInk" in tokens)
        tokens.forEach { (name, modes) -> assertEquals(DesignTokenSpec.Mode.entries.toSet(), modes.keys, name) }
        val lightPrimaryFill = tokens.getValue("primaryFill").getValue(DesignTokenSpec.Mode.Light)
        assertEquals(DesignTokenSpec.parse("#FFDCEBFF"), lightPrimaryFill)
    }

    @Test
    fun matchingThemePasses() {
        val mode = DesignTokenSpec.Mode.Dark
        DesignTokenSpec.assertMatches(mode, DesignTokenSpec.tokens.mapValues { it.value.getValue(mode) })
    }

    @Test
    fun differingTokenFails() {
        val mode = DesignTokenSpec.Mode.Light
        val drifted = DesignTokenSpec.tokens.mapValues { it.value.getValue(mode) } + ("card" to Color(0xFFFEFFFF))
        assertFailsWith<AssertionError> { DesignTokenSpec.assertMatches(mode, drifted) }
    }

    @Test
    fun missingTokenFails() {
        val mode = DesignTokenSpec.Mode.Light
        val partial = DesignTokenSpec.tokens.mapValues { it.value.getValue(mode) } - "accent"
        assertFailsWith<AssertionError> { DesignTokenSpec.assertMatches(mode, partial) }
    }

    @Test
    fun unexpectedTokenFails() {
        val mode = DesignTokenSpec.Mode.DarkHighContrast
        val extra = DesignTokenSpec.tokens.mapValues { it.value.getValue(mode) } + ("unused" to Color.Black)
        val error = assertFailsWith<AssertionError> { DesignTokenSpec.assertMatches(mode, extra) }
        assertTrue(error.message.orEmpty().contains("unused is not a DESIGN.md token"))
    }
}

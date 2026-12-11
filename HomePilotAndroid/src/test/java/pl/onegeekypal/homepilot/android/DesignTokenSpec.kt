package pl.onegeekypal.homepilot.android

import androidx.compose.ui.graphics.Color
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.test.fail

/**
 * DESIGN.md's colour tokens, as `scripts/check-theme-tokens.py` exports them to
 * `docs/design-tokens.json`. That script also checks contrast and iOS parity; Android's
 * parity test compares the Compose theme against [tokens] with [assertMatches].
 */
object DesignTokenSpec {
    /** The four appearances DESIGN.md defines. Increased contrast falls back to the base value. */
    enum class Mode(
        val key: String,
    ) {
        Light("light"),
        Dark("dark"),
        LightHighContrast("lightHighContrast"),
        DarkHighContrast("darkHighContrast"),
    }

    /** Token name (`primaryFill`, `textSecondary`, `roomSageInk`, …) to its colour per mode. */
    val tokens: Map<String, Map<Mode, Color>> by lazy { load() }

    /**
     * Fails unless [actual] has exactly DESIGN.md's tokens and each matches in [mode].
     * Pass every colour token the Android theme defines, keyed by DESIGN.md's token name.
     */
    fun assertMatches(
        mode: Mode,
        actual: Map<String, Color>,
    ) {
        val problems = mutableListOf<String>()
        (tokens.keys - actual.keys).sorted().forEach { problems += "$it is missing from the Android theme" }
        (actual.keys - tokens.keys).sorted().forEach { problems += "$it is not a DESIGN.md token" }
        for ((name, colour) in actual) {
            val expected = tokens[name]?.get(mode) ?: continue
            if (!colour.sameAs(expected)) {
                problems += "$name is ${colour.hex()}, DESIGN.md says ${expected.hex()}"
            }
        }
        if (problems.isNotEmpty()) {
            fail("Android theme (${mode.key}) differs from DESIGN.md:\n" + problems.joinToString("\n"))
        }
    }

    private fun load(): Map<String, Map<Mode, Color>> {
        val file =
            System.getProperty("homepilot.designTokens")?.let(::File)
                ?: File("../docs/design-tokens.json")
        check(file.isFile) { "docs/design-tokens.json not found; run scripts/check-theme-tokens.py --write" }
        val root = Json.parseToJsonElement(file.readText()).jsonObject
        val tokens = root.getValue("tokens").jsonObject
        return tokens.mapValues { (_, modes) -> (modes as JsonObject).toModes() }
    }

    private fun JsonObject.toModes(): Map<Mode, Color> =
        Mode.entries.associateWith { parse(getValue(it.key).jsonPrimitive.content) }

    /** `#AARRGGBB`. */
    internal fun parse(hex: String): Color {
        require(hex.length == 9 && hex[0] == '#') { "Expected #AARRGGBB, got $hex" }
        return Color(hex.substring(1).toLong(16))
    }

    private fun Color.sameAs(other: Color): Boolean = hex() == other.hex()

    private fun Color.hex(): String {
        fun channel(value: Float) = Math.round(value * 255).toString(16).padStart(2, '0').uppercase()
        return "#" + channel(alpha) + channel(red) + channel(green) + channel(blue)
    }
}

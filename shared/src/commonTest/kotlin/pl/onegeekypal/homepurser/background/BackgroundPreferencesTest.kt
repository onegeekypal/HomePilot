package pl.onegeekypal.homepurser.background

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BackgroundPreferencesTest {
    private val json = Json

    @Test
    fun everyChoiceSurvivesAStoreRoundTrip() {
        for (style in BackgroundStyle.entries) {
            for (palette in BackgroundPaletteName.entries) {
                for (appearance in AppAppearance.entries) {
                    val prefs =
                        BackgroundPreferences(
                            style = style,
                            followTimeOfDay = false,
                            followWeather = true,
                            followSeason = true,
                            weatherEntityId = "weather.home",
                            palette = palette,
                            appearance = appearance,
                        )
                    val encoded = json.encodeToString(BackgroundPreferences.serializer(), prefs)
                    assertEquals(prefs, json.decodeFromString(BackgroundPreferences.serializer(), encoded))
                }
            }
        }
    }

    @Test
    fun anEmptyStoreGivesTheDefaults() {
        val prefs = json.decodeFromString(BackgroundPreferences.serializer(), "{}")
        assertEquals(BackgroundPreferences(), prefs)
        assertEquals(BackgroundStyle.Plain, prefs.style)
        assertEquals(AppAppearance.System, prefs.appearance)
        assertTrue(prefs.followTimeOfDay)
        assertFalse(prefs.followWeather || prefs.followSeason)
    }

    @Test
    fun onlyTheFourMovingStylesAreAbstract() {
        assertEquals(
            setOf(BackgroundStyle.Drift, BackgroundStyle.Aurora, BackgroundStyle.Horizon, BackgroundStyle.Tilt),
            BackgroundStyle.entries.filter { it.isAbstract }.toSet(),
        )
        assertTrue(BackgroundStyle.entries.all { it.title.isNotBlank() })
    }
}

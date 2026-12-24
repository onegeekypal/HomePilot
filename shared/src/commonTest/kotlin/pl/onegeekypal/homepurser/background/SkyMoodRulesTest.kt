package pl.onegeekypal.homepurser.background

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import pl.onegeekypal.homepurser.homeassistant.dataModels.EntityState
import kotlin.test.Test
import kotlin.test.assertEquals

class SkyMoodRulesTest {
    private fun sun(
        elevation: Double,
        rising: Boolean,
    ) = EntityState(
        entityId = "sun.sun",
        state = if (elevation > 0) "above_horizon" else "below_horizon",
        attributes =
            JsonObject(mapOf("elevation" to JsonPrimitive(elevation), "rising" to JsonPrimitive(rising))),
    )

    private fun weather(
        id: String,
        condition: String,
    ) = EntityState(entityId = id, state = condition)

    private fun home(latitude: Double) =
        EntityState(
            entityId = "zone.home",
            state = "0",
            attributes = JsonObject(mapOf("latitude" to JsonPrimitive(latitude))),
        )

    private val allOn =
        BackgroundPreferences(
            style = BackgroundStyle.Sky,
            followTimeOfDay = true,
            followWeather = true,
            followSeason = true,
        )

    @Test
    fun sunElevationBands() {
        assertEquals(SkyPhase.Day, SkyMoodRules.phaseFromSun(6.1, rising = true))
        assertEquals(SkyPhase.Dawn, SkyMoodRules.phaseFromSun(6.0, rising = true))
        assertEquals(SkyPhase.Dawn, SkyMoodRules.phaseFromSun(-6.0, rising = true))
        assertEquals(SkyPhase.Dusk, SkyMoodRules.phaseFromSun(2.0, rising = false))
        assertEquals(SkyPhase.Night, SkyMoodRules.phaseFromSun(-6.1, rising = false))
    }

    @Test
    fun clockFallbackHours() {
        assertEquals(SkyPhase.Night, SkyMoodRules.phaseFromClock(4))
        assertEquals(SkyPhase.Dawn, SkyMoodRules.phaseFromClock(5))
        assertEquals(SkyPhase.Day, SkyMoodRules.phaseFromClock(7))
        assertEquals(SkyPhase.Day, SkyMoodRules.phaseFromClock(17))
        assertEquals(SkyPhase.Dusk, SkyMoodRules.phaseFromClock(19))
        assertEquals(SkyPhase.Night, SkyMoodRules.phaseFromClock(20))
    }

    @Test
    fun weatherConditions() {
        assertEquals(SkyWeather.Clear, SkyMoodRules.weatherFromCondition("sunny"))
        assertEquals(SkyWeather.Clear, SkyMoodRules.weatherFromCondition("partlycloudy"))
        assertEquals(SkyWeather.Clear, SkyMoodRules.weatherFromCondition("unavailable"))
        assertEquals(SkyWeather.Overcast, SkyMoodRules.weatherFromCondition("cloudy"))
        assertEquals(SkyWeather.Overcast, SkyMoodRules.weatherFromCondition("snowy"))
        assertEquals(SkyWeather.Rain, SkyMoodRules.weatherFromCondition("pouring"))
        assertEquals(SkyWeather.Rain, SkyMoodRules.weatherFromCondition("lightning-rainy"))
    }

    @Test
    fun seasonsFlipSouthOfTheEquator() {
        assertEquals(SkySeason.Winter, SkyMoodRules.season(month = 12, latitude = 52.2))
        assertEquals(SkySeason.Summer, SkyMoodRules.season(month = 12, latitude = -33.9))
        assertEquals(SkySeason.Spring, SkyMoodRules.season(month = 4, latitude = null))
        assertEquals(SkySeason.Autumn, SkyMoodRules.season(month = 4, latitude = -33.9))
    }

    @Test
    fun signalsOffResolveToDefaults() {
        val states = listOf(sun(-20.0, rising = false), weather("weather.home", "rainy"), home(-33.9))
        val prefs = BackgroundPreferences(style = BackgroundStyle.Sky, followTimeOfDay = false)
        val mood = SkyMoodRules.resolve(prefs, states, hour = 23, month = 1)
        assertEquals(SkyMood(), mood)
    }

    @Test
    fun allSignalsFromHomeAssistant() {
        val states = listOf(sun(-20.0, rising = false), weather("weather.home", "rainy"), home(-33.9))
        val mood = SkyMoodRules.resolve(allOn, states, hour = 12, month = 1)
        assertEquals(SkyMood(SkyPhase.Night, SkyWeather.Rain, SkySeason.Summer), mood)
    }

    @Test
    fun missingSignalsFallBack() {
        val mood = SkyMoodRules.resolve(allOn, emptyList(), hour = 19, month = 7)
        assertEquals(SkyMood(SkyPhase.Dusk, SkyWeather.Clear, SkySeason.Summer), mood)
    }

    @Test
    fun chosenWeatherEntityWinsElseFirst() {
        val states = listOf(weather("weather.home", "sunny"), weather("weather.cabin", "pouring"))
        val cabin = SkyMoodRules.resolve(allOn.copy(weatherEntityId = "weather.cabin"), states, hour = 12, month = 4)
        val gone = SkyMoodRules.resolve(allOn.copy(weatherEntityId = "weather.gone"), states, hour = 12, month = 4)
        assertEquals(SkyWeather.Rain, cabin.weather)
        assertEquals(SkyWeather.Clear, gone.weather)
    }
}

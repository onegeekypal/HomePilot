package pl.onegeekypal.homepurser.background

import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive
import pl.onegeekypal.homepurser.homeassistant.dataModels.EntityState

enum class SkyPhase { Dawn, Day, Dusk, Night }

enum class SkyWeather { Clear, Overcast, Rain }

enum class SkySeason { Spring, Summer, Autumn, Winter }

/** What the sky currently reflects. Signals that are off resolve to Day, Clear and Spring. */
data class SkyMood(
    val phase: SkyPhase = SkyPhase.Day,
    val weather: SkyWeather = SkyWeather.Clear,
    val season: SkySeason = SkySeason.Spring,
)

/** Pure rules that turn Home Assistant states and the clock into a [SkyMood]. */
object SkyMoodRules {
    private const val TWILIGHT_DEGREES = 6.0

    /** Civil twilight bands from the sun's elevation in degrees. */
    fun phaseFromSun(
        elevation: Double,
        rising: Boolean,
    ): SkyPhase =
        when {
            elevation > TWILIGHT_DEGREES -> SkyPhase.Day
            elevation >= -TWILIGHT_DEGREES -> if (rising) SkyPhase.Dawn else SkyPhase.Dusk
            else -> SkyPhase.Night
        }

    /** Fallback when `sun.sun` is missing: fixed hours on the device clock. */
    fun phaseFromClock(hour: Int): SkyPhase =
        when (hour) {
            in 5..6 -> SkyPhase.Dawn
            in 7..17 -> SkyPhase.Day
            in 18..19 -> SkyPhase.Dusk
            else -> SkyPhase.Night
        }

    /** Maps a Home Assistant `weather.*` condition to a sky treatment. */
    fun weatherFromCondition(condition: String): SkyWeather =
        when (condition) {
            "cloudy", "fog", "snowy", "windy-variant", "exceptional" -> SkyWeather.Overcast
            "rainy", "pouring", "hail", "lightning", "lightning-rainy", "snowy-rainy" -> SkyWeather.Rain
            else -> SkyWeather.Clear
        }

    /** Meteorological seasons by month (1–12), flipped south of the equator. */
    fun season(
        month: Int,
        latitude: Double?,
    ): SkySeason {
        val north =
            when (month) {
                3, 4, 5 -> SkySeason.Spring
                6, 7, 8 -> SkySeason.Summer
                9, 10, 11 -> SkySeason.Autumn
                else -> SkySeason.Winter
            }
        if (latitude == null || latitude >= 0) return north
        return when (north) {
            SkySeason.Spring -> SkySeason.Autumn
            SkySeason.Summer -> SkySeason.Winter
            SkySeason.Autumn -> SkySeason.Spring
            SkySeason.Winter -> SkySeason.Summer
        }
    }

    /** The `weather.*` entities available to pick, in Home Assistant's order. */
    fun weatherEntities(states: List<EntityState>): List<EntityState> =
        states.filter { it.entityId.startsWith("weather.") }

    fun resolve(
        prefs: BackgroundPreferences,
        states: List<EntityState>,
        hour: Int,
        month: Int,
    ): SkyMood {
        val phase =
            if (!prefs.followTimeOfDay) {
                SkyPhase.Day
            } else {
                states.firstOrNull { it.entityId == "sun.sun" }?.let(::phaseFromSunState) ?: phaseFromClock(hour)
            }
        val weather =
            if (!prefs.followWeather) {
                SkyWeather.Clear
            } else {
                val all = weatherEntities(states)
                val chosen = all.firstOrNull { it.entityId == prefs.weatherEntityId } ?: all.firstOrNull()
                chosen?.let { weatherFromCondition(it.state) } ?: SkyWeather.Clear
            }
        val season =
            if (!prefs.followSeason) {
                SkySeason.Spring
            } else {
                val latitude = states.firstOrNull { it.entityId == "zone.home" }?.doubleAttribute("latitude")
                season(month, latitude)
            }
        return SkyMood(phase, weather, season)
    }

    private fun phaseFromSunState(sun: EntityState): SkyPhase? {
        val elevation = sun.doubleAttribute("elevation") ?: return null
        val rising = sun.attributes["rising"]?.jsonPrimitive?.contentOrNull == "true"
        return phaseFromSun(elevation, rising)
    }

    private fun EntityState.doubleAttribute(name: String): Double? =
        runCatching { attributes[name]?.jsonPrimitive?.doubleOrNull }.getOrNull()
}

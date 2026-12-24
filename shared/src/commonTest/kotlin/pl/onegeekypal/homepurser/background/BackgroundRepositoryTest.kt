package pl.onegeekypal.homepurser.background

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import pl.onegeekypal.homepurser.homeassistant.dataModels.EntityState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class BackgroundRepositoryTest {
    private fun weather(
        id: String,
        condition: String,
        name: String? = null,
    ) = EntityState(
        entityId = id,
        state = condition,
        attributes = JsonObject(name?.let { mapOf("friendly_name" to JsonPrimitive(it)) } ?: emptyMap()),
    )

    private fun repository(
        scope: CoroutineScope,
        states: Flow<List<EntityState>> = flowOf(emptyList()),
        load: suspend () -> BackgroundPreferences = { BackgroundPreferences() },
        saved: MutableList<BackgroundPreferences> = mutableListOf(),
        clock: LocalClock = LocalClock(hour = 12, month = 4),
    ) = BackgroundRepository(
        scope = scope,
        entityStates = states,
        loadPreferences = load,
        savePreferences = { saved += it },
        clockTicks = flowOf(clock),
    )

    private fun BackgroundRepository.skyWeather(): SkyWeather? = state.value.mood?.weather

    @Test
    fun plainIsTheDefaultWithItsFaintLight() =
        runTest(UnconfinedTestDispatcher()) {
            val repo = repository(backgroundScope)
            assertEquals(BackgroundStyle.Plain, repo.state.value.style)
            assertNull(repo.state.value.sky)
            assertNull(repo.state.value.mood)
            assertEquals(AbstractPalettes.plain, repo.state.value.palette)
        }

    @Test
    fun skyFollowsTheClockAndIsSaved() =
        runTest(UnconfinedTestDispatcher()) {
            val saved = mutableListOf<BackgroundPreferences>()
            val repo = repository(backgroundScope, saved = saved, clock = LocalClock(hour = 19, month = 4))

            repo.update { it.copy(style = BackgroundStyle.Sky) }

            val dusk = SkyMood(phase = SkyPhase.Dusk)
            assertEquals(dusk, repo.state.value.mood)
            assertEquals(SkyPalette.colors(dusk), repo.state.value.sky)
            assertEquals(AbstractPalettes.sky(SkyPalette.colors(dusk)), repo.state.value.palette)
            assertEquals(BackgroundStyle.Sky, saved.last().style)
        }

    @Test
    fun skyFollowsTheChosenWeatherEntityLive() =
        runTest(UnconfinedTestDispatcher()) {
            val states = MutableStateFlow(listOf(weather("weather.home", "sunny")))
            val repo = repository(backgroundScope, states = states)
            repo.update { it.copy(style = BackgroundStyle.Sky, followTimeOfDay = false, followWeather = true) }
            assertEquals(SkyWeather.Clear, repo.skyWeather())

            states.value = listOf(weather("weather.home", "pouring"))
            assertEquals(SkyWeather.Rain, repo.skyWeather())
        }

    @Test
    fun abstractStylesUseTheChosenPalette() =
        runTest(UnconfinedTestDispatcher()) {
            val repo = repository(backgroundScope)
            for (style in BackgroundStyle.entries.filter { it.isAbstract }) {
                repo.update { it.copy(style = style, palette = BackgroundPaletteName.Heather) }
                assertEquals(style, repo.state.value.style)
                assertEquals(AbstractPalettes.colors(BackgroundPaletteName.Heather), repo.state.value.palette)
                assertNull(repo.state.value.mood)
            }
            repo.update { it.copy(palette = BackgroundPaletteName.SeaGlass) }
            assertEquals(AbstractPalettes.colors(BackgroundPaletteName.SeaGlass), repo.state.value.palette)
        }

    @Test
    fun appearanceIsStoredWithoutChangingTheBackground() =
        runTest(UnconfinedTestDispatcher()) {
            val saved = mutableListOf<BackgroundPreferences>()
            val repo = repository(backgroundScope, saved = saved)
            repo.update { it.copy(appearance = AppAppearance.Dark) }
            assertEquals(AppAppearance.Dark, repo.preferences.value.appearance)
            assertEquals(AppAppearance.Dark, saved.last().appearance)
            assertEquals(BackgroundStyle.Plain, repo.state.value.style)
        }

    @Test
    fun weatherEntitiesListOnlyWeatherAndFallBackToTheId() =
        runTest(UnconfinedTestDispatcher()) {
            val states =
                flowOf(
                    listOf(
                        weather("weather.home", "sunny", name = "Home"),
                        weather("weather.cabin", "rainy"),
                        EntityState("light.kitchen", "on"),
                        EntityState("sun.sun", "above_horizon"),
                    ),
                )
            val repo = repository(backgroundScope, states = states)
            assertEquals(
                listOf(
                    WeatherEntityOption("weather.home", "Home"),
                    WeatherEntityOption("weather.cabin", "weather.cabin"),
                ),
                repo.weatherEntities.value,
            )
        }

    @Test
    fun loadedPreferencesApply() =
        runTest(UnconfinedTestDispatcher()) {
            val stored = BackgroundPreferences(style = BackgroundStyle.Sky, followTimeOfDay = false)
            val repo = repository(backgroundScope, load = { stored })
            assertEquals(stored, repo.preferences.value)
            assertEquals(SkyMood(), repo.state.value.mood)
        }

    @Test
    fun aChangeMadeWhileLoadingIsNotOverwritten() =
        runTest(UnconfinedTestDispatcher()) {
            val loading = CompletableDeferred<BackgroundPreferences>()
            val repo = repository(backgroundScope, load = { loading.await() })

            repo.update { it.copy(style = BackgroundStyle.Drift) }
            loading.complete(
                BackgroundPreferences(style = BackgroundStyle.Sky, palette = BackgroundPaletteName.Ocean),
            )

            assertEquals(BackgroundStyle.Drift, repo.preferences.value.style)
            assertEquals(BackgroundPaletteName.Ocean, repo.preferences.value.palette)
        }

    @Test
    fun anUnreadableStoreGivesTheDefaultsAndStillAcceptsChanges() =
        runTest(UnconfinedTestDispatcher()) {
            val repo =
                BackgroundRepository(
                    scope = backgroundScope,
                    entityStates = flowOf(emptyList()),
                    loadPreferences = { error("corrupt") },
                    savePreferences = { error("disk full") },
                    clockTicks = flowOf(LocalClock(hour = 12, month = 4)),
                )
            assertEquals(BackgroundPreferences(), repo.preferences.value)

            repo.update { it.copy(style = BackgroundStyle.Aurora) }

            assertEquals(BackgroundStyle.Aurora, repo.state.value.style)
        }
}

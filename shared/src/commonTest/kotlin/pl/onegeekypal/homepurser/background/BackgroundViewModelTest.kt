package pl.onegeekypal.homepurser.background

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import pl.onegeekypal.homepurser.homeassistant.dataModels.EntityState
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

@OptIn(ExperimentalCoroutinesApi::class)
class BackgroundViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun settersReachThePreferencesAndTheBackground() =
        runTest(dispatcher) {
            val saved = mutableListOf<BackgroundPreferences>()
            val repo =
                BackgroundRepository(
                    scope = backgroundScope,
                    entityStates = MutableStateFlow(listOf(EntityState("weather.cabin", "cloudy"))),
                    loadPreferences = { BackgroundPreferences() },
                    savePreferences = { saved += it },
                    clockTicks = flowOf(LocalClock(hour = 12, month = 4)),
                )
            val vm = BackgroundViewModel(repo)

            vm.setStyle(BackgroundStyle.Sky)
            vm.setFollowTimeOfDay(false)
            vm.setFollowWeather(true)
            vm.setFollowSeason(true)
            vm.setWeatherEntity("weather.cabin")
            vm.setPalette(BackgroundPaletteName.Twilight)
            vm.setAppearance(AppAppearance.Light)

            val expected =
                BackgroundPreferences(
                    style = BackgroundStyle.Sky,
                    followTimeOfDay = false,
                    followWeather = true,
                    followSeason = true,
                    weatherEntityId = "weather.cabin",
                    palette = BackgroundPaletteName.Twilight,
                    appearance = AppAppearance.Light,
                )
            val state = vm.state.value
            assertEquals(expected, state.preferences)
            assertEquals(expected, saved.last())
            assertEquals(SkyWeather.Overcast, state.background.mood?.weather)
            assertEquals(listOf(WeatherEntityOption("weather.cabin", "weather.cabin")), state.weatherEntities)
        }

    @Test
    fun mockShowsSkyAtDuskAndIgnoresSetters() {
        val vm = MockBackgroundViewModel()
        val before = vm.state.value
        assertEquals(BackgroundStyle.Sky, before.background.style)
        assertEquals(SkyPhase.Dusk, before.background.mood?.phase)
        assertNotNull(before.background.sky)

        vm.setStyle(BackgroundStyle.Drift)
        assertEquals(before, vm.state.value)
    }
}

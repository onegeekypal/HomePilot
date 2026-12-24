package pl.onegeekypal.homepurser.background

import com.rickclephas.kmp.nativecoroutines.NativeCoroutinesState
import com.rickclephas.kmp.observableviewmodel.ViewModel
import com.rickclephas.kmp.observableviewmodel.launch
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.koin.mp.KoinPlatform
import com.rickclephas.kmp.observableviewmodel.MutableStateFlow as KmpMutableStateFlow

/** Everything the background and its settings rows need. */
data class BackgroundUiState(
    val background: BackgroundState = BackgroundState(),
    val preferences: BackgroundPreferences = BackgroundPreferences(),
    val weatherEntities: List<WeatherEntityOption> = emptyList(),
)

/** Drives the app background and its settings in Profile. State is shared app-wide. */
open class BackgroundViewModel internal constructor(
    private val repository: BackgroundRepository?,
    initial: BackgroundUiState = BackgroundUiState(),
) : ViewModel() {
    constructor() : this(KoinPlatform.getKoin().get<BackgroundRepository>())

    private val _state = KmpMutableStateFlow(viewModelScope, initial)

    @NativeCoroutinesState
    open val state: StateFlow<BackgroundUiState> = _state.asStateFlow()

    init {
        repository?.let { repo ->
            viewModelScope.launch {
                repo.state.collect { value -> _state.update { it.copy(background = value) } }
            }
            viewModelScope.launch {
                repo.preferences.collect { value -> _state.update { it.copy(preferences = value) } }
            }
            viewModelScope.launch {
                repo.weatherEntities.collect { value -> _state.update { it.copy(weatherEntities = value) } }
            }
        }
    }

    fun setStyle(style: BackgroundStyle) = update { it.copy(style = style) }

    fun setFollowTimeOfDay(enabled: Boolean) = update { it.copy(followTimeOfDay = enabled) }

    fun setFollowWeather(enabled: Boolean) = update { it.copy(followWeather = enabled) }

    fun setFollowSeason(enabled: Boolean) = update { it.copy(followSeason = enabled) }

    fun setWeatherEntity(entityId: String) = update { it.copy(weatherEntityId = entityId) }

    fun setPalette(palette: BackgroundPaletteName) = update { it.copy(palette = palette) }

    fun setAppearance(appearance: AppAppearance) = update { it.copy(appearance = appearance) }

    private fun update(transform: (BackgroundPreferences) -> BackgroundPreferences) {
        repository?.update(transform)
    }
}

/** Preview ViewModel: Sky light at dusk, with no repository behind it. */
class MockBackgroundViewModel :
    BackgroundViewModel(
        repository = null,
        initial =
            SkyMood(phase = SkyPhase.Dusk).let { mood ->
                BackgroundUiState(
                    background =
                        SkyPalette.colors(mood).let { sky ->
                            BackgroundState(BackgroundStyle.Sky, mood, sky, AbstractPalettes.sky(sky))
                        },
                    preferences = BackgroundPreferences(style = BackgroundStyle.Sky),
                    weatherEntities = listOf(WeatherEntityOption("weather.home", "Home")),
                )
            },
    )

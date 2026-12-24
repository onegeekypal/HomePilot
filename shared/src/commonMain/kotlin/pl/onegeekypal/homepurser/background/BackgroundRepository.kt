package pl.onegeekypal.homepurser.background

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import pl.onegeekypal.homepurser.homeassistant.HomeAssistantRepository
import pl.onegeekypal.homepurser.homeassistant.dataModels.EntityState
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes

/**
 * What the app background draws right now: [style] moved by `AbstractScene` in [palette]'s
 * three colours. Sky light also reports its [mood] and [sky] colour.
 */
data class BackgroundState(
    val style: BackgroundStyle = BackgroundStyle.Plain,
    val mood: SkyMood? = null,
    val sky: BackgroundColor? = null,
    val palette: List<BackgroundColor> = AbstractPalettes.plain,
)

/** A `weather.*` entity the user can pick as the weather signal. */
data class WeatherEntityOption(
    val entityId: String,
    val name: String,
)

/**
 * App-wide owner of the background: preferences plus the live sky mood. One instance (Koin
 * single), so every screen's background and the settings rows share the same state.
 */
internal class BackgroundRepository(
    private val scope: CoroutineScope,
    entityStates: Flow<List<EntityState>>,
    private val loadPreferences: suspend () -> BackgroundPreferences = BackgroundPreferencesStore::load,
    private val savePreferences: suspend (BackgroundPreferences) -> Unit = BackgroundPreferencesStore::save,
    private val clockTicks: Flow<LocalClock> = localClockTicks(),
) {
    constructor(scope: CoroutineScope, repository: HomeAssistantRepository) :
        this(scope, repository.liveEntitySnapshot.map { it.states })

    private val writeMutex = Mutex()
    private val _preferences = MutableStateFlow(BackgroundPreferences())
    val preferences: StateFlow<BackgroundPreferences> = _preferences.asStateFlow()

    private val signalStates: Flow<List<EntityState>> =
        entityStates
            .map { states -> states.filter { it.isSignal() } }
            .distinctUntilChanged()

    val weatherEntities: StateFlow<List<WeatherEntityOption>> =
        signalStates
            .map { states -> SkyMoodRules.weatherEntities(states).map { it.toOption() } }
            .distinctUntilChanged()
            .stateIn(scope, SharingStarted.Eagerly, emptyList())

    val state: StateFlow<BackgroundState> =
        combine(_preferences, signalStates, clockTicks) { prefs, states, clock ->
            when (prefs.style) {
                BackgroundStyle.Plain -> {
                    BackgroundState()
                }

                BackgroundStyle.Sky -> {
                    val mood = SkyMoodRules.resolve(prefs, states, clock.hour, clock.month)
                    val sky = SkyPalette.colors(mood)
                    BackgroundState(BackgroundStyle.Sky, mood, sky, AbstractPalettes.sky(sky))
                }

                BackgroundStyle.Drift, BackgroundStyle.Aurora, BackgroundStyle.Horizon, BackgroundStyle.Tilt -> {
                    BackgroundState(prefs.style, palette = AbstractPalettes.colors(prefs.palette))
                }
            }
        }.distinctUntilChanged()
            .stateIn(scope, SharingStarted.Eagerly, BackgroundState())

    init {
        // Takes the lock before the constructor returns, so a change made while loading waits
        // for the stored settings and builds on them.
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            writeMutex.withLock { _preferences.value = loadOrDefault() }
        }
    }

    /** Applies [transform] and saves the result in the background. */
    fun update(transform: (BackgroundPreferences) -> BackgroundPreferences) {
        scope.launch {
            writeMutex.withLock {
                _preferences.update(transform)
                try {
                    savePreferences(_preferences.value)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // The choice still applies for this run; the next change saves again.
                }
            }
        }
    }

    /** An unreadable settings file must not stop the app from starting. */
    private suspend fun loadOrDefault(): BackgroundPreferences =
        try {
            loadPreferences()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            BackgroundPreferences()
        }

    private fun EntityState.isSignal(): Boolean =
        entityId == "sun.sun" || entityId == "zone.home" || entityId.startsWith("weather.")

    private fun EntityState.toOption(): WeatherEntityOption {
        val friendly = runCatching { attributes["friendly_name"]?.jsonPrimitive?.contentOrNull }.getOrNull()
        return WeatherEntityOption(entityId, friendly?.takeIf { it.isNotBlank() } ?: entityId)
    }
}

/** The local hour and month, re-read every few minutes so clock fallback and season stay current. */
internal data class LocalClock(
    val hour: Int,
    val month: Int,
)

private fun localClockTicks(): Flow<LocalClock> =
    flow {
        while (true) {
            val now = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
            emit(LocalClock(now.hour, now.month.number))
            delay(5.minutes)
        }
    }.distinctUntilChanged()

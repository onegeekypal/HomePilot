package pl.onegeekypal.homepurser.mainTabs.agenda

import com.rickclephas.kmp.nativecoroutines.NativeCoroutinesState
import com.rickclephas.kmp.observableviewmodel.ViewModel
import com.rickclephas.kmp.observableviewmodel.launch
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.rickclephas.kmp.observableviewmodel.MutableStateFlow as KmpMutableStateFlow

/**
 * Lightweight ViewModel for the Agenda settings section in the user profile screen.
 *
 * Reads from and writes to [AgendaPreferencesStore].  The live [AgendaViewModel] picks up
 * the new preferences automatically on its next cold start (app relaunch).
 *
 * ## View mode preference
 * - Call [setDefaultViewMode] with a [CalendarViewMode.name] string to fix the startup mode.
 * - Call [setPersistViewMode] to enable "Remember last" — [AgendaViewModel] will then
 *   write the last-used mode back to the store on every change.
 *
 * ## Show-todos preference
 * - Call [setDefaultShowTodos] to fix the startup toggle value.
 * - Call [setPersistShowTodos] to enable "Remember last".
 */
open class AgendaSettingsViewModel : ViewModel() {
    private val _preferences = KmpMutableStateFlow(viewModelScope, AgendaPreferences())

    @NativeCoroutinesState
    open val preferences: StateFlow<AgendaPreferences> = _preferences.asStateFlow()

    init {
        viewModelScope.launch {
            _preferences.value = AgendaPreferencesStore.load()
        }
    }

    // ── View mode ─────────────────────────────────────────────────────────────

    /**
     * Pins the startup view mode to [modeKey] (a [CalendarViewMode.name] string).
     * Clears the "persist" flag so the fixed default is always applied on launch.
     */
    fun setDefaultViewMode(modeKey: String) {
        viewModelScope.launch {
            AgendaPreferencesStore.update { it.copy(defaultViewModeKey = modeKey, persistViewMode = false) }
            _preferences.value = AgendaPreferencesStore.load()
        }
    }

    /**
     * Enables "Remember last" for the view mode.
     * [AgendaViewModel] will keep [AgendaPreferences.lastViewModeKey] up-to-date.
     */
    fun setPersistViewMode() {
        viewModelScope.launch {
            AgendaPreferencesStore.update { it.copy(persistViewMode = true) }
            _preferences.value = AgendaPreferencesStore.load()
        }
    }

    // ── Show todos ────────────────────────────────────────────────────────────

    /**
     * Pins the startup show-todos value to [value].
     * Clears the "persist" flag so the fixed default is always applied on launch.
     */
    fun setDefaultShowTodos(value: Boolean) {
        viewModelScope.launch {
            AgendaPreferencesStore.update { it.copy(defaultShowTodos = value, persistShowTodos = false) }
            _preferences.value = AgendaPreferencesStore.load()
        }
    }

    /**
     * Enables "Remember last" for the show-todos toggle.
     * [AgendaViewModel] will keep [AgendaPreferences.lastShowTodos] up-to-date.
     */
    fun setPersistShowTodos() {
        viewModelScope.launch {
            AgendaPreferencesStore.update { it.copy(persistShowTodos = true) }
            _preferences.value = AgendaPreferencesStore.load()
        }
    }
}

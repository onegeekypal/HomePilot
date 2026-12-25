package pl.onegeekypal.homepurser.mainTabs.agenda

import io.github.xxfast.kstore.KStore
import io.github.xxfast.kstore.file.storeOf
import kotlinx.io.files.Path
import pl.onegeekypal.homepurser.store.files

/**
 * Singleton KStore wrapper for [AgendaPreferences].
 *
 * Backed by `agenda_preferences.json` in the platform's documents directory.
 * Both [AgendaViewModel] and [AgendaSettingsViewModel] write through this object
 * so they share a consistent on-disk state.
 */
internal object AgendaPreferencesStore {
    private val store: KStore<AgendaPreferences>? =
        files?.let {
            storeOf(file = Path("$it/agenda_preferences.json"))
        }

    /** Returns the stored preferences, or the default instance if nothing has been saved yet. */
    suspend fun load(): AgendaPreferences = store?.get() ?: AgendaPreferences()

    /** Overwrites the stored preferences with [prefs]. */
    suspend fun save(prefs: AgendaPreferences) {
        store?.set(prefs)
    }

    /** Loads, applies [transform], and saves the result atomically. */
    suspend fun update(transform: (AgendaPreferences) -> AgendaPreferences) {
        save(transform(load()))
    }
}

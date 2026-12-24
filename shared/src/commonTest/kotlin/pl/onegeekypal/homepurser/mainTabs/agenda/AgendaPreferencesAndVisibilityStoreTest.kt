package pl.onegeekypal.homepurser.mainTabs.agenda

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import pl.onegeekypal.homepurser.store.FastTextFileStore
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class AgendaPreferencesAndVisibilityStoreTest {
    private val json = Json { ignoreUnknownKeys = true }

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        AgendaTestStorage.install()
    }

    @AfterTest
    fun tearDown() {
        AgendaTestStorage.restore()
        Dispatchers.resetMain()
    }

    // ── AgendaPreferences ────────────────────────────────────────────────────

    @Test
    fun effectiveValuesUseFixedDefaultsUnlessRememberLastIsOn() {
        val fixed =
            AgendaPreferences(
                defaultViewModeKey = "MONTH",
                lastViewModeKey = "YEAR",
                defaultShowTodos = false,
                lastShowTodos = true,
            )
        assertEquals("MONTH", fixed.effectiveViewModeKey)
        assertFalse(fixed.effectiveShowTodos)

        val remembered = fixed.copy(persistViewMode = true, persistShowTodos = true)
        assertEquals("YEAR", remembered.effectiveViewModeKey)
        assertTrue(remembered.effectiveShowTodos)

        assertEquals("SINGLE_DAY", AgendaPreferences().effectiveViewModeKey)
        assertTrue(AgendaPreferences().effectiveShowTodos)
    }

    @Test
    fun preferencesAreWrittenToDiskAndUpdatedInPlace() =
        runTest {
            val prefs = AgendaPreferences(defaultViewModeKey = "WEEK", persistShowTodos = true, lastShowTodos = false)
            AgendaPreferencesStore.save(prefs)
            assertEquals(prefs, AgendaPreferencesStore.load())
            assertEquals(prefs, preferencesOnDisk())

            AgendaPreferencesStore.update { it.copy(lastViewModeKey = "AGENDA") }
            val expected = prefs.copy(lastViewModeKey = "AGENDA")
            assertEquals(expected, AgendaPreferencesStore.load())
            assertEquals(expected, preferencesOnDisk())

            AgendaPreferencesStore.save(AgendaPreferences())
        }

    @Test
    fun settingsViewModelPinsDefaultsAndEnablesRememberLast() =
        runTest {
            AgendaPreferencesStore.save(AgendaPreferences(persistViewMode = true, persistShowTodos = true))
            val viewModel = AgendaSettingsViewModel()
            viewModel.preferences.awaitValue { it.persistViewMode && it.persistShowTodos }

            // Pinning a default turns "remember last" off.
            viewModel.setDefaultViewMode("MONTH")
            viewModel.preferences.awaitValue { it.defaultViewModeKey == "MONTH" && !it.persistViewMode }
            viewModel.setDefaultShowTodos(false)
            viewModel.preferences.awaitValue { !it.defaultShowTodos && !it.persistShowTodos }
            assertEquals(
                AgendaPreferences(defaultViewModeKey = "MONTH", defaultShowTodos = false),
                AgendaPreferencesStore.load(),
            )

            viewModel.setPersistViewMode()
            viewModel.preferences.awaitValue { it.persistViewMode }
            viewModel.setPersistShowTodos()
            val finalPrefs = viewModel.preferences.awaitValue { it.persistShowTodos }
            assertEquals(finalPrefs, AgendaPreferencesStore.load())
            assertEquals(finalPrefs, preferencesOnDisk())

            AgendaPreferencesStore.save(AgendaPreferences())
        }

    // ── AgendaVisibilityStore ────────────────────────────────────────────────

    @Test
    fun calendarEntitiesAreScopedToTheirConnectionWhileDeviceCalendarsAreShared() =
        runTest {
            AgendaVisibilityStore.save(null, emptySet())
            val a = uniqueConnectionId("a")
            val b = uniqueConnectionId("b")

            AgendaVisibilityStore.save(a, setOf("calendar.work", "ek-device-calendar"))

            assertEquals(setOf("calendar.work", "ek-device-calendar"), AgendaVisibilityStore.load(a))
            assertEquals(setOf("ek-device-calendar"), AgendaVisibilityStore.load(b))
            assertEquals(setOf("ek-device-calendar"), AgendaVisibilityStore.load(null))

            AgendaVisibilityStore.save(b, setOf("calendar.work"))
            // B's save replaces the device-wide set and leaves A's account-scoped choice alone.
            assertEquals(setOf("calendar.work"), AgendaVisibilityStore.load(a))
            assertEquals(setOf("calendar.work"), AgendaVisibilityStore.load(b))
            assertEquals(emptySet(), AgendaVisibilityStore.load(null))
        }

    @Test
    fun savingWithoutAConnectionNeverPersistsAccountCalendars() =
        runTest {
            AgendaVisibilityStore.save(null, emptySet())
            val a = uniqueConnectionId("a")
            AgendaVisibilityStore.save(a, setOf("calendar.work"))

            AgendaVisibilityStore.save(null, setOf("calendar.leaked", "ek-1"))

            assertEquals(setOf("ek-1"), AgendaVisibilityStore.load(null))
            assertEquals(setOf("calendar.work", "ek-1"), AgendaVisibilityStore.load(a))
            val onDisk = visibilityOnDisk()
            assertEquals(setOf("ek-1"), onDisk.device)
            assertEquals(setOf("calendar.work"), onDisk.connections[a])
            assertTrue(onDisk.connections.values.none { "calendar.leaked" in it })

            AgendaVisibilityStore.save(null, emptySet())
        }

    private fun fileText(name: String): String = checkNotNull(FastTextFileStore.readText(AgendaTestStorage.path(name)))

    private fun preferencesOnDisk(): AgendaPreferences = json.decodeFromString(fileText("agenda_preferences.json"))

    private fun visibilityOnDisk(): AgendaVisibilityDocument = json.decodeFromString(fileText("agenda_visibility.json"))
}

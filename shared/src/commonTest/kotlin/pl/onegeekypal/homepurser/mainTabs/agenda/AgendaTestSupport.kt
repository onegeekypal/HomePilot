package pl.onegeekypal.homepurser.mainTabs.agenda

import com.rickclephas.kmp.observableviewmodel.ViewModel
import com.rickclephas.kmp.observableviewmodel.coroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.files.SystemTemporaryDirectory
import pl.onegeekypal.homepurser.store.cache
import pl.onegeekypal.homepurser.store.files
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds

/**
 * Points the global `files`/`cache` roots at one temporary directory per test process.
 *
 * The agenda stores are process-wide singletons: [AgendaPreferencesStore] and
 * [AgendaVisibilityStore] bind their KStore file the first time they are touched, so every
 * agenda test must call [install] before using them, and tests must use unique connection IDs
 * (see [uniqueConnectionId]) or reset the device-wide state they depend on.
 */
internal object AgendaTestStorage {
    val root: Path by lazy {
        val dir = Path(SystemTemporaryDirectory, "homepurser-agenda-test-${Random.nextLong().toULong().toString(16)}")
        SystemFileSystem.createDirectories(dir)
        dir
    }

    private var previousFiles: Path? = null
    private var previousCache: Path? = null

    fun install() {
        previousFiles = files
        previousCache = cache
        files = root
        cache = root
    }

    fun restore() {
        files = previousFiles
        cache = previousCache
    }

    fun path(name: String): String = "$root/$name"
}

internal fun uniqueConnectionId(prefix: String = "conn"): String =
    "${prefix}_${Random.nextLong().toULong().toString(16)}"

private val REAL_TIME_TIMEOUT = 5.seconds

/**
 * KStore performs IO on its own dispatcher, so ViewModel state can change off the test
 * scheduler. Wait in real time (on [Dispatchers.Default]) rather than virtual time, which
 * would fire `withTimeout` immediately while the test scheduler is idle.
 */
internal suspend fun <T> StateFlow<T>.awaitValue(predicate: (T) -> Boolean): T =
    withContext(Dispatchers.Default) { withTimeout(REAL_TIME_TIMEOUT) { first(predicate) } }

/**
 * Waits until every coroutine the ViewModel launched has finished.
 *
 * Call it before the test resets `Dispatchers.Main`. KStore releases its lock only after
 * resuming on the caller's dispatcher, so a store call still in flight when Main is reset
 * can never resume, and the lock (shared by these process-wide stores) stays held for every
 * later test.
 */
internal suspend fun ViewModel.awaitIdle() =
    withContext(Dispatchers.Default) {
        withTimeout(REAL_TIME_TIMEOUT) {
            val scope = viewModelScope.coroutineScope.coroutineContext.job
            while (true) {
                // Not isActive: a cancelled job (a superseded fetch) is inactive while it is
                // still inside a store call, and must finish too.
                val active = scope.children.filterNot { it.isCompleted }.toList()
                if (active.isEmpty()) break
                active.joinAll()
            }
        }
    }

internal suspend fun eventually(condition: suspend () -> Boolean) =
    withContext(Dispatchers.Default) {
        withTimeout(REAL_TIME_TIMEOUT) {
            while (!condition()) delay(10)
        }
    }

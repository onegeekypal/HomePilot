package pl.onegeekypal.homepurser.dashboard

import io.github.xxfast.kstore.KStore
import io.github.xxfast.kstore.file.storeOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.io.files.Path
import pl.onegeekypal.homepurser.connection.ConnectionId
import pl.onegeekypal.homepurser.store.files

/**
 * Persists [HomeLayoutDocument]: the user's arrangement of Home, Room, Category and custom pages.
 *
 * Current-format only (`docs/CURRENT_FORMAT_POLICY.md`): an unreadable or other-version file is
 * left untouched, writes are blocked, and [reset] is the explicit way out.
 */
internal class HomeLayoutRepository(
    private val scope: CoroutineScope,
    private val store: KStore<HomeLayoutDocument>? =
        files?.let { storeOf(file = Path("$it/home_layout.json")) },
) {
    private val mutex = Mutex()
    private val initialized = CompletableDeferred<Unit>()
    private val _document = MutableStateFlow(HomeLayoutDocument())
    val document: StateFlow<HomeLayoutDocument> = _document.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    init {
        scope.launch {
            try {
                store?.get()?.let { stored ->
                    if (stored.schemaVersion == HOME_LAYOUT_SCHEMA_VERSION) {
                        _document.value = stored
                    } else {
                        _error.value = UNSUPPORTED
                    }
                }
            } catch (error: CancellationException) {
                initialized.cancel(error)
                throw error
            } catch (_: Exception) {
                _error.value = UNSUPPORTED
            } finally {
                initialized.complete(Unit)
            }
        }
    }

    fun layout(connectionId: ConnectionId): HomeLayout = _document.value.connections[connectionId.value] ?: HomeLayout()

    /** Replaces one connection's layout. Ignored while the stored file is unsupported. */
    suspend fun save(
        connectionId: ConnectionId,
        layout: HomeLayout,
    ) {
        initialized.await()
        mutex.withLock {
            check(_error.value == null) { _error.value ?: UNSUPPORTED }
            val next = _document.value.copy(connections = _document.value.connections + (connectionId.value to layout))
            store?.set(next)
            _document.value = next
        }
    }

    /** Explicit, user-requested reset of every saved page layout. Devices and Home Assistant are unaffected. */
    suspend fun reset() {
        initialized.await()
        mutex.withLock {
            val empty = HomeLayoutDocument()
            store?.set(empty)
            _document.value = empty
            _error.value = null
        }
    }

    companion object {
        const val UNSUPPORTED =
            "Saved page layouts use an unsupported format and were left unchanged. Reset page layouts to continue."
    }
}

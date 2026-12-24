package pl.onegeekypal.homepurser.mainTabs.agenda

import io.github.xxfast.kstore.KStore
import io.github.xxfast.kstore.file.storeOf
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.io.files.Path
import kotlinx.serialization.Serializable
import pl.onegeekypal.homepurser.store.files

@Serializable
internal data class AgendaVisibilityDocument(
    val device: Set<String> = emptySet(),
    val connections: Map<String, Set<String>> = emptyMap(),
)

/** HA entity identifiers are private to an account; EventKit choices remain device-global. */
internal object AgendaVisibilityStore {
    private val mutex = Mutex()
    private val store: KStore<AgendaVisibilityDocument>? by lazy {
        files?.let { storeOf(file = Path("$it/agenda_visibility.json")) }
    }

    private suspend fun document(): AgendaVisibilityDocument = store?.get() ?: AgendaVisibilityDocument()

    suspend fun load(connectionId: String?): Set<String> =
        mutex.withLock {
            val document = document()
            document.device + document.connections[connectionId].orEmpty()
        }

    suspend fun save(
        connectionId: String?,
        hidden: Set<String>,
    ) = mutex.withLock {
        val document = document()
        val scoped =
            if (connectionId == null) {
                document.connections
            } else {
                document.connections + (connectionId to hidden.filter { it.startsWith("calendar.") }.toSet())
            }
        store?.set(
            document.copy(device = hidden.filterNot { it.startsWith("calendar.") }.toSet(), connections = scoped),
        )
    }
}

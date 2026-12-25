package pl.onegeekypal.homepurser.connection

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import pl.onegeekypal.homepurser.homeassistant.dataModels.CurrentUser
import pl.onegeekypal.homepurser.homeassistant.dataModels.PersonState
import pl.onegeekypal.homepurser.mainTabs.agenda.AgendaCache
import pl.onegeekypal.homepurser.mainTabs.agenda.AgendaCacheStore
import pl.onegeekypal.homepurser.mainTabs.agenda.CachedAgendaWindow
import pl.onegeekypal.homepurser.profile.CachedProfile
import pl.onegeekypal.homepurser.profile.ProfileCache

@Serializable
private data class PendingCacheCleanup(
    val schemaVersion: Int,
    val connectionIds: List<String>,
)

/**
 * Sole production authority for profile/agenda content caches. The durable intent
 * is independent of catalog membership. Callers acquire the active-owner guard
 * before reading/writing; this mutex then serializes physical IO with deletion.
 */
internal class ConnectionPrivateCaches(
    private val files: ConnectionFiles,
    private val profile: ProfileCache,
    private val readAgenda: suspend (String) -> AgendaCache = { AgendaCacheStore.load(it) },
    private val writeAgenda: suspend (CachedAgendaWindow) -> Unit = { AgendaCacheStore.saveWindow(it) },
    private val deleteAgenda: suspend (String) -> Unit = { AgendaCacheStore.clearConnection(it) },
) {
    private val mutex = Mutex()
    private val json = Json { encodeDefaults = true }
    private val intentName = "connections/cache-cleanup.json"
    private var initialized = false
    private var pendingIds = emptySet<String>()
    private val _cleanupPending = MutableStateFlow(false)
    val cleanupPending = _cleanupPending.asStateFlow()

    private fun validId(id: String): Boolean = id.matches(Regex("[A-Za-z0-9_-]{1,256}"))

    private fun readIntent(): Set<String> {
        val text = files.read(intentName) ?: return emptySet()
        val intent = json.decodeFromString<PendingCacheCleanup>(text)
        check(intent.schemaVersion == 1 && intent.connectionIds.all(::validId)) { "Invalid cache cleanup intent" }
        check(intent.connectionIds.distinct().size == intent.connectionIds.size) { "Invalid cache cleanup targets" }
        return intent.connectionIds.toSet()
    }

    private fun initialize() {
        if (initialized) return
        try {
            pendingIds = readIntent()
            initialized = true
            _cleanupPending.value = pendingIds.isNotEmpty()
        } catch (failure: Exception) {
            _cleanupPending.value = true
            throw failure
        }
    }

    private fun persist(ids: Set<String>) {
        files.writeAtomic(intentName, json.encodeToString(PendingCacheCleanup(1, ids.sorted())))
        check(readIntent() == ids) { "Cache cleanup intent could not be verified" }
    }

    private suspend fun <T> access(block: suspend () -> T): T =
        withContext(Dispatchers.IO) { mutex.withLock { block() } }

    private fun available(id: String): Boolean {
        require(validId(id))
        return try {
            initialize()
            id !in pendingIds
        } catch (_: Exception) {
            false
        }
    }

    /** Must succeed BEFORE the catalog/grant is removed. An uncertain write fails closed. */
    suspend fun prepareCleanup(id: String) =
        withContext(NonCancellable) {
            access {
                require(validId(id))
                initialize()
                pendingIds = pendingIds + id
                _cleanupPending.value = true
                persist(pendingIds)
            }
        }

    /** IDs come from the intent, including connections no longer present in the catalog. */
    suspend fun retryPending(): Boolean =
        withContext(NonCancellable) {
            access {
                try {
                    initialize()
                    if (pendingIds.isEmpty()) return@access false
                    // A previous prepare may have failed before its in-memory intent became durable.
                    persist(pendingIds)
                } catch (_: Exception) {
                    _cleanupPending.value = true
                    return@access true
                }
                for (id in pendingIds.toList()) {
                    var deleted = true
                    try {
                        profile.clear(id)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        deleted = false
                    }
                    try {
                        deleteAgenda(id)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        deleted = false
                    }
                    if (deleted) {
                        val remaining = pendingIds - id
                        try {
                            persist(remaining)
                            pendingIds = remaining
                        } catch (_: Exception) {
                            // Physical deletion is not the acknowledgement of the durable intent.
                        }
                    }
                }
                _cleanupPending.value = pendingIds.isNotEmpty()
                _cleanupPending.value
            }
        }

    suspend fun loadProfile(id: String): CachedProfile? =
        access {
            if (!available(id)) return@access null
            try {
                profile.load(id)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
        }

    suspend fun saveProfile(
        id: String,
        user: CurrentUser,
        person: PersonState?,
    ) = access { if (available(id)) profile.save(id, user, person) }

    suspend fun loadAgenda(id: String): AgendaCache =
        access {
            if (!available(id)) return@access AgendaCache()
            try {
                readAgenda(id)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                AgendaCache()
            }
        }

    suspend fun saveAgenda(window: CachedAgendaWindow) =
        access { if (available(window.connectionId)) writeAgenda(window) }
}

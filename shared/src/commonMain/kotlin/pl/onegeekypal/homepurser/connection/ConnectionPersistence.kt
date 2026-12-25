package pl.onegeekypal.homepurser.connection

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import pl.onegeekypal.homepurser.store.SecretStore

/** Storage failures are never interpreted as an empty catalog. */
internal class ConnectionStorageException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

/** The catalog write may have succeeded. Never revoke the candidate on this outcome. */
internal class ConnectionCommitUncertain :
    Exception("Credential save could not be confirmed; reconnect after storage becomes available")

internal interface ConnectionFiles {
    fun read(name: String): String?

    fun writeAtomic(
        name: String,
        value: String,
    )

    fun delete(name: String)
}

internal interface ConnectionSecrets {
    fun put(
        key: String,
        value: String,
    ): Boolean

    fun read(key: String): String?

    fun delete(key: String): Boolean
}

internal class VaultConnectionSecrets(
    private val store: SecretStore,
) : ConnectionSecrets {
    override fun put(
        key: String,
        value: String,
    ): Boolean = store.putString(key, value)

    override fun read(key: String): String? = store.getString(key)

    override fun delete(key: String): Boolean = store.remove(key)
}

internal class ConnectionCredentialStore(
    private val secrets: ConnectionSecrets,
) {
    private val json = Json { encodeDefaults = true }

    private fun key(
        id: ConnectionId,
        ref: GrantReference,
    ): String {
        require(id.value.matches(Regex("[A-Za-z0-9_-]+")) && ref.epoch.matches(Regex("[A-Za-z0-9_-]+")))
        require(ref.revision >= 0)
        return "connection_grant_${id.value.length}_${id.value}_${ref.epoch.length}_${ref.epoch}_${ref.revision}"
    }

    fun write(grant: ConnectionGrant) {
        val key = key(grant.connectionId, GrantReference(grant.epoch, grant.revision))
        val encoded = json.encodeToString(grant)
        if (secrets.read(key) != null) throw ConnectionStorageException("Secret revision already exists")
        if (!secrets.put(key, encoded) || secrets.read(key) != encoded) {
            throw ConnectionStorageException("Secret write or readback failed")
        }
    }

    fun exists(
        id: ConnectionId,
        ref: GrantReference,
    ): Boolean = secrets.read(key(id, ref)) != null

    fun read(
        id: ConnectionId,
        ref: GrantReference,
    ): ConnectionGrant? {
        val encoded = secrets.read(key(id, ref)) ?: return null
        val grant =
            try {
                json.decodeFromString<ConnectionGrant>(encoded)
            } catch (e: Exception) {
                throw ConnectionStorageException("Invalid secret envelope", e)
            }
        if (grant.connectionId != id || grant.epoch != ref.epoch || grant.revision != ref.revision) {
            throw ConnectionStorageException("Secret envelope owner mismatch")
        }
        return grant
    }

    fun delete(
        id: ConnectionId,
        ref: GrantReference,
    ) {
        val key = key(id, ref)
        if (!secrets.delete(key) || secrets.read(key) != null) {
            throw ConnectionStorageException("Secret deletion failed")
        }
    }
}

@Serializable
private data class GrantPointer(
    val id: ConnectionId,
    val ref: GrantReference,
)

@Serializable
private data class MutationJournal(
    val oldRevision: Long,
    val newRevision: Long,
    val newSecret: GrantPointer? = null,
    val oldSecret: GrantPointer? = null,
)

internal data class CatalogCommitResult(
    val cleanupPending: Boolean,
)

/** Single mutation authority. A retained journal is also a deletion tombstone. */
internal class ConnectionStore(
    private val files: ConnectionFiles,
    private val credentials: ConnectionCredentialStore,
) {
    private val mutex = Mutex()
    private val json = Json { encodeDefaults = true }
    private val catalogName = "connections/catalog.json"
    private val journalName = "connections/journal.json"
    private val _cleanupPending = MutableStateFlow(false)
    val cleanupPending = _cleanupPending.asStateFlow()

    private suspend fun <T> access(block: () -> T): T =
        withContext(Dispatchers.IO) {
            mutex.withLock { block() }
        }

    private inline fun <reified T> decode(text: String): T =
        try {
            json.decodeFromString<T>(text)
        } catch (e: Exception) {
            throw ConnectionStorageException("Invalid connection storage", e)
        }

    private fun readCatalog(): ConnectionCatalog {
        val catalog =
            files.read(catalogName)?.let { text ->
                val version =
                    try {
                        json.parseToJsonElement(text).jsonObject["schemaVersion"]?.jsonPrimitive
                    } catch (e: Exception) {
                        throw ConnectionStorageException("Invalid connection catalog; existing data was not changed", e)
                    }
                if (version == null || version.isString || version.intOrNull != 1) {
                    throw ConnectionStorageException(
                        "Unsupported connection format; explicitly reset development connection data to continue",
                    )
                }
                decode<ConnectionCatalog>(text)
            } ?: ConnectionCatalog()
        if (catalog.schemaVersion != 1 ||
            catalog.revision < 0
        ) {
            throw ConnectionStorageException("Unsupported catalog version")
        }
        validate(catalog)
        return catalog
    }

    private fun validate(catalog: ConnectionCatalog) {
        val ids = catalog.connections.map { it.id }
        if (ids.distinct().size != ids.size ||
            (catalog.selectedConnectionId != null && catalog.selectedConnectionId !in ids)
        ) {
            throw ConnectionStorageException("Invalid catalog selection")
        }
        catalog.connections.forEach { connection ->
            val routeIds = connection.routes.map { it.id }
            if (routeIds.distinct().size != routeIds.size ||
                (connection.selectedRouteId != null && connection.selectedRouteId !in routeIds)
            ) {
                throw ConnectionStorageException("Invalid route selection")
            }
        }
    }

    private fun recover(): Pair<ConnectionCatalog, Boolean> {
        val catalog = readCatalog()
        val journal =
            files.read(journalName)?.let { decode<MutationJournal>(it) } ?: run {
                _cleanupPending.value = false
                return catalog to false
            }
        _cleanupPending.value = true
        val cleanup =
            when (catalog.revision) {
                journal.oldRevision -> journal.newSecret
                journal.newRevision -> journal.oldSecret
                else -> throw ConnectionStorageException("Journal does not match catalog")
            }
        try {
            cleanup?.let { credentials.delete(it.id, it.ref) }
            files.delete(journalName)
        } catch (_: Exception) {
            // Both committed and rolled-back transactions keep their deletion tombstone.
            return catalog to true
        }
        _cleanupPending.value = false
        return catalog to false
    }

    suspend fun load(): ConnectionCatalog = access { recover().first }

    suspend fun retryCleanup(): Boolean = access { recover().second }

    suspend fun readGrant(id: ConnectionId): ConnectionGrant? =
        access {
            val record = recover().first.connections.firstOrNull { it.id == id } ?: return@access null
            record.grant?.let {
                credentials.read(
                    id,
                    it,
                ) ?: throw ConnectionStorageException("Missing secret revision")
            }
        }

    /** The caller supplies the previous revision and complete next catalog for CAS. */
    suspend fun commit(
        expectedRevision: Long,
        next: ConnectionCatalog,
        grant: ConnectionGrant? = null,
    ) = access {
        val (old, cleanupPending) = recover()
        if (cleanupPending) throw ConnectionStorageException("Previous secret cleanup is pending")
        if (old.revision != expectedRevision || next.revision != expectedRevision + 1 || next.schemaVersion != 1) {
            throw ConnectionStorageException("Catalog revision conflict")
        }
        validate(next)
        val changed =
            (old.connections.map { it.id } + next.connections.map { it.id }).distinct().filter { id ->
                old.connections.firstOrNull { it.id == id }?.grant !=
                    next.connections.firstOrNull { it.id == id }?.grant
            }
        if (changed.size > 1) throw ConnectionStorageException("Only one grant mutation per transaction")
        val id = changed.singleOrNull()
        val oldRef = id?.let { target -> old.connections.firstOrNull { it.id == target }?.grant }
        val newRef = id?.let { target -> next.connections.firstOrNull { it.id == target }?.grant }
        if ((grant != null) != (newRef != null) ||
            (
                grant != null &&
                    (grant.connectionId != id || grant.epoch != newRef?.epoch || grant.revision != newRef.revision)
            )
        ) {
            throw ConnectionStorageException("Grant reference mismatch")
        }
        if (id != null && newRef != null && credentials.exists(id, newRef)) {
            throw ConnectionStorageException("Secret revision already exists")
        }
        val journal =
            MutationJournal(
                oldRevision = old.revision,
                newRevision = next.revision,
                newSecret = if (id != null && newRef != null) GrantPointer(id, newRef) else null,
                oldSecret = if (id != null && oldRef != null) GrantPointer(id, oldRef) else null,
            )
        files.writeAtomic(journalName, json.encodeToString(journal))
        if (grant != null) credentials.write(grant)
        try {
            files.writeAtomic(catalogName, json.encodeToString(next))
        } catch (failure: Exception) {
            val actual =
                try {
                    readCatalog()
                } catch (_: Exception) {
                    throw ConnectionCommitUncertain()
                }
            if (actual != next) throw failure
        }
        // Ownership transferred at catalog replacement, even if cleanup/readback fails.
        val pending =
            try {
                recover().second
            } catch (_: Exception) {
                _cleanupPending.value = true
                true
            }
        CatalogCommitResult(cleanupPending = pending)
    }
}

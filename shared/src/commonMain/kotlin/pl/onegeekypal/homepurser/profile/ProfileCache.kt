package pl.onegeekypal.homepurser.profile

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import pl.onegeekypal.homepurser.homeassistant.dataModels.CurrentUser
import pl.onegeekypal.homepurser.homeassistant.dataModels.PersonState
import pl.onegeekypal.homepurser.store.FastTextFileStore
import pl.onegeekypal.homepurser.store.cache
import pl.onegeekypal.homepurser.store.currentEpochMs
import pl.onegeekypal.homepurser.store.files

/** 15 minutes in milliseconds. */
private const val CACHE_TTL_MS = 15 * 60 * 1_000L

/**
 * Snapshot of the user profile persisted to disk.
 *
 * [cachedAtEpochMs] is the wall-clock time (milliseconds since epoch) at which this
 * snapshot was written. Used to enforce the [CACHE_TTL_MS] freshness window.
 */
@Serializable
data class CachedProfile(
    val currentUser: CurrentUser,
    val personState: PersonState?,
    val cachedAtEpochMs: Long,
) {
    internal fun isExpired(): Boolean = currentEpochMs() - cachedAtEpochMs > CACHE_TTL_MS
}

/**
 * Lightweight JSON-backed profile cache.
 *
 * Persists [CachedProfile] per connection. Ambiguous legacy profile caches are not imported.
 *
 * Call [save] after a successful network fetch, [load] on cold start to pre-populate
 * the UI instantly, [isExpired] to decide whether a background refresh is needed,
 * and [clear] on logout so stale data is never shown to a subsequent user.
 */
class ProfileCache internal constructor(
    private val root: () -> String?,
    private val readText: (String) -> String?,
    private val writeText: (String, String) -> Unit,
    private val deleteFile: (String) -> Unit,
) {
    constructor() : this(
        root = { (cache ?: files)?.toString() },
        readText = FastTextFileStore::readText,
        writeText = FastTextFileStore::writeText,
        deleteFile = FastTextFileStore::delete,
    )

    private val json =
        Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

    private fun path(connectionId: String): String? {
        require(connectionId.matches(Regex("[A-Za-z0-9_-]+")))
        val directory = root() ?: return null
        return "$directory/profile_cache_$connectionId.json"
    }

    /** Returns the cached profile if one exists on disk, regardless of freshness. */
    internal suspend fun load(connectionId: String): CachedProfile? {
        val primaryText = path(connectionId)?.let(readText)
        if (primaryText != null) {
            return runCatching { json.decodeFromString<CachedProfile>(primaryText) }.getOrNull()
        }

        return null
    }

    /**
     * Returns `true` when no cache entry exists **or** the entry is older than 15 minutes,
     * meaning a network refresh is required.
     */
    internal suspend fun isExpired(connectionId: String): Boolean = isExpired(load(connectionId))

    /**
     * Overload that accepts an already-loaded [cached] value to avoid a redundant disk read.
     * Pass `null` when no entry was found — this also returns `true`.
     */
    fun isExpired(cached: CachedProfile?): Boolean = cached?.isExpired() ?: true

    /** Persists a fresh profile snapshot stamped with the current time. */
    internal suspend fun save(
        connectionId: String,
        currentUser: CurrentUser,
        personState: PersonState?,
    ) {
        path(connectionId)?.let {
            writeText(
                it,
                json.encodeToString(
                    CachedProfile(
                        currentUser = currentUser,
                        personState = personState,
                        cachedAtEpochMs = currentEpochMs(),
                    ),
                ),
            )
        }
    }

    /**
     * Removes the cached entry from disk.
     * Must be called on logout so the next session starts clean.
     */
    internal suspend fun clear(connectionId: String) {
        val target = checkNotNull(path(connectionId)) { "Cache storage is unavailable" }
        deleteFile(target)
        check(readText(target) == null) { "Profile cache deletion could not be verified" }
    }
}

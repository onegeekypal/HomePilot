package pl.onegeekypal.homepilot.profile

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import pl.onegeekypal.homepilot.homeassistant.dataModels.CurrentUser
import pl.onegeekypal.homepilot.homeassistant.dataModels.PersonState
import pl.onegeekypal.homepilot.store.FastTextFileStore
import pl.onegeekypal.homepilot.store.cache
import pl.onegeekypal.homepilot.store.currentEpochMs
import pl.onegeekypal.homepilot.store.files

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
)

/**
 * Lightweight JSON-backed profile cache.
 *
 * Persists [CachedProfile] to `<cache>/profile_cache.json`, with a one-time
 * fallback read from the old Documents location.
 *
 * Call [save] after a successful network fetch, [load] on cold start to pre-populate
 * the UI instantly, [isExpired] to decide whether a background refresh is needed,
 * and [clear] on logout so stale data is never shown to a subsequent user.
 */
class ProfileCache {
    private val json =
        Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

    private val primaryPath: String?
        get() = cache?.let { "$it/profile_cache.json" } ?: files?.let { "$it/profile_cache.json" }

    private val legacyPath: String?
        get() = files?.let { "$it/profile_cache.json" }

    /** Returns the cached profile if one exists on disk, regardless of freshness. */
    internal suspend fun load(): CachedProfile? {
        val primary = primaryPath
        val primaryText = primary?.let { FastTextFileStore.readText(it) }
        if (primaryText != null) {
            return runCatching { json.decodeFromString<CachedProfile>(primaryText) }.getOrNull()
        }

        val legacy = legacyPath
        val legacyText = legacy?.takeIf { it != primary }?.let { FastTextFileStore.readText(it) }
        if (legacyText != null) {
            val cached = runCatching { json.decodeFromString<CachedProfile>(legacyText) }.getOrNull()
            if (cached != null) {
                primary?.let { FastTextFileStore.writeText(it, json.encodeToString(cached)) }
            }
            return cached
        }

        return null
    }

    /**
     * Returns `true` when no cache entry exists **or** the entry is older than 15 minutes,
     * meaning a network refresh is required.
     */
    internal suspend fun isExpired(): Boolean = isExpired(load())

    /**
     * Overload that accepts an already-loaded [cached] value to avoid a redundant disk read.
     * Pass `null` when no entry was found — this also returns `true`.
     */
    fun isExpired(cached: CachedProfile?): Boolean {
        cached ?: return true
        val ageMs = currentEpochMs() - cached.cachedAtEpochMs
        return ageMs > CACHE_TTL_MS
    }

    /** Persists a fresh profile snapshot stamped with the current time. */
    internal suspend fun save(
        currentUser: CurrentUser,
        personState: PersonState?,
    ) {
        primaryPath?.let {
            FastTextFileStore.writeText(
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
    internal suspend fun clear() {
        primaryPath?.let { FastTextFileStore.delete(it) }
        legacyPath?.takeIf { it != primaryPath }?.let { FastTextFileStore.delete(it) }
    }
}

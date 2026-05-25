package pl.onegeekypal.homepilot.profile

import io.github.xxfast.kstore.KStore
import io.github.xxfast.kstore.file.storeOf
import kotlinx.io.files.Path
import kotlinx.serialization.Serializable
import pl.onegeekypal.homepilot.homeassistant.dataModels.CurrentUser
import pl.onegeekypal.homepilot.homeassistant.dataModels.PersonState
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
 * KStore-backed profile cache.
 *
 * Persists [CachedProfile] to `<documents>/profile_cache.json` using the same
 * pattern as [pl.onegeekypal.homepilot.mainTabs.home.HomeFavouritesHandler].
 *
 * Call [save] after a successful network fetch, [load] on cold start to pre-populate
 * the UI instantly, [isExpired] to decide whether a background refresh is needed,
 * and [clear] on logout so stale data is never shown to a subsequent user.
 */
class ProfileCache {
    private val store: KStore<CachedProfile>? =
        files?.let {
            storeOf(file = Path("$it/profile_cache.json"))
        }

    /** Returns the cached profile if one exists on disk, regardless of freshness. */
    internal suspend fun load(): CachedProfile? = store?.get()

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
        store?.set(
            CachedProfile(
                currentUser = currentUser,
                personState = personState,
                cachedAtEpochMs = currentEpochMs(),
            ),
        )
    }

    /**
     * Removes the cached entry from disk.
     * Must be called on logout so the next session starts clean.
     */
    internal suspend fun clear() {
        store?.delete()
    }
}

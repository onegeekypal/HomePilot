package pl.onegeekypal.homepilot.profile

import com.rickclephas.kmp.nativecoroutines.NativeCoroutines
import com.rickclephas.kmp.nativecoroutines.NativeCoroutinesState
import com.rickclephas.kmp.observableviewmodel.ViewModel
import com.rickclephas.kmp.observableviewmodel.launch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.mp.KoinPlatform
import pl.onegeekypal.homepilot.Logger
import pl.onegeekypal.homepilot.homeassistant.HomeAssistantRepository
import pl.onegeekypal.homepilot.homeassistant.dataModels.CurrentUser
import pl.onegeekypal.homepilot.homeassistant.dataModels.PersonState
import com.rickclephas.kmp.observableviewmodel.MutableStateFlow as KmpMutableStateFlow

private const val PROFILE_REFRESH_TIMEOUT_MS = 5_000L

/**
 * Shared ViewModel for the user profile sheet.
 *
 * Fetches the currently authenticated Home Assistant user via the `auth/current_user`
 * WebSocket command and, if a linked `person.*` entity exists, resolves presence and
 * avatar data from the entity state list.
 *
 * ### Caching strategy (stale-while-revalidate)
 * On [loadProfile]:
 * 1. A cached [CachedProfile] is read from disk and immediately emitted to the UI
 *    (zero-latency population of the profile sheet and toolbar avatar).
 * 2. A background network fetch always runs when the cache is expired (> 15 min old)
 *    or when no cache exists.
 * 3. On a successful fetch the UI state is updated and the cache is overwritten.
 * 4. The loading indicator is only shown when there is **no** cached data to display.
 *
 * The cache is invalidated (cleared from disk) inside [clearProfile], which must be
 * called on logout to prevent stale data appearing for a subsequent user.
 */
open class ProfileViewModel internal constructor(
    private val repository: HomeAssistantRepository,
    private val profileCache: ProfileCache,
) : ViewModel() {
    /**
     * No-arg constructor for platform callers (iOS SwiftUI, Android viewModel()).
     */
    constructor() : this(
        repository = KoinPlatform.getKoin().get(),
        profileCache = KoinPlatform.getKoin().get(),
    )

    /**
     * Preview/test constructor — bypasses Koin and creates an isolated repository
     * that does not restore any persisted session.
     */
    internal constructor(skipSessionRestore: Boolean) : this(
        repository =
            HomeAssistantRepository(
                scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
                skipSessionRestore = skipSessionRestore,
            ),
        profileCache = ProfileCache(),
    )

    private val _currentUser = KmpMutableStateFlow<CurrentUser?>(viewModelScope, null)

    @NativeCoroutinesState
    open val currentUser: StateFlow<CurrentUser?> = _currentUser.asStateFlow()

    private val _personState = KmpMutableStateFlow<PersonState?>(viewModelScope, null)

    @NativeCoroutinesState
    open val personState: StateFlow<PersonState?> = _personState.asStateFlow()

    private val _isLoading = KmpMutableStateFlow(viewModelScope, false)

    @NativeCoroutinesState
    open val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    /** Guards [loadProfile] so only one fetch runs at a time. */
    private val loadMutex = Mutex()

    init {
        viewModelScope.launch {
            repository.isConfigured.collect { isConfigured ->
                if (!isConfigured && !repository.canUseCachedSessionData()) {
                    clearInMemoryProfile()
                }
            }
        }
    }

    private fun clearInMemoryProfile() {
        _currentUser.value = null
        _personState.value = null
    }

    /**
     * Base URL of the configured Home Assistant server (e.g. `http://homeassistant.local:8123`),
     * or `null` when no server is configured. Used to resolve relative avatar URLs.
     */
    val serverBaseUrl: String?
        get() = repository.serverBaseUrl

    /**
     * Fully-resolved avatar URL for the current user's `person.*` entity, or `null` when
     * no picture is set or no server is configured.
     */
    val avatarUrl: String?
        get() {
            val base = repository.serverBaseUrl ?: return null
            val path = personState.value?.entityPictureUrl ?: return null
            return "$base$path"
        }

    /**
     * Loads the user profile using a stale-while-revalidate strategy:
     *
     * - If a cached profile exists it is emitted immediately so the UI is populated
     *   without any visible loading delay.
     * - A network refresh is performed whenever the cache is expired (> 15 min) or
     *   absent. The loading indicator is only shown when there is no cached data yet.
     * - Subsequent calls while a fetch is already in-flight are ignored.
     */
    @NativeCoroutines
    suspend fun hydrateCachedProfile() {
        if (!repository.canUseCachedSessionData()) {
            clearInMemoryProfile()
            return
        }
        val cached = profileCache.load()
        if (cached != null) {
            _currentUser.value = cached.currentUser
            _personState.value = cached.personState
        }
    }

    @NativeCoroutines
    suspend fun loadProfile() {
        if (!repository.canUseCachedSessionData()) {
            clearInMemoryProfile()
            return
        }
        // tryLock returns false immediately if another coroutine is already inside —
        // duplicate calls are silently dropped rather than queuing up.
        if (!loadMutex.tryLock()) return
        // ── Step 1: serve from cache immediately ──────────────────────────────
        val cached = profileCache.load()
        if (cached != null) {
            _currentUser.value = cached.currentUser
            _personState.value = cached.personState
        }

        // ── Step 2: decide whether a network fetch is needed ──────────────────
        val needsRefresh = profileCache.isExpired(cached)
        if (!needsRefresh) {
            loadMutex.unlock()
            return
        }

        // Only show the spinner when there is no cached data to display.
        if (cached == null) {
            _isLoading.value = true
        }

        viewModelScope.launch {
            try {
                refreshProfileFromNetwork()
            } finally {
                _isLoading.value = false
                loadMutex.unlock()
            }
        }
    }

    private suspend fun refreshProfileFromNetwork() {
        val user =
            withTimeoutOrNull(PROFILE_REFRESH_TIMEOUT_MS) {
                repository.fetchCurrentUser()
            }
        if (user == null) {
            Logger.d("ProfileViewModel", "[TIMING] refreshProfileFromNetwork skipped/timeout")
            _personState.value = null
            return
        }
        if (!repository.canUseCachedSessionData()) {
            clearInMemoryProfile()
            return
        }

        _currentUser.value = user
        val person =
            withTimeoutOrNull(PROFILE_REFRESH_TIMEOUT_MS) {
                repository.fetchPersonForUser(user.id)
            }
        if (!repository.canUseCachedSessionData()) {
            clearInMemoryProfile()
            return
        }
        _personState.value = person
        profileCache.save(currentUser = user, personState = person)
    }

    /**
     * Clears all in-memory and on-disk profile data.
     *
     * Call this on logout so that stale profile data is never shown to a
     * subsequent user. The disk cache is cleared asynchronously on [viewModelScope].
     */
    fun clearProfile() {
        clearInMemoryProfile()
        viewModelScope.launch {
            profileCache.clear()
        }
    }
}

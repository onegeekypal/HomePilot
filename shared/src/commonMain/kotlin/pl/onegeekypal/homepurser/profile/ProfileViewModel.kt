package pl.onegeekypal.homepurser.profile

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
import pl.onegeekypal.homepurser.Logger
import pl.onegeekypal.homepurser.homeassistant.ActiveConnectionOwner
import pl.onegeekypal.homepurser.homeassistant.HomeAssistantRepository
import pl.onegeekypal.homepurser.homeassistant.dataModels.CurrentUser
import pl.onegeekypal.homepurser.homeassistant.dataModels.PersonState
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
 * Repository sign-out owns durable disk cleanup; [clearProfile] only clears presentation.
 */
open class ProfileViewModel internal constructor(
    private val repository: HomeAssistantRepository,
) : ViewModel() {
    /**
     * No-arg constructor for platform callers (iOS SwiftUI, Android viewModel()).
     */
    constructor() : this(
        repository = KoinPlatform.getKoin().get(),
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
            repository.activeConnectionOwner.collect {
                clearInMemoryProfile()
                _isLoading.value = false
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
            if (!path.startsWith('/') || path.startsWith("//") || '\\' in path) return null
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
        val owner = repository.activeConnectionOwner.value
        if (owner == null) {
            clearInMemoryProfile()
            return
        }
        repository.withActiveConnectionOwner(owner) {
            val cached = repository.privateCaches?.loadProfile(owner.connectionId)
            if (cached != null) {
                _currentUser.value = cached.currentUser
                _personState.value = cached.personState
            }
        }
    }

    @NativeCoroutines
    suspend fun loadProfile() {
        val owner = repository.activeConnectionOwner.value
        if (owner == null) {
            clearInMemoryProfile()
            return
        }
        // tryLock returns false immediately if another coroutine is already inside —
        // duplicate calls are silently dropped rather than queuing up.
        if (!loadMutex.tryLock()) return
        try {
            val cached =
                repository.withActiveConnectionOwner(owner) {
                    val value = repository.privateCaches?.loadProfile(owner.connectionId)
                    if (value != null) {
                        _currentUser.value = value.currentUser
                        _personState.value = value.personState
                    } else {
                        _isLoading.value = true
                    }
                    value
                }
            if (repository.activeConnectionOwner.value != owner) return
            if (cached?.isExpired() != false) refreshProfileFromNetwork(owner)
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Disk/network unavailability must not strand the refresh mutex.
        } finally {
            if (repository.activeConnectionOwner.value == owner) _isLoading.value = false
            loadMutex.unlock()
        }
    }

    private suspend fun refreshProfileFromNetwork(owner: ActiveConnectionOwner) {
        val user =
            withTimeoutOrNull(PROFILE_REFRESH_TIMEOUT_MS) {
                repository.fetchCurrentUser(owner)
            }
        if (user == null) {
            Logger.d("ProfileViewModel", "[TIMING] refreshProfileFromNetwork skipped/timeout")
            if (repository.activeConnectionOwner.value == owner) _personState.value = null
            return
        }
        repository.withActiveConnectionOwner(owner) { _currentUser.value = user } ?: return
        val person =
            withTimeoutOrNull(PROFILE_REFRESH_TIMEOUT_MS) {
                repository.fetchPersonForUser(user.id, owner)
            }
        repository.withActiveConnectionOwner(owner) {
            _personState.value = person
            repository.privateCaches?.saveProfile(owner.connectionId, user, person)
        }
    }

    /**
     * Immediately clears presentation. Durable disk cleanup belongs to repository sign-out.
     */
    fun clearProfile() {
        clearInMemoryProfile()
    }
}

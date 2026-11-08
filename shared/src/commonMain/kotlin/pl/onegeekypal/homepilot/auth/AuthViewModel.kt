package pl.onegeekypal.homepilot.auth

import com.rickclephas.kmp.nativecoroutines.NativeCoroutinesState
import com.rickclephas.kmp.observableviewmodel.ViewModel
import com.rickclephas.kmp.observableviewmodel.launch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.koin.mp.KoinPlatform
import pl.onegeekypal.homepilot.discovery.DiscoveredServer
import pl.onegeekypal.homepilot.homeassistant.HomeAssistantRepository
import pl.onegeekypal.homepilot.profile.ProfileCache
import com.rickclephas.kmp.observableviewmodel.MutableStateFlow as KmpMutableStateFlow

/**
 * App-wide ViewModel that owns the session lifecycle.
 *
 * This is the single owner of login, logout, and re-authentication logic.
 * [pl.onegeekypal.homepilot.homeassistant.presentation.HomeAssistantViewModel] may expose
 * connection lifecycle controls such as restore, restart, and reconnect, but authentication,
 * logout, and re-authentication remain owned here.
 */
open class AuthViewModel internal constructor(
    private val repository: HomeAssistantRepository,
    private val profileCache: ProfileCache,
) : ViewModel() {
    /**
     * Production no-arg constructor for platform callers (iOS SwiftUI, Android `viewModel()`).
     * Resolves [HomeAssistantRepository] from the Koin context, which must be started before
     * the first ViewModel is created.
     */
    constructor() : this(
        repository = KoinPlatform.getKoin().get(),
        profileCache = KoinPlatform.getKoin().get(),
    )

    /**
     * Constructor used by [MockAuthViewModel].
     * Creates an isolated, non-restoring repository backed by a standalone scope so
     * Koin is not required for previews or unit tests.
     *
     * NOTE: The [CoroutineScope] created here has no owner and is never explicitly cancelled.
     * This is intentional and acceptable for the preview/test use-case: the scope is
     * short-lived and the process (or the preview session) terminates before any meaningful
     * leak occurs. Do not use this constructor in production code.
     */
    internal constructor(skipSessionRestore: Boolean) : this(
        HomeAssistantRepository(
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
            skipSessionRestore = skipSessionRestore,
        ),
        profileCache = ProfileCache(),
    )

    // ── Re-authentication state ───────────────────────────────────────────────

    private val _reauthRequired = KmpMutableStateFlow<Boolean>(viewModelScope, false)

    /**
     * Emits `true` when a silent token refresh has failed and the user must log in again.
     * The UI should present a re-authentication dialog when this becomes `true`.
     */
    @NativeCoroutinesState
    open val reauthRequired: StateFlow<Boolean> = _reauthRequired.asStateFlow()

    init {
        viewModelScope.launch {
            repository.reauthRequired.collect { _reauthRequired.value = it }
        }
    }

    // ── Session management ────────────────────────────────────────────────────

    open fun configure(
        server: DiscoveredServer,
        token: HAOAuthToken,
    ) {
        repository.configure(server, token)
    }

    open fun logout() {
        repository.logout()
        // Invalidate the profile cache so stale data is never shown after re-login.
        viewModelScope.launch {
            profileCache.clear()
        }
    }

    /**
     * Dismisses the re-authentication requirement without re-logging in.
     * Clears the flag so the UI stops showing the dialog. The user remains
     * logged out until they complete the discovery/OAuth flow.
     */
    open fun clearReauthRequired() {
        repository.clearReauthRequired()
    }
}

package pl.onegeekypal.homepurser.auth

import com.rickclephas.kmp.nativecoroutines.NativeCoroutines
import com.rickclephas.kmp.nativecoroutines.NativeCoroutinesState
import com.rickclephas.kmp.observableviewmodel.ViewModel
import com.rickclephas.kmp.observableviewmodel.launch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withTimeout
import org.koin.mp.KoinPlatform
import pl.onegeekypal.homepurser.connection.ConnectionRecord
import pl.onegeekypal.homepurser.discovery.DiscoveredServer
import pl.onegeekypal.homepurser.homeassistant.HomeAssistantClient
import pl.onegeekypal.homepurser.homeassistant.HomeAssistantRepository
import com.rickclephas.kmp.observableviewmodel.MutableStateFlow as KmpMutableStateFlow

/**
 * App-wide ViewModel that owns the session lifecycle.
 *
 * This is the single owner of login, logout, and re-authentication logic.
 * [pl.onegeekypal.homepurser.homeassistant.presentation.HomeAssistantViewModel] may expose
 * connection lifecycle controls such as restore, restart, and reconnect, but authentication,
 * logout, and re-authentication remain owned here.
 */
open class AuthViewModel internal constructor(
    private val repository: HomeAssistantRepository,
    private val oauth: HAOAuthRepository = HAOAuthRepository(),
) : ViewModel() {
    /**
     * Production no-arg constructor for platform callers (iOS SwiftUI, Android `viewModel()`).
     * Resolves [HomeAssistantRepository] from the Koin context, which must be started before
     * the first ViewModel is created.
     */
    constructor() : this(
        repository = KoinPlatform.getKoin().get(),
        oauth = KoinPlatform.getKoin().get(),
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
    )

    // ── Re-authentication state ───────────────────────────────────────────────

    private val _reauthRequired = KmpMutableStateFlow<Boolean>(viewModelScope, false)

    /**
     * Emits `true` when a silent token refresh has failed and the user must log in again.
     * The UI should present a re-authentication dialog when this becomes `true`.
     */
    @NativeCoroutinesState
    open val reauthRequired: StateFlow<Boolean> = _reauthRequired.asStateFlow()

    private val _credentialCleanupPending = KmpMutableStateFlow<Boolean>(viewModelScope, false)

    @NativeCoroutinesState
    open val credentialCleanupPending: StateFlow<Boolean> = _credentialCleanupPending.asStateFlow()

    @NativeCoroutinesState
    val cacheCleanupPending: StateFlow<Boolean> = repository.cacheCleanupPending

    private val _authorization = KmpMutableStateFlow(viewModelScope, AuthorizationUiState())

    @NativeCoroutinesState
    val authorization: StateFlow<AuthorizationUiState> = _authorization.asStateFlow()

    @NativeCoroutinesState
    val connections: StateFlow<List<ConnectionRecord>> = repository.savedConnections

    @NativeCoroutinesState
    val selectedConnectionId: StateFlow<String?> = repository.selectedConnectionId
    private val _connectionMessage = KmpMutableStateFlow<String?>(viewModelScope, null)

    @NativeCoroutinesState
    val connectionMessage: StateFlow<String?> = _connectionMessage.asStateFlow()
    private val _managingConnection = KmpMutableStateFlow(viewModelScope, false)

    @NativeCoroutinesState
    val managingConnection: StateFlow<Boolean> = _managingConnection.asStateFlow()

    private fun manage(action: suspend () -> Unit) {
        if (_managingConnection.value) return
        _managingConnection.value = true
        viewModelScope.launch {
            try {
                action()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                _connectionMessage.value =
                    "Connection change could not be completed. Unlock protected storage and retry."
            } finally {
                _managingConnection.value = false
            }
        }
    }

    fun refreshConnections() = manage { repository.reloadConnections() }

    fun selectConnection(
        id: String,
        routeId: String,
    ) = manage { repository.selectConnection(id, routeId) }

    fun renameConnection(
        id: String,
        name: String,
    ) = manage { repository.renameConnection(id, name) }

    fun approveRoute(
        id: String,
        routeId: String,
        httpConsent: Boolean,
    ) = manage {
        repository.approveConnectionRoute(id, routeId, httpConsent)
    }

    fun addRoute(
        id: String,
        endpoint: String,
        local: Boolean,
        httpConsent: Boolean,
    ) = manage {
        repository.addConnectionRoute(id, endpoint, local, httpConsent)
    }

    fun removeRoute(
        id: String,
        routeId: String,
    ) = manage { repository.removeConnectionRoute(id, routeId) }

    fun signOutConnection(id: String) =
        manage {
            repository.endConnection(id, false)
        }

    fun removeConnection(id: String) =
        manage {
            repository.endConnection(id, true)
        }

    fun clearConnectionMessage() {
        _connectionMessage.value = null
        repository.clearSecurityNotice()
    }

    private val authorizationSession =
        AuthorizationSession(
            discover = oauth::discoverCapabilities,
            exchange = oauth::exchangePkce,
            probe = { server, token ->
                coroutineScope {
                    val client =
                        HomeAssistantClient(
                            server.host,
                            server.port,
                            server.isSecure,
                            tokenProvider = { token.accessToken },
                            onUnauthorized = { false },
                            scope = this,
                        )
                    try {
                        client.ws.fetchCurrentUser()
                    } finally {
                        client.shutdown()
                    }
                }
            },
            commit = { server, token, clientId, httpEndpoint, accountId, accountName ->
                repository.configureConfirmed(server, token, clientId, httpEndpoint, accountId, accountName)
            },
            publish = { _authorization.value = it },
            revoke = { server, token -> token.refreshToken?.let { oauth.revoke(server, it) } },
        )

    @NativeCoroutines
    suspend fun beginAuthorization(
        server: DiscoveredServer,
        clientId: String,
        callbackBase: String,
        platformPath: String,
        approvedHttpEndpoint: String?,
    ): BrowserLaunch? = authorizationSession.begin(server, clientId, callbackBase, platformPath, approvedHttpEndpoint)

    @NativeCoroutines
    suspend fun acceptAuthorizationCallback(url: String): Unit = authorizationSession.acceptCallback(url)

    @NativeCoroutines
    suspend fun cancelAuthorization(): Unit = authorizationSession.cancel()

    @NativeCoroutines
    suspend fun confirmAuthorization(candidateId: String): Boolean = authorizationSession.confirm(candidateId)

    @NativeCoroutines
    suspend fun pauseForNetworkPermission() {
        repository.pauseForNetworkPermission()
        authorizationSession.cancel()
    }

    init {
        viewModelScope.launch {
            try {
                repository.reloadConnections()
            } catch (
                e: kotlinx.coroutines.CancellationException,
            ) {
                throw e
            } catch (_: Exception) {
                _connectionMessage.value =
                    "Saved connections are invalid or unsupported. Reset development app data explicitly and sign in again; stored data was preserved."
            }
        }
        viewModelScope.launch {
            repository.reauthRequired.collect { _reauthRequired.value = it }
        }
        viewModelScope.launch {
            repository.credentialCleanupPending.collect { _credentialCleanupPending.value = it }
        }
        viewModelScope.launch {
            repository.securityNotice.collect { if (it != null) _connectionMessage.value = it }
        }
    }

    // ── Session management ────────────────────────────────────────────────────

    open fun logout() {
        val id = repository.selectedConnectionId.value ?: return
        signOutConnection(id)
    }

    fun retryCredentialCleanup() =
        manage {
            repository.retryCredentialCleanup()
            _connectionMessage.value =
                if (repository.credentialCleanupPending.value) {
                    "Protected credentials still await deletion. Unlock this device and retry."
                } else {
                    "Credential cleanup completed"
                }
        }

    fun retryCacheCleanup() =
        manage {
            repository.retryCacheCleanup()
            _connectionMessage.value =
                if (repository.cacheCleanupPending.value) {
                    "Cached data still awaits deletion. Unlock this device and retry."
                } else {
                    "Cached data cleanup completed"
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

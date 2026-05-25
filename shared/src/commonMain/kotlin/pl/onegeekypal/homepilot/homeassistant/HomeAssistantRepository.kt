package pl.onegeekypal.homepilot.homeassistant

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import pl.onegeekypal.homepilot.Logger
import pl.onegeekypal.homepilot.auth.HAOAuthRepository
import pl.onegeekypal.homepilot.auth.HAOAuthToken
import pl.onegeekypal.homepilot.discovery.DiscoveredServer
import pl.onegeekypal.homepilot.homeassistant.dataModels.AreaInfo
import pl.onegeekypal.homepilot.homeassistant.dataModels.ConnectionState
import pl.onegeekypal.homepilot.homeassistant.dataModels.CurrentUser
import pl.onegeekypal.homepilot.homeassistant.dataModels.DeviceRegistryEntry
import pl.onegeekypal.homepilot.homeassistant.dataModels.EntityRegistryEntry
import pl.onegeekypal.homepilot.homeassistant.dataModels.EntityState
import pl.onegeekypal.homepilot.homeassistant.dataModels.PersonState
import pl.onegeekypal.homepilot.store.HASessionCredentialStore

/**
 * Single source of truth for the active Home Assistant session.
 *
 * Owns the [HomeAssistantClient] lifecycle and exposes all shared state flows.
 * Consumed by [pl.onegeekypal.homepilot.mainTabs.home.HomeViewModel] and any future
 * ViewModel that needs access to the same connection and data.
 *
 * This class is intentionally `internal` — iOS/Android UI layers interact exclusively
 * through ViewModels. Do not expose this class to ObjC/Swift.
 *
 * ### Token refresh strategy
 * - [currentAccessToken] is updated in-place on every silent refresh; the token provider lambda
 *   passed to [HomeAssistantClient] always returns the most recent value.
 * - A [Mutex] serialises concurrent refresh attempts so only one network call goes out.
 * - REST 401s are retried once after a successful refresh.
 * - WebSocket `auth_invalid` triggers a refresh and, on success, an automatic reconnect.
 * - If a refresh fails (network error, revoked/expired refresh token), [reauthRequired] is set
 *   to `true`, all tokens are cleared, and the session is torn down. The UI can observe this
 *   flag and guide the user through re-login.
 *
 * @param scope                 App-level [CoroutineScope] (provided by Koin as a singleton).
 * @param sessionCredentialStore Persisted session storage, injected by Koin in production.
 * @param oAuthRepository        Used to call `POST /auth/token` with `grant_type=refresh_token`.
 * @param skipSessionRestore     When `true`, suppresses the automatic session-restore on
 *                               init (used by mocks / tests).
 */
internal class HomeAssistantRepository(
    private val scope: CoroutineScope,
    private val sessionCredentialStore: HASessionCredentialStore? = null,
    private val oAuthRepository: HAOAuthRepository? = null,
    internal val skipSessionRestore: Boolean = false,
) {
    private var currentClient: HomeAssistantClient? = null
    private var clientBindingScope: CoroutineScope? = null

    /** The HA server this session is connected to. Needed for token-refresh calls. */
    private var currentServer: DiscoveredServer? = null

    /**
     * The live access token — mutated in place on every silent refresh.
     * Always accessed through [tokenProvider] so REST/WS clients pick up fresh values.
     */
    private var currentAccessToken: String? = null

    /**
     * Serialises all mutations to [currentClient], [currentServer], [currentAccessToken],
     * and [clientBindingScope]. Acquired by [configure], [logout], [restartSession], and
     * [signalReauthRequiredUnlocked]. Never held while making network calls.
     */
    private val sessionMutex = Mutex()

    /** Prevents concurrent token-refresh network calls. */
    private val refreshMutex = Mutex()

    // ── State flows ──────────────────────────────────────────────────────────

    private val _isConfigured = MutableStateFlow(false)
    val isConfigured: StateFlow<Boolean> = _isConfigured.asStateFlow()

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _areas = MutableStateFlow<List<AreaInfo>>(emptyList())
    val areas: StateFlow<List<AreaInfo>> = _areas.asStateFlow()

    private val _devices = MutableStateFlow<List<DeviceRegistryEntry>>(emptyList())
    val devices: StateFlow<List<DeviceRegistryEntry>> = _devices.asStateFlow()

    private val _entities = MutableStateFlow<List<EntityRegistryEntry>>(emptyList())
    val entities: StateFlow<List<EntityRegistryEntry>> = _entities.asStateFlow()

    private val _allEntities = MutableStateFlow<List<EntityState>>(emptyList())
    val allEntities: StateFlow<List<EntityState>> = _allEntities.asStateFlow()

    /**
     * The base URL of the currently configured Home Assistant server, or null when not configured.
     * Format: `http(s)://host:port`
     */
    val serverBaseUrl: String?
        get() =
            currentServer?.let { s ->
                val scheme = if (s.isSecure) "https" else "http"
                "$scheme://${s.host}:${s.port}"
            }

    /**
     * Emits `true` when a refresh attempt fails and the user must log in again.
     * Reset to `false` by [clearReauthRequired] once the UI has handled it
     * (e.g., the user has successfully authenticated through the discovery flow).
     */
    private val _reauthRequired = MutableStateFlow(false)
    val reauthRequired: StateFlow<Boolean> = _reauthRequired.asStateFlow()

    // ── Init / session restore ───────────────────────────────────────────────

    init {
        if (!skipSessionRestore) {
            sessionCredentialStore?.load()?.let { (server, token) ->
                currentServer = server
                currentAccessToken = token.accessToken
                val client = buildClient(server)
                currentClient = client
                _isConfigured.value = true
                bindToClient(client)
            }
        }
    }

    // ── Public API ───────────────────────────────────────────────────────────

    /**
     * (Re-)configure the repository with credentials obtained from the discovery/OAuth flow.
     * Tears down any existing client and establishes a fresh connection.
     * Credentials are persisted automatically so the session survives app restarts.
     */
    fun configure(
        server: DiscoveredServer,
        token: HAOAuthToken,
    ) {
        scope.launch {
            sessionMutex.withLock {
                sessionCredentialStore?.save(server, token)
                currentServer = server
                currentAccessToken = token.accessToken
                _reauthRequired.value = false
                clearClientBinding()
                currentClient?.shutdown()
                val client = buildClient(server)
                currentClient = client
                _isConfigured.value = true
                bindToClient(client)
            }
        }
    }

    /**
     * Logs out: tears down the active client, clears persisted credentials,
     * and resets all state flows to their default values.
     */
    fun logout() {
        scope.launch {
            sessionMutex.withLock {
                clearClientBinding()
                currentClient?.shutdown()
                currentClient = null
                currentServer = null
                currentAccessToken = null
                sessionCredentialStore?.clear()
                _isConfigured.value = false
                _reauthRequired.value = false
                _connectionState.value = ConnectionState.Disconnected
                _areas.value = emptyList()
                _devices.value = emptyList()
                _entities.value = emptyList()
                _allEntities.value = emptyList()
            }
        }
    }

    /**
     * Restarts the session from persisted credentials — tears down the current client,
     * reloads the stored server + token, rebuilds the client and re-establishes the
     * WebSocket connection. This is the "restart without re-auth" path: no OAuth flow
     * is triggered; if no credentials are stored the call is a no-op.
     */
    fun restartSession() {
        scope.launch {
            sessionMutex.withLock {
                clearClientBinding()
                currentClient?.shutdown()
                currentClient = null

                val (server, token) = sessionCredentialStore?.load() ?: return@withLock
                currentServer = server
                currentAccessToken = token.accessToken
                _reauthRequired.value = false
                val client = buildClient(server)
                currentClient = client
                _isConfigured.value = true
                bindToClient(client)
            }
        }
    }

    /**
     * Reconnects the WebSocket on the existing client without rebuilding it.
     * Use [restartSession] for a full teardown + restore from persisted credentials.
     * A no-op when no client has been configured yet.
     */
    fun reconnect() {
        currentClient?.ws?.connectAndSubscribe()
    }

    /**
     * Re-fetches the Area, Device and Entity registries from Home Assistant.
     * A no-op when no client has been configured yet.
     */
    suspend fun fetchRegistries() {
        currentClient?.ws?.fetchAreaRegistry()
        currentClient?.ws?.fetchDeviceRegistry()
        currentClient?.ws?.fetchEntityRegistry()
    }

    /**
     * Fetches the currently authenticated Home Assistant user.
     * Returns `null` when no client is configured or the request fails.
     */
    suspend fun fetchCurrentUser(): CurrentUser? = currentClient?.ws?.fetchCurrentUser()

    /**
     * Looks up the `person.*` entity whose `user_id` attribute matches [userId] and
     * returns its presence state and avatar URL. Returns `null` when not found.
     *
     * Uses the cached [allEntities] state flow so no extra network call is made if
     * the entity list has already been loaded; falls back to a REST fetch otherwise.
     */
    suspend fun fetchPersonForUser(userId: String): PersonState? {
        val entities =
            _allEntities.value.ifEmpty {
                currentClient?.rest?.getStates() ?: return null
            }
        val person =
            entities.firstOrNull { entity ->
                entity.entityId.startsWith("person.") &&
                    entity.attributes["user_id"]?.jsonPrimitive?.contentOrNull == userId
            } ?: return null

        val pictureUrl = person.attributes["entity_picture"]?.jsonPrimitive?.contentOrNull
        return PersonState(
            entityPictureUrl = pictureUrl,
            presenceState = person.state,
        )
    }

    /**
     * Clears the [reauthRequired] flag after the UI has initiated a fresh login.
     * Should be called once [configure] has been invoked with the new credentials — at that
     * point [configure] itself also resets the flag, so this method is mainly useful when
     * the user dismisses the re-login dialog without completing the flow.
     */
    fun clearReauthRequired() {
        _reauthRequired.value = false
    }

    // ── Token refresh ────────────────────────────────────────────────────────

    /**
     * Lambda passed to [HomeAssistantClient]. Always returns the *current* access token so
     * REST and WebSocket clients pick up a refreshed token without being recreated.
     */
    private fun tokenProvider(): String? = currentAccessToken

    /**
     * Called by [HomeAssistantClient] on HTTP 401 (REST) or `auth_invalid` (WebSocket).
     *
     * Serialised behind a [Mutex] so concurrent callers wait for a single network round-trip
     * instead of each firing their own refresh request.
     *
     * @return `true` if a fresh access token was obtained; `false` if the session must be
     *         fully re-established by the user.
     */
    private suspend fun onUnauthorized(): Boolean =
        refreshMutex.withLock {
            tryRefreshToken()
        }

    /**
     * Attempts a silent token refresh using the stored refresh token.
     *
     * On success: updates [currentAccessToken] (under [sessionMutex]) and persists the new value.
     * On failure: calls [signalReauthRequired] to clear the session and notify the UI.
     *
     * Must be called with [refreshMutex] held to prevent concurrent refreshes.
     */
    private suspend fun tryRefreshToken(): Boolean {
        // Snapshot fields under sessionMutex before making any network call.
        val (server, credStore) =
            sessionMutex.withLock {
                val s =
                    currentServer ?: run {
                        signalReauthRequiredLocked()
                        return false
                    }
                val c =
                    sessionCredentialStore ?: run {
                        signalReauthRequiredLocked()
                        return false
                    }
                s to c
            }
        val repo =
            oAuthRepository ?: run {
                signalReauthRequired()
                return false
            }
        val storedRefreshToken =
            credStore.loadRefreshToken() ?: run {
                signalReauthRequired()
                return false
            }

        return try {
            val newToken = repo.refreshToken(server, storedRefreshToken)
            sessionMutex.withLock {
                currentAccessToken = newToken.accessToken
            }
            // Persist the new access token; keep the stored refresh token unless HA returned
            // a new one (rare — HA typically reuses the same refresh token).
            credStore.updateAccessToken(
                newAccessToken = newToken.accessToken,
                newRefreshToken = newToken.refreshToken,
            )
            true
        } catch (e: Exception) {
            Logger.e("HomeAssistantRepository", "Token refresh failed: ${e.message}")
            signalReauthRequired()
            false
        }
    }

    /**
     * Clears all session state and signals the UI that the user must log in again.
     * Called when a refresh token is missing, revoked, or the refresh network call fails.
     * Acquires [sessionMutex] internally — must NOT be called while [sessionMutex] is held.
     */
    private suspend fun signalReauthRequired() {
        sessionMutex.withLock {
            signalReauthRequiredLocked()
        }
    }

    /**
     * Lock-free variant of [signalReauthRequired]. Call only when [sessionMutex] is already held.
     */
    private fun signalReauthRequiredLocked() {
        clearClientBinding()
        currentClient?.shutdown()
        currentClient = null
        currentServer = null
        currentAccessToken = null
        sessionCredentialStore?.clear()
        _isConfigured.value = false
        _connectionState.value = ConnectionState.Disconnected
        _areas.value = emptyList()
        _devices.value = emptyList()
        _entities.value = emptyList()
        _allEntities.value = emptyList()
        // Signal AFTER tearing everything down so observers see a clean slate.
        _reauthRequired.value = true
    }

    // ── Internal helpers ─────────────────────────────────────────────────────

    private fun buildClient(server: DiscoveredServer): HomeAssistantClient =
        HomeAssistantClient(
            host = server.host,
            port = server.port,
            tokenProvider = ::tokenProvider,
            onUnauthorized = ::onUnauthorized,
            scope = scope,
        )

    /**
     * Wires all internal state flows to [client] and starts the WebSocket connection.
     * Runs on the app-level [scope] so it outlives any individual ViewModel.
     */
    private fun bindToClient(client: HomeAssistantClient) {
        val bindingScope =
            CoroutineScope(
                scope.coroutineContext + SupervisorJob(scope.coroutineContext[Job]),
            )
        clientBindingScope = bindingScope

        bindingScope.launch { client.connectionState.collect { _connectionState.value = it } }
        bindingScope.launch { client.ws.areas.collect { _areas.value = it } }
        bindingScope.launch {
            client.ws.devices.collect { _devices.value = it }
        }
        bindingScope.launch { client.ws.entities.collect { _entities.value = it } }
        bindingScope.launch { client.ws.allEntities.collect { _allEntities.value = it } }
        bindingScope.launch {
            client.ws.entityStateUpdates.collect { updated ->
                updated?.let { updatedEntity ->
                    val current = _allEntities.value
                    val idx = current.indexOfFirst { it.entityId == updatedEntity.entityId }
                    if (idx >= 0) {
                        val newList = current.toMutableList()
                        newList[idx] = updatedEntity
                        _allEntities.value = newList
                    } else {
                        _allEntities.value = current + updatedEntity
                    }
                }
            }
        }

        // Start the long-lived WebSocket connection (non-blocking).
        client.ws.connectAndSubscribe()

        // Fetch all three registries sequentially after connection is up.
        bindingScope.launch {
            client.ws.fetchAreaRegistry()
            client.ws.fetchDeviceRegistry()
            client.ws.fetchEntityRegistry()
        }
    }

    private fun clearClientBinding() {
        clientBindingScope?.cancel()
        clientBindingScope = null
    }
}

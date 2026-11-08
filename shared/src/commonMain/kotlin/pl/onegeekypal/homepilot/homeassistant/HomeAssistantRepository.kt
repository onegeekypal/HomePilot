package pl.onegeekypal.homepilot.homeassistant

import io.ktor.client.plugins.ResponseException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.todayIn
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import pl.onegeekypal.homepilot.Logger
import pl.onegeekypal.homepilot.auth.HAOAuthRepository
import pl.onegeekypal.homepilot.auth.HAOAuthToken
import pl.onegeekypal.homepilot.dashboard.ResolvedEntity
import pl.onegeekypal.homepilot.dashboard.dynamicIdentity
import pl.onegeekypal.homepilot.discovery.DiscoveredServer
import pl.onegeekypal.homepilot.homeassistant.dataModels.AreaInfo
import pl.onegeekypal.homepilot.homeassistant.dataModels.ConnectionState
import pl.onegeekypal.homepilot.homeassistant.dataModels.CurrentUser
import pl.onegeekypal.homepilot.homeassistant.dataModels.DeviceRegistryEntry
import pl.onegeekypal.homepilot.homeassistant.dataModels.EntityRegistryEntry
import pl.onegeekypal.homepilot.homeassistant.dataModels.EntityState
import pl.onegeekypal.homepilot.homeassistant.dataModels.HACalendarEvent
import pl.onegeekypal.homepilot.homeassistant.dataModels.HATodoItem
import pl.onegeekypal.homepilot.homeassistant.dataModels.PersonState
import pl.onegeekypal.homepilot.mainTabs.agenda.AgendaItem
import pl.onegeekypal.homepilot.store.HASessionCredentialStore
import kotlin.time.Clock
import kotlin.time.Instant

internal data class OverviewSessionOwner(
    val instanceId: String,
    val generation: Long,
    val connectionEpoch: Long,
    val websocketEpoch: Long,
)

internal data class OverviewTemperatureUnitSnapshot(
    val owner: OverviewSessionOwner,
    val revision: Long,
    val unit: String?,
)

internal class OverviewRoutineUncertainException : Exception("Request outcome is uncertain; it was not retried")

internal class OverviewRequestRejectedException : Exception("Request rejected by Home Assistant")

/**
 * Single source of truth for the active Home Assistant session.
 *
 * Owns the [HomeAssistantClient] lifecycle and exposes all shared state flows.
 * Consumed by [pl.onegeekypal.homepilot.homeassistant.presentation.HomeAssistantViewModel] and any future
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
    private var clientOwner: Any? = null
    private var clientBindingScope: CoroutineScope? = null
    private var sessionRestoreStarted = false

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

    private val _hasCompletedSessionRestore = MutableStateFlow(skipSessionRestore)
    val hasCompletedSessionRestore: StateFlow<Boolean> = _hasCompletedSessionRestore.asStateFlow()

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _areas = MutableStateFlow<List<AreaInfo>>(emptyList())
    val areas: StateFlow<List<AreaInfo>> = _areas.asStateFlow()

    private val _registrySyncState = MutableStateFlow(RegistrySyncState())
    val registrySyncState: StateFlow<RegistrySyncState> = _registrySyncState.asStateFlow()
    private val _registrySnapshot = MutableStateFlow(RegistrySnapshot())
    val registrySnapshot: StateFlow<RegistrySnapshot> = _registrySnapshot.asStateFlow()
    private var bindingGeneration = 0L
    private var overviewConnectionEpoch = 0L
    private val _overviewOwner = MutableStateFlow<OverviewSessionOwner?>(null)
    val overviewOwner: StateFlow<OverviewSessionOwner?> = _overviewOwner.asStateFlow()
    private val _overviewConfigRevision = MutableStateFlow(0L)
    val overviewConfigRevision: StateFlow<Long> = _overviewConfigRevision.asStateFlow()
    private val _overviewTemperatureUnit = MutableStateFlow<OverviewTemperatureUnitSnapshot?>(null)
    val overviewTemperatureUnit: StateFlow<OverviewTemperatureUnitSnapshot?> = _overviewTemperatureUnit.asStateFlow()
    private val overviewOperations = mutableMapOf<String, Pair<Any, Job>>()
    private val _liveEntitySnapshot = MutableStateFlow(LiveEntitySnapshot())
    val liveEntitySnapshot: StateFlow<LiveEntitySnapshot> = _liveEntitySnapshot.asStateFlow()

    private val _devices = MutableStateFlow<List<DeviceRegistryEntry>>(emptyList())
    val devices: StateFlow<List<DeviceRegistryEntry>> = _devices.asStateFlow()

    private val _entities = MutableStateFlow<List<EntityRegistryEntry>>(emptyList())
    val entities: StateFlow<List<EntityRegistryEntry>> = _entities.asStateFlow()

    private val _allEntities = MutableStateFlow<List<EntityState>>(emptyList())
    val allEntities: StateFlow<List<EntityState>> = _allEntities.asStateFlow()

    private val _activeInstanceId = MutableStateFlow<String?>(null)
    val activeInstanceId: StateFlow<String?> = _activeInstanceId.asStateFlow()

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
            Logger.d("HomeAssistantRepository", "[TIMING] init defer persisted session restore")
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
        _hasCompletedSessionRestore.value = true
        scope.launch {
            val startedAt = nowMs()
            Logger.d("HomeAssistantRepository", "[TIMING] configure start server=${server.host}:${server.port}")
            sessionMutex.withLock {
                val canonicalId = instanceId(server)
                sessionCredentialStore?.save(server, token)
                Logger.d("HomeAssistantRepository", "[TIMING] configure credentials saved +${elapsedMs(startedAt)}ms")
                currentServer = server
                currentAccessToken = token.accessToken
                _reauthRequired.value = false
                clearClientBinding()
                currentClient?.shutdown()
                _areas.value = emptyList()
                _devices.value = emptyList()
                _entities.value = emptyList()
                _allEntities.value = emptyList()
                _registrySyncState.value = RegistrySyncState()
                _activeInstanceId.value = canonicalId
                Logger.d(
                    "HomeAssistantRepository",
                    "[TIMING] configure previous client cleared +${elapsedMs(startedAt)}ms",
                )
                val client = buildClient(server)
                currentClient = client
                _connectionState.value = ConnectionState.Connecting
                _isConfigured.value = true
                bindToClient(client)
                Logger.d("HomeAssistantRepository", "[TIMING] configure done total=${elapsedMs(startedAt)}ms")
            }
        }
    }

    fun startSessionRestore() {
        if (skipSessionRestore || sessionRestoreStarted) return
        sessionRestoreStarted = true
        Logger.d("HomeAssistantRepository", "[TIMING] startSessionRestore schedule persisted session restore")
        scope.launch {
            try {
                restorePersistedSession()
            } finally {
                _hasCompletedSessionRestore.value = true
            }
        }
    }

    /**
     * Returns true when it is safe for ViewModels to show Home Assistant-backed cached data.
     * This allows stale-while-revalidate during cold start, but suppresses cache display after
     * logout or after reinstall cleanup has removed persisted credentials.
     */
    fun canUseCachedSessionData(): Boolean = _isConfigured.value || sessionCredentialStore?.hasSession() == true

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
                _activeInstanceId.value = null
                currentAccessToken = null
                sessionCredentialStore?.clear()
                _isConfigured.value = false
                _reauthRequired.value = false
                _connectionState.value = ConnectionState.Disconnected
                _areas.value = emptyList()
                _devices.value = emptyList()
                _registrySyncState.value = RegistrySyncState()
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
            val startedAt = nowMs()
            Logger.d("HomeAssistantRepository", "[TIMING] restartSession start")
            sessionMutex.withLock {
                clearClientBinding()
                currentClient?.shutdown()
                currentClient = null
                Logger.d(
                    "HomeAssistantRepository",
                    "[TIMING] restartSession old client cleared +${elapsedMs(startedAt)}ms",
                )

                val (server, token) = sessionCredentialStore?.load() ?: return@withLock
                Logger.d(
                    "HomeAssistantRepository",
                    "[TIMING] restartSession credentials loaded +${elapsedMs(startedAt)}ms",
                )
                currentServer = server
                _activeInstanceId.value = instanceId(server)
                currentAccessToken = token.accessToken
                _reauthRequired.value = false
                val client = buildClient(server)
                currentClient = client
                _connectionState.value = ConnectionState.Connecting
                _isConfigured.value = true
                bindToClient(client)
                Logger.d("HomeAssistantRepository", "[TIMING] restartSession done total=${elapsedMs(startedAt)}ms")
            }
        }
    }

    /**
     * Reconnects the WebSocket on the existing client without rebuilding it.
     * Use [restartSession] for a full teardown + restore from persisted credentials.
     * A no-op when no client has been configured yet.
     */
    fun reconnect() {
        currentClient?.ws?.reconnectNow()
    }

    /**
     * Re-fetches the Area, Device and Entity registries from Home Assistant.
     * A no-op when no client has been configured yet.
     */
    suspend fun fetchRegistries() {
        currentClient?.ws?.fetchRegistries()
    }

    internal suspend fun executeService(call: ServiceCall) {
        check(_connectionState.value is ConnectionState.Connected) { "Home Assistant is offline" }
        val rest = currentClient?.rest ?: error("Home Assistant is not configured")
        withTimeout(10_000L) {
            rest.callService(call.domain, call.service, call.payload)
        }
    }

    internal suspend fun checkScriptFields(
        entityId: String,
        expected: OverviewSessionOwner,
    ): ScriptFieldEligibility {
        val captured =
            sessionMutex.withLock {
                if (_overviewOwner.value != expected || _connectionState.value !is ConnectionState.Connected ||
                    currentClient?.ws?.connectionEpoch?.value != expected.websocketEpoch ||
                    currentClient?.ws?.connectedEpoch?.value != expected.websocketEpoch
                ) {
                    return ScriptFieldEligibility.Unknown
                }
                val registry = _registrySnapshot.value
                if (!registry.hasCompleted || registry.isRefreshing || registry.error != null ||
                    registry.instanceId != expected.instanceId ||
                    registry.generation != expected.generation ||
                    registry.connectionEpoch != expected.websocketEpoch
                ) {
                    return ScriptFieldEligibility.Unknown
                }
                Triple(
                    currentClient ?: return ScriptFieldEligibility.Unknown,
                    currentAccessToken ?: return ScriptFieldEligibility.Unknown,
                    registry,
                )
            }
        val services = captured.first.rest.getOverviewServiceDescriptions(captured.second)
        return sessionMutex.withLock {
            if (_overviewOwner.value != expected || currentClient !== captured.first ||
                captured.first.ws.connectionEpoch.value != expected.websocketEpoch ||
                captured.first.ws.connectedEpoch.value != expected.websocketEpoch ||
                _connectionState.value !is ConnectionState.Connected || _registrySnapshot.value != captured.third
            ) {
                ScriptFieldEligibility.Unknown
            } else {
                scriptFieldEligibility(entityId, captured.third.entities, services)
            }
        }
    }

    internal suspend fun fetchOverviewTemperatureUnit(
        expected: OverviewSessionOwner,
        revision: Long,
    ) {
        val captured =
            sessionMutex.withLock {
                if (_overviewOwner.value != expected || _connectionState.value !is ConnectionState.Connected ||
                    currentClient?.ws?.connectionEpoch?.value != expected.websocketEpoch ||
                    currentClient?.ws?.connectedEpoch?.value != expected.websocketEpoch ||
                    currentClient?.ws?.coreConfigRevision?.value != revision
                ) {
                    return
                }
                _overviewTemperatureUnit.value = null
                (currentClient ?: return) to (currentAccessToken ?: return)
            }
        val unit =
            try {
                captured.first.rest.getOverviewTemperatureUnit(captured.second)
            } catch (
                cancelled: CancellationException,
            ) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
        sessionMutex.withLock {
            if (_overviewOwner.value == expected && currentClient === captured.first &&
                captured.first.ws.connectionEpoch.value == expected.websocketEpoch &&
                captured.first.ws.connectedEpoch.value == expected.websocketEpoch &&
                captured.first.ws.coreConfigRevision.value == revision &&
                _connectionState.value is ConnectionState.Connected
            ) {
                _overviewTemperatureUnit.value = OverviewTemperatureUnitSnapshot(expected, revision, unit)
            }
        }
    }

    internal suspend fun executeOverviewRoutine(
        expected: OverviewSessionOwner,
        identity: String,
        entityId: String,
        isStillAuthorized: () -> Boolean,
    ): Unit =
        coroutineScope {
            val domain = entityId.substringBefore('.')
            require(domain == "scene" || domain == "script") { "Not a supported routine" }
            val operation = Any()
            val job = requireNotNull(currentCoroutineContext()[Job])
            val captured =
                sessionMutex.withLock {
                    check(_overviewOwner.value == expected && _connectionState.value is ConnectionState.Connected) {
                        "Home Assistant session changed"
                    }
                    check(
                        isStillAuthorized() && overviewTargetValid(identity, entityId, expected),
                    ) { "Routine is no longer available" }
                    check(identity !in overviewOperations) { "Routine request already pending" }
                    val client = currentClient ?: error("Home Assistant is not configured")
                    val token = currentAccessToken ?: error("Home Assistant is not configured")
                    overviewOperations[identity] = operation to job
                    Triple(client, token, _registrySnapshot.value)
                }
            try {
                if (domain == "script") {
                    val services = captured.first.rest.getOverviewServiceDescriptions(captured.second)
                    when (scriptFieldEligibility(entityId, captured.third.entities, services)) {
                        ScriptFieldEligibility.Eligible -> Unit
                        ScriptFieldEligibility.RequiresInputs -> error("This script requires supplied inputs")
                        ScriptFieldEligibility.Unknown -> error("Script input requirements are unknown")
                    }
                }
                sessionMutex.withLock {
                    check(
                        _overviewOwner.value == expected && currentClient === captured.first &&
                            _connectionState.value is ConnectionState.Connected &&
                            _registrySnapshot.value == captured.third &&
                            overviewOperations[identity]?.first === operation && isStillAuthorized() &&
                            overviewTargetValid(identity, entityId, expected),
                    ) { "Routine is no longer available" }
                    currentCoroutineContext().ensureActive()
                }
                try {
                    withTimeout(10_000L) { captured.first.rest.callOverviewRoutine(captured.second, domain, entityId) }
                } catch (_: TimeoutCancellationException) {
                    throw OverviewRoutineUncertainException()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: ResponseException) {
                    if (error.response.status.value in setOf(401, 403)) throw OverviewRequestRejectedException()
                    throw OverviewRoutineUncertainException()
                } catch (_: Exception) {
                    throw OverviewRoutineUncertainException()
                }
            } finally {
                withContext(NonCancellable) {
                    sessionMutex.withLock {
                        if (overviewOperations[identity]?.first === operation) overviewOperations.remove(identity)
                    }
                }
            }
        }

    private fun overviewTargetValid(
        identity: String,
        entityId: String,
        owner: OverviewSessionOwner,
    ): Boolean {
        val registry = _registrySnapshot.value
        val live = _liveEntitySnapshot.value
        val ws = currentClient?.ws ?: return false
        if (!overviewSnapshotsReady(
                owner,
                live,
                registry,
                ws.connectionEpoch.value,
                ws.connectedEpoch.value,
                ws.coreConfigRevision.value,
            )
        ) {
            return false
        }
        val state = live.states.singleOrNull { it.entityId == entityId } ?: return false
        if (state.state == "unavailable" || (state.state == "unknown" && !entityId.startsWith("scene."))) return false
        val matches = registry.entities.filter { it.entityId == entityId }
        if (matches.size > 1) return false
        val entry = matches.singleOrNull()
        if (entry?.disabled == true || entry?.disabledBy != null) return false
        return ResolvedEntity(state, entry, null, null).dynamicIdentity() == identity
    }

    internal fun isOverviewTargetCurrent(
        identity: String,
        entityId: String,
        owner: OverviewSessionOwner,
    ): Boolean =
        _overviewOwner.value == owner && _connectionState.value is ConnectionState.Connected &&
            overviewTargetValid(identity, entityId, owner)

    internal suspend fun executeOverviewDeviceService(
        expected: OverviewSessionOwner,
        identity: String,
        entityId: String,
        call: ServiceCall,
        replacePending: Boolean,
        isStillAuthorized: () -> Boolean,
    ): Unit =
        coroutineScope {
            val domain = entityId.substringBefore('.')
            val allowed =
                when (domain) {
                    "light", "switch", "input_boolean" -> setOf("turn_on", "turn_off")
                    "fan" -> setOf("turn_on", "turn_off", "set_percentage")
                    "cover" -> setOf("open_cover", "close_cover", "stop_cover", "set_cover_position")
                    "climate" -> setOf("turn_on", "turn_off", "set_temperature", "set_hvac_mode")
                    "lock" -> setOf("lock", "unlock")
                    else -> emptySet()
                }
            require(
                call.domain == domain && call.service in allowed &&
                    (call.payload["entity_id"] as? kotlinx.serialization.json.JsonPrimitive)?.let {
                        it.isString &&
                            it.content == entityId
                    } ==
                    true,
            ) {
                "Unsupported favourite action"
            }
            val operation = Any()
            val job = requireNotNull(currentCoroutineContext()[Job])
            val captured =
                sessionMutex.withLock {
                    check(
                        _overviewOwner.value == expected && _connectionState.value is ConnectionState.Connected &&
                            isStillAuthorized() && overviewTargetValid(identity, entityId, expected),
                    ) { "Favourite is no longer available" }
                    if (identity in overviewOperations) {
                        check(replacePending && call.service == "stop_cover") { "Device request already pending" }
                        overviewOperations[identity]?.second?.cancel()
                    }
                    val client = currentClient ?: error("Home Assistant is not configured")
                    val token = currentAccessToken ?: error("Home Assistant is not configured")
                    overviewOperations[identity] = operation to job
                    Triple(client, token, _registrySnapshot.value)
                }
            try {
                sessionMutex.withLock {
                    check(
                        _overviewOwner.value == expected && currentClient === captured.first &&
                            _connectionState.value is ConnectionState.Connected &&
                            _registrySnapshot.value == captured.third &&
                            overviewOperations[identity]?.first === operation && isStillAuthorized() &&
                            overviewTargetValid(identity, entityId, expected),
                    ) { "Favourite is no longer available" }
                    currentCoroutineContext().ensureActive()
                }
                try {
                    withTimeout(10_000L) { captured.first.rest.callOverviewService(captured.second, call) }
                } catch (_: TimeoutCancellationException) {
                    throw OverviewRoutineUncertainException()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: ResponseException) {
                    if (error.response.status.value in setOf(401, 403)) throw OverviewRequestRejectedException()
                    throw OverviewRoutineUncertainException()
                } catch (_: Exception) {
                    throw OverviewRoutineUncertainException()
                }
            } finally {
                withContext(NonCancellable) {
                    sessionMutex.withLock {
                        if (overviewOperations[identity]?.first === operation) overviewOperations.remove(identity)
                    }
                }
            }
        }

    /**
     * Fetches the currently authenticated Home Assistant user.
     * Returns `null` when no client is configured or the request fails.
     */
    suspend fun fetchCurrentUser(): CurrentUser? = currentClient?.ws?.fetchCurrentUser()

    fun refreshOverviewTemperatureContext() {
        currentClient?.ws?.refreshOverviewTemperatureContext()
    }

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
     * Fetches all entity IDs from the HA REST `/api/states` endpoint.
     *
     * This is used as a fallback when the WebSocket entity snapshot has not arrived
     * within the expected timeout (e.g. slow or flaky network). Returns an empty list
     * on error.
     */
    suspend fun fetchEntityIdsViaRest(): List<String> {
        val startedAt = nowMs()
        val rest = currentClient?.rest ?: return emptyList()
        val ids = rest.getStates().map { it.entityId }
        Logger.d(
            "HomeAssistantRepository",
            "[TIMING] fetchEntityIdsViaRest got ${ids.size} ids in ${elapsedMs(startedAt)}ms",
        )
        return ids
    }

    /**
     * Fetches calendar events for a `calendar.*` entity within the given date window and maps
     * them to [AgendaItem.Event] instances in the device's local time zone.
     *
     * @param entityId  The HA entity ID, e.g. `"calendar.personal"`.
     * @param start     First day of the fetch window (inclusive).
     * @param end       Last day of the fetch window (inclusive).
     * @return Events mapped to [AgendaItem.Event]; empty if the entity has no events.
     */
    suspend fun fetchCalendarEvents(
        entityId: String,
        start: LocalDate,
        end: LocalDate,
    ): List<AgendaItem.Event> {
        val startedAt = nowMs()
        // Convert local date boundaries to true UTC instants so users outside UTC
        // don't lose events near midnight due to timezone offset.
        val tz = TimeZone.currentSystemDefault()
        val startStr = start.atStartOfDayIn(tz).toString()
        // Use the start of the day *after* end (exclusive upper bound) to capture all events
        // on the final day without the 1-second gap that T23:59:59 introduced.
        val endStr = end.plus(1, DateTimeUnit.DAY).atStartOfDayIn(tz).toString()
        return try {
            Logger.d(
                "HomeAssistantRepository",
                "[TIMING] fetchCalendarEvents($entityId) REST start window=$start..$end",
            )
            val rest = currentClient?.rest ?: throw Exception("Not connected to Home Assistant")
            val raw = rest.getCalendarEvents(entityId, startStr, endStr)
            val mapped = raw.flatMap { it.toAgendaItems(entityId) }
            Logger.d(
                "HomeAssistantRepository",
                "[TIMING] fetchCalendarEvents($entityId) raw=${raw.size} mapped=${mapped.size} in ${elapsedMs(
                    startedAt,
                )}ms",
            )
            mapped
        } catch (e: Exception) {
            Logger.e(
                "HomeAssistantRepository",
                "[TIMING] fetchCalendarEvents($entityId) failed after ${elapsedMs(startedAt)}ms: ${e.message}",
            )
            throw e
        }
    }

    /**
     * Fetches to-do items for a `todo.*` entity and maps them to [AgendaItem.Todo] instances.
     *
     * @param entityId  The HA entity ID, e.g. `"todo.shopping_list"`.
     * @return Todos mapped to [AgendaItem.Todo]; empty if the entity has no to-do items.
     */
    suspend fun fetchTodoItems(entityId: String): List<AgendaItem.Todo> =
        try {
            val startedAt = nowMs()
            val rest = currentClient?.rest
            if (rest == null) {
                Logger.e("HomeAssistantRepository", "fetchTodoItems($entityId): no REST client (not connected)")
                throw Exception("Not connected to Home Assistant")
            }
            Logger.d("HomeAssistantRepository", "[TIMING] fetchTodoItems($entityId): calling REST")
            val raw = rest.fetchTodoItems(entityId)
            val mapped = raw.map { it.toAgendaItem(entityId) }
            Logger.d(
                "HomeAssistantRepository",
                "[TIMING] fetchTodoItems($entityId): raw=${raw.size} mapped=${mapped.size} in ${elapsedMs(
                    startedAt,
                )}ms",
            )
            mapped
        } catch (e: Exception) {
            Logger.e("HomeAssistantRepository", "fetchTodoItems($entityId) failed: ${e.message}")
            throw e
        }

    /**
     * Creates a new calendar event on the given `calendar.*` entity.
     *
     * Times are expressed as local (naive) datetimes in the HA server's timezone.
     */
    suspend fun createCalendarEvent(
        entityId: String,
        title: String,
        description: String,
        year: Int,
        month: Int,
        day: Int,
        startHour: Int,
        startMinute: Int,
        endHour: Int,
        endMinute: Int,
    ) {
        val rest =
            currentClient?.rest
                ?: throw Exception("Not connected to Home Assistant")
        val dtstart = formatLocalDateTime(year, month, day, startHour, startMinute)
        val dtend = formatLocalDateTime(year, month, day, endHour, endMinute)
        try {
            rest.createCalendarEvent(entityId, title, description, dtstart, dtend)
        } catch (e: ResponseException) {
            val status = e.response.status.value
            Logger.e("HomeAssistantRepository", "createCalendarEvent($entityId) failed: ${e.message}")
            throw Exception(friendlyHttpError("event", status))
        }
    }

    /**
     * Creates a new to-do item on the given `todo.*` entity.
     *
     * Pass [dueYear] = 0 to omit the due date (required for basic integrations
     * like `todo.shopping_list` that do not support the `due_date` field).
     * Pass [dueHour] >= 0 together with a valid due date to send a `due_datetime`
     * instead of a plain `due_date`.
     */
    suspend fun createTodoItem(
        entityId: String,
        title: String,
        description: String,
        dueYear: Int,
        dueMonth: Int,
        dueDay: Int,
        dueHour: Int = -1,
        dueMinute: Int = -1,
    ) {
        val rest =
            currentClient?.rest
                ?: throw Exception("Not connected to Home Assistant")
        val hasDueDate = dueYear > 0
        val hasTime = hasDueDate && dueHour >= 0
        val dueDate = if (hasDueDate && !hasTime) formatLocalDate(dueYear, dueMonth, dueDay) else null
        val dueDatetime =
            if (hasTime) {
                formatLocalDateTime(
                    dueYear,
                    dueMonth,
                    dueDay,
                    dueHour,
                    dueMinute.coerceAtLeast(0),
                )
            } else {
                null
            }
        try {
            rest.createTodoItem(entityId, title, description, dueDate, dueDatetime)
        } catch (e: ResponseException) {
            val status = e.response.status.value
            Logger.e("HomeAssistantRepository", "createTodoItem($entityId) failed: ${e.message}")
            throw Exception(friendlyHttpError("to-do", status))
        }
    }

    /**
     * Marks a to-do item as completed on the given `todo.*` entity.
     *
     * [itemUid] should be the raw HA uid; fall back to the item summary when uid is absent.
     * HA's `todo/update_item` accepts either the uid or the exact summary text.
     */
    suspend fun completeTodoItem(
        entityId: String,
        itemUid: String,
    ) {
        val rest =
            currentClient?.rest
                ?: throw Exception("Not connected to Home Assistant")
        try {
            rest.completeTodoItem(entityId, itemUid)
        } catch (e: ResponseException) {
            val status = e.response.status.value
            Logger.e("HomeAssistantRepository", "completeTodoItem($entityId, $itemUid) failed: ${e.message}")
            throw Exception(friendlyHttpError("to-do", status))
        }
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

    private suspend fun restorePersistedSession() {
        val startedAt = nowMs()
        Logger.d("HomeAssistantRepository", "[TIMING] restorePersistedSession start")
        val (server, token) = sessionCredentialStore?.load() ?: return
        Logger.d(
            "HomeAssistantRepository",
            "[TIMING] restorePersistedSession credentials loaded +${elapsedMs(startedAt)}ms",
        )
        sessionMutex.withLock {
            if (currentClient != null || _isConfigured.value) return
            currentServer = server
            _activeInstanceId.value = instanceId(server)
            currentAccessToken = token.accessToken
            val client = buildClient(server)
            currentClient = client
            _connectionState.value = ConnectionState.Connecting
            _isConfigured.value = true
            bindToClient(client)
            Logger.d("HomeAssistantRepository", "[TIMING] restorePersistedSession done total=${elapsedMs(startedAt)}ms")
        }
    }

    /**
     * Called by [HomeAssistantClient] on HTTP 401 (REST) or `auth_invalid` (WebSocket).
     *
     * Serialised behind a [Mutex] so concurrent callers wait for a single network round-trip
     * instead of each firing their own refresh request.
     *
     * @return `true` if a fresh access token was obtained; `false` if the session must be
     *         fully re-established by the user.
     */
    private suspend fun onUnauthorized(owner: Any): Boolean =
        refreshMutex.withLock {
            tryRefreshToken(owner)
        }

    /**
     * Attempts a silent token refresh using the stored refresh token.
     *
     * On success: updates [currentAccessToken] (under [sessionMutex]) and persists the new value.
     * On failure: clears the owned session and notifies the UI.
     *
     * Must be called with [refreshMutex] held to prevent concurrent refreshes.
     */
    private suspend fun tryRefreshToken(owner: Any): Boolean {
        val startedAt = nowMs()
        Logger.d("HomeAssistantRepository", "[TIMING] tryRefreshToken start")
        // Snapshot fields under sessionMutex before making any network call.
        val (server, credStore, storedRefreshToken) =
            sessionMutex.withLock {
                if (clientOwner !== owner) return false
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
                val refresh =
                    c.loadRefreshToken() ?: run {
                        signalReauthRequiredLocked()
                        return false
                    }
                Triple(s, c, refresh)
            }
        val repo =
            oAuthRepository ?: run {
                sessionMutex.withLock { if (clientOwner === owner) signalReauthRequiredLocked() }
                return false
            }

        return try {
            val newToken = repo.refreshToken(server, storedRefreshToken)
            sessionMutex.withLock {
                if (clientOwner !== owner || currentServer != server) return false
                credStore.updateAccessToken(
                    newAccessToken = newToken.accessToken,
                    newRefreshToken = newToken.refreshToken,
                )
                currentAccessToken = newToken.accessToken
            }
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            Logger.e(
                "HomeAssistantRepository",
                "[TIMING] Token refresh failed after ${elapsedMs(startedAt)}ms: ${e.message}",
            )
            sessionMutex.withLock { if (clientOwner === owner) signalReauthRequiredLocked() }
            false
        }
    }

    /**
     * Clears all session state and signals the UI that the user must log in again.
     * Called when a refresh token is missing, revoked, or the refresh network call fails.
     * Call only when [sessionMutex] is already held.
     */
    private fun signalReauthRequiredLocked() {
        clearClientBinding()
        currentClient?.shutdown()
        currentClient = null
        currentServer = null
        _activeInstanceId.value = null
        currentAccessToken = null
        sessionCredentialStore?.clear()
        _isConfigured.value = false
        _connectionState.value = ConnectionState.Disconnected
        _areas.value = emptyList()
        _devices.value = emptyList()
        _registrySyncState.value = RegistrySyncState()
        _entities.value = emptyList()
        _allEntities.value = emptyList()
        // Signal AFTER tearing everything down so observers see a clean slate.
        _reauthRequired.value = true
    }

    // ── Internal helpers ─────────────────────────────────────────────────────

    private fun buildClient(server: DiscoveredServer): HomeAssistantClient {
        val owner = Any()
        clientOwner = owner
        return HomeAssistantClient(
            host = server.host,
            port = server.port,
            tokenProvider = { currentAccessToken.takeIf { clientOwner === owner } },
            onUnauthorized = { onUnauthorized(owner) },
            scope = scope,
        )
    }

    /**
     * Wires all internal state flows to [client] and starts the WebSocket connection.
     * Runs on the app-level [scope] so it outlives any individual ViewModel.
     */
    private fun bindToClient(client: HomeAssistantClient) {
        val startedAt = nowMs()
        Logger.d("HomeAssistantRepository", "[TIMING] bindToClient start")
        val bindingScope =
            CoroutineScope(
                scope.coroutineContext + SupervisorJob(scope.coroutineContext[Job]),
            )
        clientBindingScope = bindingScope
        val generation = ++bindingGeneration
        val owner = _activeInstanceId.value
        _overviewConfigRevision.value = client.ws.coreConfigRevision.value
        _registrySnapshot.value = RegistrySnapshot(instanceId = owner, generation = generation)
        _liveEntitySnapshot.value = LiveEntitySnapshot(instanceId = owner, generation = generation)
        _allEntities.value = emptyList()

        bindingScope.launch {
            client.ws.registrySnapshot.collect {
                sessionMutex.withLock {
                    if (bindingGeneration == generation && currentClient === client) {
                        _registrySnapshot.value = it.copy(instanceId = owner, generation = generation)
                    }
                }
            }
        }
        bindingScope.launch {
            client.ws.liveEntitySnapshot.collect {
                sessionMutex.withLock {
                    if (bindingGeneration == generation && currentClient === client) {
                        _liveEntitySnapshot.value = it.copy(instanceId = owner, generation = generation)
                    }
                }
            }
        }

        bindingScope.launch {
            combine(
                client.connectionState,
                client.ws.connectionEpoch,
                client.ws.connectedEpoch,
            ) { state, epoch, connectedEpoch ->
                Triple(state, epoch, connectedEpoch)
            }.collect { (state, epoch, connectedEpoch) ->
                sessionMutex.withLock {
                    if (bindingGeneration != generation || currentClient !== client) return@withLock
                    val eligible = overviewConnectionReady(state, epoch, connectedEpoch)
                    val previous = _overviewOwner.value
                    if (previous != null && (!eligible || previous.websocketEpoch != epoch)) {
                        overviewConnectionEpoch++
                        _overviewTemperatureUnit.value = null
                        overviewOperations.values.forEach { it.second.cancel() }
                    }
                    _connectionState.value = state
                    _overviewOwner.value =
                        if (eligible && owner != null) {
                            OverviewSessionOwner(owner, generation, overviewConnectionEpoch, epoch)
                        } else {
                            null
                        }
                }
            }
        }
        bindingScope.launch {
            client.ws.coreConfigRevision.collect { revision ->
                sessionMutex.withLock {
                    if (bindingGeneration == generation && currentClient === client &&
                        _overviewConfigRevision.value != revision
                    ) {
                        _overviewTemperatureUnit.value = null
                        _overviewConfigRevision.value = revision
                    }
                }
            }
        }
        bindingScope.launch {
            client.ws.registrySyncState.collect { value ->
                sessionMutex.withLock {
                    if (bindingGeneration == generation && currentClient === client) _registrySyncState.value = value
                }
            }
        }
        bindingScope.launch {
            client.ws.areas.collect { value ->
                sessionMutex.withLock {
                    if (bindingGeneration == generation && currentClient === client) _areas.value = value
                }
            }
        }
        bindingScope.launch {
            client.ws.devices.collect { value ->
                sessionMutex.withLock {
                    if (bindingGeneration == generation && currentClient === client) _devices.value = value
                }
            }
        }
        bindingScope.launch {
            client.ws.entities.collect { value ->
                sessionMutex.withLock {
                    if (bindingGeneration == generation && currentClient === client) _entities.value = value
                }
            }
        }
        bindingScope.launch {
            client.ws.allEntities.collect { value ->
                sessionMutex.withLock {
                    if (bindingGeneration == generation && currentClient === client) _allEntities.value = value
                }
            }
        }

        // Start the long-lived WebSocket connection (non-blocking).
        client.ws.connectAndSubscribe()
        Logger.d("HomeAssistantRepository", "[TIMING] bindToClient websocket launched +${elapsedMs(startedAt)}ms")

        Logger.d("HomeAssistantRepository", "[TIMING] bindToClient done total=${elapsedMs(startedAt)}ms")
    }

    private fun clearClientBinding() {
        clientOwner = null
        bindingGeneration++
        overviewConnectionEpoch++
        _overviewOwner.value = null
        _overviewTemperatureUnit.value = null
        overviewOperations.values.forEach { it.second.cancel() }
        _registrySnapshot.value = RegistrySnapshot(generation = bindingGeneration)
        _liveEntitySnapshot.value = LiveEntitySnapshot(generation = bindingGeneration)
        clientBindingScope?.cancel()
        clientBindingScope = null
    }

    private fun instanceId(server: DiscoveredServer): String =
        server.instanceUuid
            ?.trim()
            ?.lowercase()
            ?.takeIf { it.isNotEmpty() }
            ?.let { "ha:$it" } ?: server.id.ifBlank {
            val scheme = if (server.isSecure) "https" else "http"
            "$scheme://${server.host.lowercase()}:${server.port}"
        }
}

private fun nowMs(): Long = Clock.System.now().toEpochMilliseconds()

private fun elapsedMs(startedAt: Long): Long = nowMs() - startedAt

// ── Datetime formatting helpers ───────────────────────────────────────────────

/** Maps an HTTP status code to a short, user-readable error string for create operations. */
private fun friendlyHttpError(
    itemType: String,
    httpStatus: Int,
): String =
    when (httpStatus) {
        400 -> "Could not create $itemType: invalid data sent to Home Assistant."
        401 -> "Could not create $itemType: not authorised. Try reconnecting."
        403 -> "Could not create $itemType: permission denied by Home Assistant."
        404 -> "Could not create $itemType: Home Assistant service not found. Check your HA version and integration."
        405 -> "Could not create $itemType: this calendar integration does not support creating items."
        500, 502, 503 -> "Could not create $itemType: Home Assistant returned a server error ($httpStatus)."
        else -> "Could not create $itemType: unexpected error ($httpStatus)."
    }

/** Formats year/month/day/hour/minute as `"YYYY-MM-DD HH:MM:00"` (naive local datetime for HA services). */
private fun formatLocalDateTime(
    year: Int,
    month: Int,
    day: Int,
    hour: Int,
    minute: Int,
): String {
    val y = year.toString().padStart(4, '0')
    val mo = month.toString().padStart(2, '0')
    val d = day.toString().padStart(2, '0')
    val h = hour.toString().padStart(2, '0')
    val mi = minute.toString().padStart(2, '0')
    return "$y-$mo-$d $h:$mi:00"
}

/** Formats year/month/day as `"YYYY-MM-DD"`. */
private fun formatLocalDate(
    year: Int,
    month: Int,
    day: Int,
): String {
    val y = year.toString().padStart(4, '0')
    val mo = month.toString().padStart(2, '0')
    val d = day.toString().padStart(2, '0')
    return "$y-$mo-$d"
}

// ── HA model → AgendaItem conversion helpers ─────────────────────────────────

/**
 * Converts a raw [HACalendarEvent] to one or more [AgendaItem.Event] instances.
 *
 * - **Timed events** produce one item per touched local calendar day.
 * - **Single all-day events** produce one item for that day.
 * - **Multi-day all-day events** produce one item per day in the range
 *   [start.date, end.date) — HA's end date is exclusive, matching the iCal spec.
 *
 * Returns an empty list when the event cannot be parsed.
 */
private fun HACalendarEvent.toAgendaItems(entityId: String): List<AgendaItem.Event> {
    val tz = TimeZone.currentSystemDefault()
    val id = uid ?: "${summary}_${start.dateTime ?: start.date}".hashCode().toString()

    val dateStr = start.date
    val startDateTimeStr = start.dateTime
    val endDateTimeStr = end.dateTime

    return if (dateStr != null) {
        // All-day event — HA provides date-only strings; end.date is exclusive.
        val startDate = runCatching { LocalDate.parse(dateStr) }.getOrNull() ?: return emptyList()
        // end.date may be absent for single-day events; default to start + 1 day (exclusive).
        val endDateRaw =
            end.date?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                ?: startDate.plus(1, DateTimeUnit.DAY)

        // Expand into one AgendaItem.Event per calendar day in [startDate, endDate).
        val days = mutableListOf<AgendaItem.Event>()
        var current = startDate
        while (current < endDateRaw) {
            days.add(
                AgendaItem.Event(
                    // Append the day index so IDs are unique across expanded days.
                    id = if (current == startDate) id else "${id}_$current",
                    title = summary,
                    description = description ?: "",
                    year = current.year,
                    month = current.month.number,
                    day = current.day,
                    startHour = 0,
                    startMinute = 0,
                    endHour = 23,
                    endMinute = 59,
                    isAllDay = true,
                    entityId = entityId,
                ),
            )
            current = current.plus(1, DateTimeUnit.DAY)
        }
        days
    } else if (startDateTimeStr != null && endDateTimeStr != null) {
        val startLdt =
            runCatching { Instant.parse(startDateTimeStr).toLocalDateTime(tz) }.getOrNull() ?: return emptyList()
        val endLdt =
            runCatching { Instant.parse(endDateTimeStr).toLocalDateTime(tz) }.getOrNull() ?: return emptyList()

        if (endLdt <= startLdt) return emptyList()

        val startDate = LocalDate(startLdt.year, startLdt.month.number, startLdt.day)
        val rawEndDate = LocalDate(endLdt.year, endLdt.month.number, endLdt.day)
        val endsAtStartOfDay = endLdt.hour == 0 && endLdt.minute == 0 && rawEndDate > startDate
        val endDate = if (endsAtStartOfDay) rawEndDate.plus(-1, DateTimeUnit.DAY) else rawEndDate
        val days = mutableListOf<AgendaItem.Event>()
        var current = startDate

        while (current <= endDate) {
            val isFirstDay = current == startDate
            val isLastDay = current == endDate
            days.add(
                AgendaItem.Event(
                    id = if (isFirstDay) id else "${id}_$current",
                    title = summary,
                    description = description ?: "",
                    year = current.year,
                    month = current.month.number,
                    day = current.day,
                    startHour = if (isFirstDay) startLdt.hour else 0,
                    startMinute = if (isFirstDay) startLdt.minute else 0,
                    endHour = if (isLastDay && !endsAtStartOfDay) endLdt.hour else 23,
                    endMinute = if (isLastDay && !endsAtStartOfDay) endLdt.minute else 59,
                    isAllDay = false,
                    entityId = entityId,
                ),
            )
            current = current.plus(1, DateTimeUnit.DAY)
        }

        days
    } else {
        emptyList()
    }
}

/**
 * Converts a raw [HATodoItem] to an [AgendaItem.Todo].
 *
 * Priority for due date/time resolution:
 * 1. `due_datetime` — a timezone-aware ISO-8601 instant; converted to device local time.
 *    Produces a **timed** todo (`isAllDay = false`) with hour/minute set.
 * 2. `due` containing a datetime string (e.g. `"2026-06-01T14:00:00+00:00"` or
 *    `"2026-06-01 14:00:00"`). Some integrations put a datetime in the date-only field.
 *    Attempted first as an Instant, then as a LocalDateTime; produces a timed todo.
 * 3. `due` as a pure date string (`"2026-06-01"`). Produces an all-day todo.
 * 4. Neither field present → pinned to today for storage, but marked as undated.
 *
 * Never returns null — a todo is always placed somewhere rather than silently dropped.
 */
private fun HATodoItem.toAgendaItem(entityId: String): AgendaItem.Todo {
    val tz = TimeZone.currentSystemDefault()
    val today = Clock.System.todayIn(tz)
    val isCompleted = status == "completed"
    // Fall back to a stable hash-based synthetic ID when uid is absent (some older
    // HA integrations omit it). Using summary + due ensures the same item always
    // gets the same synthetic ID within a session.
    val itemId = uid ?: "${summary}_${due ?: dueDatetime ?: "nodue"}".hashCode().toString()
    // For HA API calls (update/complete), prefer the raw uid; fall back to summary.
    val itemUid = uid ?: summary

    // Helper: try to parse a string as a timezone-aware instant.
    fun parseInstant(s: String): kotlinx.datetime.LocalDateTime? =
        runCatching { Instant.parse(s).toLocalDateTime(tz) }.getOrNull()

    // Helper: try to parse a string as a local datetime (no timezone offset),
    // handling both "T" and space separators.
    fun parseLocalDateTime(s: String): kotlinx.datetime.LocalDateTime? =
        runCatching { kotlinx.datetime.LocalDateTime.parse(s) }.getOrNull()
            ?: runCatching { kotlinx.datetime.LocalDateTime.parse(s.replace(' ', 'T')) }.getOrNull()

    // 1. due_datetime (preferred for timed todos)
    val dtFromDueDatetime = dueDatetime?.let { parseInstant(it) ?: parseLocalDateTime(it) }
    if (dtFromDueDatetime != null) {
        val dueDate = LocalDate(dtFromDueDatetime.year, dtFromDueDatetime.month.number, dtFromDueDatetime.day)
        return AgendaItem.Todo(
            id = itemId,
            title = summary,
            description = description ?: "",
            year = dtFromDueDatetime.year,
            month = dtFromDueDatetime.month.number,
            day = dtFromDueDatetime.day,
            dueHour = dtFromDueDatetime.hour,
            dueMinute = dtFromDueDatetime.minute,
            isAllDay = false,
            hasDueDate = true,
            isCompleted = isCompleted,
            isOverdue = !isCompleted && dueDate < today,
            entityId = entityId,
            uid = itemUid,
        )
    }

    // 2. due field — try datetime parse first (some integrations store datetime here)
    val dueStr = due
    if (dueStr != null) {
        val dtFromDue = parseInstant(dueStr) ?: parseLocalDateTime(dueStr)
        if (dtFromDue != null) {
            val dueDate = LocalDate(dtFromDue.year, dtFromDue.month.number, dtFromDue.day)
            return AgendaItem.Todo(
                id = itemId,
                title = summary,
                description = description ?: "",
                year = dtFromDue.year,
                month = dtFromDue.month.number,
                day = dtFromDue.day,
                dueHour = dtFromDue.hour,
                dueMinute = dtFromDue.minute,
                isAllDay = false,
                hasDueDate = true,
                isCompleted = isCompleted,
                isOverdue = !isCompleted && dueDate < today,
                entityId = entityId,
                uid = itemUid,
            )
        }

        // 3. due field as date-only
        val dateFromDue = runCatching { LocalDate.parse(dueStr) }.getOrNull()
        if (dateFromDue != null) {
            return AgendaItem.Todo(
                id = itemId,
                title = summary,
                description = description ?: "",
                year = dateFromDue.year,
                month = dateFromDue.month.number,
                day = dateFromDue.day,
                isAllDay = true,
                hasDueDate = true,
                isCompleted = isCompleted,
                isOverdue = !isCompleted && dateFromDue < today,
                entityId = entityId,
                uid = itemUid,
            )
        }

        // due string present but unparseable — log and fall through to today
        Logger.e("HomeAssistantRepository", "Unparseable due string '$dueStr' for todo '$summary', pinning to today")
    }

    // 4. No due date (or unparseable) — pin to today for storage, but keep it out of calendar views.
    return AgendaItem.Todo(
        id = itemId,
        title = summary,
        description = description ?: "",
        year = today.year,
        month = today.month.number,
        day = today.day,
        isAllDay = true,
        hasDueDate = false,
        isCompleted = isCompleted,
        isOverdue = false,
        entityId = entityId,
        uid = itemUid,
    )
}

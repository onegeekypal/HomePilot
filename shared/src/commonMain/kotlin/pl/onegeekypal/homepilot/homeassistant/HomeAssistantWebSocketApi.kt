package pl.onegeekypal.homepilot.homeassistant

import io.ktor.client.HttpClient
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.ws
import io.ktor.http.URLProtocol
import io.ktor.serialization.kotlinx.json.json
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.yield
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import pl.onegeekypal.homepilot.Logger
import pl.onegeekypal.homepilot.homeassistant.dataModels.AreaInfo
import pl.onegeekypal.homepilot.homeassistant.dataModels.ConnectionState
import pl.onegeekypal.homepilot.homeassistant.dataModels.CurrentUser
import pl.onegeekypal.homepilot.homeassistant.dataModels.DeviceRegistryEntry
import pl.onegeekypal.homepilot.homeassistant.dataModels.EntityRegistryEntry
import pl.onegeekypal.homepilot.homeassistant.dataModels.EntityState
import pl.onegeekypal.homepilot.homeassistant.dataModels.EntityStateChange
import pl.onegeekypal.homepilot.homeassistant.dataModels.HAAuthMessage
import pl.onegeekypal.homepilot.homeassistant.dataModels.HAEventMessage
import pl.onegeekypal.homepilot.homeassistant.dataModels.HAEventWrapper
import pl.onegeekypal.homepilot.homeassistant.dataModels.HATodoItem
import kotlin.concurrent.Volatile
import kotlin.time.Clock

internal interface WebSocketLog {
    fun d(
        tag: String,
        message: String,
    )

    fun e(
        tag: String,
        message: String,
    )
}

private object PlatformWebSocketLog : WebSocketLog {
    override fun d(
        tag: String,
        message: String,
    ) = Logger.d(tag, message)

    override fun e(
        tag: String,
        message: String,
    ) = Logger.e(tag, message)
}

/**
 * Repository responsible for managing the WebSocket connection with Home Assistant,
 * handling authentication, subscriptions, event processing, and disconnecting.
 *
 * Emits explicit entity upsert/removal events while retaining the current state snapshot.
 */
internal class HomeAssistantWebSocketApi(
    private val _scope: CoroutineScope,
    private val host: String,
    private val port: Int,
    private val isSecure: Boolean,
    private val _connectionState: MutableStateFlow<ConnectionState>?,
    httpClientProvided: HttpClient? = null,
    /**
     * Returns the current Bearer access token. Called each time a WebSocket session authenticates,
     * so a freshly-refreshed token is always used on reconnect.
     */
    private val tokenProvider: () -> String? = { null },
    /**
     * Called when Home Assistant responds with `auth_invalid`. Should attempt a silent token
     * refresh and return `true` if a new access token was obtained (triggering a reconnect),
     * or `false` if the refresh failed (in which case reauthentication is required).
     *
     * Only used for the long-lived main WebSocket session; short-lived registry / state fetch
     * sessions do not participate in the refresh flow.
     */
    private val onAuthInvalid: (suspend () -> Boolean)? = null,
    private val log: WebSocketLog = PlatformWebSocketLog,
    private val onInvalidToken: (suspend (String?) -> Boolean)? = null,
) {
    // Use the shared HAJson configuration created in Serialization.kt
    private val json = HAJson

    private suspend fun openSocket(block: suspend DefaultClientWebSocketSession.() -> Unit) {
        httpClient.ws(
            host = host,
            port = port,
            path = "/api/websocket",
            request = { url.protocol = if (isSecure) URLProtocol.WSS else URLProtocol.WS },
            block = block,
        )
    }

    companion object {
        private const val REGISTRY_FETCH_TIMEOUT_MS = 6_000L
        private const val INITIAL_STATES_FETCH_TIMEOUT_MS = 6_000L
        private const val CURRENT_USER_FETCH_TIMEOUT_MS = 4_000L
        internal val RECONNECT_DELAYS_MS = listOf(1_000L, 2_000L, 5_000L, 10_000L, 30_000L)
    }

    // Centralized HttpClient instance for reuse. If none provided, create one with defaults.
    private val httpClient: HttpClient =
        httpClientProvided ?: HttpClient(provideHttpClientEngine()) {
            followRedirects = false
            install(ContentNegotiation) {
                // Use our configured Json instance.
                json(json)
            }
            install(WebSockets)
        }

    // Request ID generator.
    private var currentRequestId = 1

    private fun nextRequestId(): Int = currentRequestId++ // Consider AtomicInteger if needed.

    // Hold a reference to the active WebSocket session.
    @Volatile
    private var session: DefaultClientWebSocketSession? = null

    @Volatile
    private var keepConnected = false

    @Volatile
    private var connectionJob: Job? = null
    private val connectionStartMutex = Mutex()

    /**
     * Set to `true` by [authenticate] when `auth_invalid` was received AND a token refresh
     * succeeded. The [openWebSocketSessionImpl] finally-block uses this flag to kick off one
     * reconnect attempt with the freshly refreshed token.
     *
     * Written only inside [authenticate] and read/reset only inside [openWebSocketSessionImpl],
     * which are both called from the same sequential coroutine, so @Volatile visibility is
     * sufficient to prevent the stale-read concern across threads.
     */
    @Volatile
    private var shouldReconnectAfterTokenRefresh = false

    private val _entityStateChanges = MutableSharedFlow<EntityStateChange>(extraBufferCapacity = 64)
    val entityStateChanges: SharedFlow<EntityStateChange> = _entityStateChanges.asSharedFlow()

    private val _allEntities: MutableStateFlow<List<EntityState>> = MutableStateFlow(emptyList())
    val allEntities: StateFlow<List<EntityState>> = _allEntities.asStateFlow()
    private val _liveEntitySnapshot = MutableStateFlow(LiveEntitySnapshot())
    val liveEntitySnapshot: StateFlow<LiveEntitySnapshot> = _liveEntitySnapshot.asStateFlow()
    private val _connectionEpoch = MutableStateFlow(0L)
    val connectionEpoch: StateFlow<Long> = _connectionEpoch.asStateFlow()
    private val _connectedEpoch = MutableStateFlow(0L)
    val connectedEpoch: StateFlow<Long> = _connectedEpoch.asStateFlow()
    private val _coreConfigRevision = MutableStateFlow(0L)
    val coreConfigRevision: StateFlow<Long> = _coreConfigRevision.asStateFlow()
    private var initialStatesJob: Job? = null
    private val entityStateMutex = Mutex()
    private val snapshotMutex = Mutex()
    private var snapshotPending = false
    private val changesDuringSnapshot = mutableMapOf<String, EntityStateChange>()

    private val _registrySyncState = MutableStateFlow(RegistrySyncState())
    val registrySyncState: StateFlow<RegistrySyncState> = _registrySyncState.asStateFlow()
    private val _registrySnapshot = MutableStateFlow(RegistrySnapshot())
    val registrySnapshot: StateFlow<RegistrySnapshot> = _registrySnapshot.asStateFlow()
    private val registryBatchMutex = Mutex()
    private var registryRefreshJob: Job? = null
    private var registryRefreshRequested = false

    fun requestRegistryRefresh() {
        registryRefreshRequested = true
        if (registryRefreshJob?.isActive == true) return
        registryRefreshJob =
            _scope.launch {
                do {
                    registryRefreshRequested = false
                    fetchRegistries()
                } while (registryRefreshRequested)
            }
    }

    suspend fun fetchRegistries() =
        registryBatchMutex.withLock {
            val epoch = _connectionEpoch.value
            _registrySnapshot.update { it.copy(isRefreshing = true, connectionEpoch = epoch) }
            try {
                val areasReceived = fetchAreaRegistry()
                val devicesReceived = fetchDeviceRegistry()
                val entitiesReceived = fetchEntityRegistry()
                if (_connectionEpoch.value != epoch) return@withLock
                if (areasReceived && devicesReceived && entitiesReceived) {
                    _registrySnapshot.value =
                        RegistrySnapshot(
                            areas = _areas.value,
                            devices = _devices.value,
                            entities = _entities.value,
                            hasCompleted = true,
                            connectionEpoch = epoch,
                        )
                } else {
                    _registrySnapshot.update {
                        it.copy(
                            isRefreshing = false,
                            error = "Could not load all room and device information. Reconnect to retry.",
                        )
                    }
                }
            } finally {
                if (_connectionEpoch.value == epoch) _registrySnapshot.update { it.copy(isRefreshing = false) }
            }
        }

    private fun registryStarted(name: String) {
        _registrySyncState.update { it.copy(pending = it.pending + name) }
    }

    private fun registryFinished(
        name: String,
        received: Boolean,
    ) {
        _registrySyncState.update {
            it.copy(
                pending = it.pending - name,
                failures =
                    if (received) {
                        it.failures - name
                    } else {
                        it.failures +
                            name
                    },
            )
        }
    }

    // StateFlow for Area Registry
    private val _areas: MutableStateFlow<List<AreaInfo>> = MutableStateFlow(emptyList())
    val areas: StateFlow<List<AreaInfo>> = _areas.asStateFlow()

    // StateFlow for Device Registry
    private val _devices: MutableStateFlow<List<DeviceRegistryEntry>> = MutableStateFlow(emptyList())
    val devices: StateFlow<List<DeviceRegistryEntry>> = _devices.asStateFlow()

    // StateFlow for Entity Registry
    private val _entities: MutableStateFlow<List<EntityRegistryEntry>> = MutableStateFlow(emptyList())
    val entities: StateFlow<List<EntityRegistryEntry>> = _entities.asStateFlow()

    /**
     * Extension function to receive a text frame from the WebSocket.
     */
    private suspend fun DefaultClientWebSocketSession.receiveTextFrame(): String? {
        val frame = incoming.receiveCatching().getOrNull() as? Frame.Text
        return frame?.readText()
    }

    /**
     * Authenticates the WebSocket connection with Home Assistant.
     *
     * @param onAuthInvalid Optional callback invoked when HA returns `auth_invalid`.
     *   Returns `true` if a fresh token was obtained (caller should reconnect), `false` otherwise.
     */
    private suspend fun DefaultClientWebSocketSession.authenticate(
        onAuthInvalid: (suspend () -> Boolean)? = null,
    ): Boolean {
        val startedAt = nowMs()
        val firstMessageText = receiveTextFrame() ?: return false
        log.d("HomeAssistantWebSocketApi", "[TIMING] authenticate auth_required received +${elapsedMs(startedAt)}ms")

        val authRequiredMessage =
            try {
                // parse the JSON string into HAAuthMessage
                json.decodeFromString<HAAuthMessage>(firstMessageText)
            } catch (e: Exception) {
                log.e("HomeAssistantWebSocketApi", "Failed to decode authentication request message: ${e.message}")
                return false
            }

        val sentToken = tokenProvider()
        if (authRequiredMessage.type == "auth_required") {
            // Send authentication JSON.
            val authJson =
                buildJsonObject {
                    put("type", "auth")
                    put(
                        "access_token",
                        requireNotNull(sentToken) {
                            "HomeAssistant token is required. Configure the client via the discovery flow."
                        },
                    )
                }
            send(Frame.Text(authJson.toString()))
        } else {
            return false
        }

        // Wait for the post-authentication message.
        val nextMessageText = receiveTextFrame() ?: return false
        log.d("HomeAssistantWebSocketApi", "[TIMING] authenticate auth response received +${elapsedMs(startedAt)}ms")

        val authResultMessage =
            try {
                json.decodeFromString<HAAuthMessage>(nextMessageText)
            } catch (e: Exception) {
                log.e("HomeAssistantWebSocketApi", "Failed to decode authentication result message: ${e.message}")
                return false
            }

        return when (authResultMessage.type) {
            "auth_ok" -> {
                log.d("HomeAssistantWebSocketApi", "[TIMING] authenticate ok in ${elapsedMs(startedAt)}ms")
                true
            }

            "auth_invalid" -> {
                // HA closes the connection after auth_invalid, so we cannot retry within this
                // session. Instead we trigger a token refresh and let the finally-block in
                // openWebSocketSession() schedule a new connection attempt.
                if (onAuthInvalid != null) {
                    val refreshed = onInvalidToken?.invoke(sentToken) ?: onAuthInvalid.invoke()
                    if (refreshed) shouldReconnectAfterTokenRefresh = true
                }
                false
            }

            else -> {
                false
            }
        }
    }

    /**
     * Core, suspending implementation that opens a WebSocket and processes messages until closed.
     *
     * @param propagateAuthInvalid When `true` the [onAuthInvalid] callback is forwarded to
     *   [authenticate] so a failed auth can trigger a token refresh and a one-shot reconnect.
     *   Pass `false` on the reconnect attempt itself to prevent retry loops.
     */
    private suspend fun openWebSocketSessionImpl(propagateAuthInvalid: Boolean): Boolean {
        val startedAt = nowMs()
        var connected = false
        val epoch = _connectionEpoch.value + 1
        _connectionEpoch.value = epoch
        _connectedEpoch.value = 0L
        initialStatesJob?.cancel()
        registryRefreshJob?.cancel()
        _liveEntitySnapshot.update {
            it.copy(
                hasCompleted = false,
                isRefreshing = true,
                error = null,
                connectionEpoch = epoch,
            )
        }
        _registrySnapshot.update {
            it.copy(
                hasCompleted = false,
                isRefreshing = true,
                error = null,
                connectionEpoch = epoch,
            )
        }
        log.d(
            "HomeAssistantWebSocketApi",
            "[TIMING] openWebSocketSession start propagateAuthInvalid=$propagateAuthInvalid",
        )
        shouldReconnectAfterTokenRefresh = false
        _connectionState?.value = ConnectionState.Connecting
        try {
            openSocket {
                session = this
                log.d("HomeAssistantWebSocketApi", "[TIMING] main websocket opened +${elapsedMs(startedAt)}ms")

                val authCallback = if (propagateAuthInvalid) this@HomeAssistantWebSocketApi.onAuthInvalid else null
                if (!authenticate(onAuthInvalid = authCallback)) {
                    if (!propagateAuthInvalid) {
                        // Second consecutive auth_invalid — the fresh token is also rejected.
                        // Notify the repository so it can surface the reauth dialog.
                        onAuthInvalid?.invoke()
                    }
                    _connectionState?.value =
                        ConnectionState.Error(
                            IllegalStateException(
                                if (propagateAuthInvalid) {
                                    "Authentication failed"
                                } else {
                                    "Authentication failed after token refresh"
                                },
                            ),
                        )
                    return@openSocket
                }

                _connectionState?.value = ConnectionState.DataLoading
                log.d(
                    "HomeAssistantWebSocketApi",
                    "[TIMING] main websocket authenticated +${elapsedMs(startedAt)}ms",
                )
                subscribeToEvent("state_changed")
                val revision = _coreConfigRevision.value
                initialStatesJob = _scope.launch { fetchAllStatesOnce(epoch, revision) }
                subscribeToEvent("area_registry_updated")
                subscribeToEvent("device_registry_updated")
                subscribeToEvent("entity_registry_updated")
                subscribeToEvent("core_config_updated")
                if (_connectionEpoch.value != epoch) return@openSocket
                requestRegistryRefresh()
                _connectedEpoch.value = epoch
                _connectionState?.value = ConnectionState.Connected
                connected = true
                log.d(
                    "HomeAssistantWebSocketApi",
                    "[TIMING] main websocket subscribed/connected +${elapsedMs(startedAt)}ms",
                )

                for (frame in incoming) {
                    if (_connectionEpoch.value != epoch) break
                    val text = (frame as? Frame.Text)?.readText() ?: continue
                    handleIncomingJson(text)
                }
            }
        } catch (ex: CancellationException) {
            throw ex
        } catch (ex: Exception) {
            log.e(
                "HomeAssistantWebSocketApi",
                "[TIMING] openWebSocketSession failed after ${elapsedMs(startedAt)}ms: ${ex.message}",
            )
            if (_connectionEpoch.value == epoch) _connectionState?.value = ConnectionState.Error(ex)
        } finally {
            if (_connectionEpoch.value == epoch) {
                initialStatesJob?.cancel()
                _connectedEpoch.value = 0L
                session = null
                _connectionState?.value = ConnectionState.Disconnected
            }
            log.d(
                "HomeAssistantWebSocketApi",
                "[TIMING] openWebSocketSession finished after ${elapsedMs(startedAt)}ms",
            )
            // If auth_invalid triggered a successful token refresh, reconnect once with the new
            // token. The flag is only ever read and written from this single coroutine, so a
            // plain boolean is sufficient to ensure at most one reconnect fires.
            if (_connectionEpoch.value == epoch && propagateAuthInvalid && shouldReconnectAfterTokenRefresh) {
                shouldReconnectAfterTokenRefresh = false
                connected = openWebSocketSessionImpl(propagateAuthInvalid = false) || connected
            }
        }
        return connected
    }

    /**
     * Opens the primary, long-lived WebSocket session. Participates in the token-refresh /
     * reconnect flow via [onAuthInvalid].
     */
    private suspend fun openWebSocketSession() = openWebSocketSessionImpl(propagateAuthInvalid = true)

    /**
     * Non-blocking helper: launches the connection logic in the provided scope.
     */
    fun connectAndSubscribe() {
        startConnection(force = false)
    }

    /** Cancels any pending retry and starts a fresh five-attempt reconnect sequence immediately. */
    fun reconnectNow() {
        startConnection(force = true)
    }

    private fun startConnection(force: Boolean) {
        keepConnected = true
        if (!connectionStartMutex.tryLock()) return
        try {
            if (!force && connectionJob?.isActive == true) return
            val previousJob = connectionJob.takeIf { force }
            connectionJob =
                _scope.launch {
                    previousJob?.cancelAndJoin()
                    superviseHomeAssistantConnection(
                        connect = ::openWebSocketSession,
                        shouldContinue = { keepConnected },
                    )
                }
        } finally {
            connectionStartMutex.unlock()
        }
    }

    /**
     * Suspends until the WebSocket session is opened, authenticated and subscribed.
     */
    suspend fun connectAndSubscribeSuspend() {
        openWebSocketSession()
    }

    /**
     * Disconnects from the Home Assistant WebSocket by closing the active session asynchronously.
     * This does not wait for the session teardown; use [disconnectAndAwait] to wait.
     */
    fun disconnect() {
        keepConnected = false
        _connectedEpoch.value = 0L
        initialStatesJob?.cancel()
        registryRefreshJob?.cancel()
        connectionJob?.cancel()
        connectionJob = null
        _scope.launch {
            session?.let { ws ->
                try {
                    ws.close() // Use default close reason; customize if needed.
                } catch (e: Exception) {
                    log.e("HomeAssistantWebSocketApi", "Error closing WebSocket connection: ${e.message}")
                }
            }
        }
    }

    /**
     * Close the active session and suspend until the repository reports disconnected (or timeout).
     */
    suspend fun disconnectAndAwait(timeoutMs: Long = 5_000L) {
        keepConnected = false
        _connectedEpoch.value = 0L
        initialStatesJob?.cancel()
        registryRefreshJob?.cancel()
        val activeConnectionJob = connectionJob
        connectionJob = null
        activeConnectionJob?.cancel()
        session?.let { ws ->
            try {
                ws.close()
            } catch (e: Exception) {
                log.e(
                    "HomeAssistantWebSocketApi",
                    "Error closing WebSocket connection in disconnectAndAwait: ${e.message}",
                )
            }
        }
        // Wait until session becomes null or connection state becomes Disconnected
        withTimeoutOrNull(timeoutMs) {
            activeConnectionJob?.join()
            while (true) {
                if (session == null || _connectionState?.value is ConnectionState.Disconnected) return@withTimeoutOrNull
                yield()
            }
        }
    }

    /**
     * Subscribes to a given event type on the WebSocket connection.
     */
    private suspend fun DefaultClientWebSocketSession.subscribeToEvent(eventType: String) {
        val subscribeJson =
            buildJsonObject {
                put("id", nextRequestId())
                put("type", "subscribe_events")
                put("event_type", eventType)
            }
        send(Frame.Text(subscribeJson.toString()))
    }

    /**
     * Processes an incoming JSON message and updates the devices map for state_changed events.
     */
    private suspend fun handleIncomingJson(jsonText: String) {
        try {
            val eventType =
                Json
                    .parseToJsonElement(
                        jsonText,
                    ).jsonObject["event"]
                    ?.jsonObject
                    ?.get("event_type")
                    ?.jsonPrimitive
                    ?.content
            if (eventType in setOf("area_registry_updated", "device_registry_updated", "entity_registry_updated")) {
                requestRegistryRefresh()
                return
            }
            if (eventType == "core_config_updated") {
                refreshOverviewTemperatureContext()
                return
            }
            parseHomeAssistantEvent(jsonText)?.let { change ->
                entityStateMutex.withLock {
                    if (snapshotPending) changesDuringSnapshot[change.entityId] = change
                    _allEntities.value = _allEntities.value.applying(change)
                    _liveEntitySnapshot.update { it.copy(states = _allEntities.value) }
                }
                _entityStateChanges.emit(change)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            log.e("HomeAssistantWebSocketApi", "Failed to handle incoming JSON event: ${e.message}")
        }
    }

    fun refreshOverviewTemperatureContext() {
        val epoch = _connectionEpoch.value
        if (_connectedEpoch.value != epoch) return
        val revision = _coreConfigRevision.value + 1
        _liveEntitySnapshot.update { it.copy(hasCompleted = false, isRefreshing = true, configRevision = revision) }
        _coreConfigRevision.value = revision
        initialStatesJob?.cancel()
        initialStatesJob = _scope.launch { fetchAllStatesOnce(epoch, revision) }
    }

    /**
     * Parses an incoming JSON message and returns a [EntityState] if it contains a state_changed event.
     *
     * Only messages with `"type": "event"` carry an [HAEventWrapper]; all other message types
     * (result, pong, auth_ok, etc.) are silently ignored. This avoids noisy serialization
     * errors when HA sends non-event messages on the same WebSocket connection.
     */
    private fun parseHomeAssistantEvent(jsonText: String): EntityStateChange? {
        return try {
            val element = Json.parseToJsonElement(jsonText)
            val type = element.jsonObject["type"]?.jsonPrimitive?.content
            if (type != "event") return null // not an event message — ignore silently
            val wrapper = json.decodeFromString<HAEventWrapper>(jsonText)
            when (val event = wrapper.event) {
                is HAEventMessage.StateChanged -> {
                    event.data.newState?.let(EntityStateChange::Upsert)
                        ?: EntityStateChange.Remove(event.data.entityId)
                }
            }
        } catch (e: Exception) {
            log.e("HomeAssistantWebSocketApi", "Failed to parse Home Assistant event: ${e.message}")
            null
        }
    }

    /**
     * Suspends and fetches all entity states once using a short-lived WebSocket session.
     * This is used to obtain the initial list of all entities without relying on the REST API.
     *
     * Additionally, populate the internal `_allEntities` StateFlow.
     */

    internal suspend fun fetchAllStatesOnce(
        epoch: Long,
        configRevision: Long,
    ) = snapshotMutex.withLock {
        if (_connectionEpoch.value != epoch || _coreConfigRevision.value != configRevision) return@withLock
        _liveEntitySnapshot.update {
            it.copy(isRefreshing = true, connectionEpoch = epoch, configRevision = configRevision)
        }
        val startedAt = nowMs()
        log.d("HomeAssistantWebSocketApi", "[TIMING] fetchAllStatesOnce start")
        entityStateMutex.withLock {
            changesDuringSnapshot.clear()
            snapshotPending = true
        }
        val requestId = nextRequestId()
        val results = mutableListOf<EntityState>()
        var received = false
        var cancelled = false

        try {
            val completed =
                withTimeoutOrNull(INITIAL_STATES_FETCH_TIMEOUT_MS) {
                    openSocket {
                        // Short-lived session — no auth_invalid callback; just returns false on failure.
                        if (!authenticate()) return@openSocket
                        log.d(
                            "HomeAssistantWebSocketApi",
                            "[TIMING] fetchAllStatesOnce authenticated +${elapsedMs(startedAt)}ms",
                        )

                        // Send the get_states request.
                        val requestJson =
                            buildJsonObject {
                                put("id", requestId)
                                put("type", "get_states")
                            }
                        send(Frame.Text(requestJson.toString()))

                        // Listen until we receive the result for our request id.
                        for (frame in incoming) {
                            val text = (frame as? Frame.Text)?.readText() ?: continue
                            try {
                                val element: JsonElement = Json.parseToJsonElement(text)
                                val obj = element.jsonObject
                                val idElem = obj["id"]?.jsonPrimitive?.content?.toIntOrNull()
                                val typeElem = obj["type"]?.jsonPrimitive?.content
                                if (idElem == requestId && typeElem == "result") {
                                    if (obj["success"]?.jsonPrimitive?.content != "true") break
                                    val resultElement = obj["result"] ?: break
                                    val decoded: List<EntityState> = json.decodeFromJsonElement(resultElement)
                                    results.addAll(decoded)
                                    received = true
                                    log.d(
                                        "HomeAssistantWebSocketApi",
                                        "[TIMING] fetchAllStatesOnce decoded size=${decoded.size}",
                                    )
                                    break
                                }
                            } catch (e: Exception) {
                                log.e(
                                    "HomeAssistantWebSocketApi",
                                    "Failed to parse fetchAllStatesOnce frame: ${e.message}",
                                )
                            }
                        }
                    }
                }
            if (completed == null) {
                received = false
                log.e(
                    "HomeAssistantWebSocketApi",
                    "[TIMING] fetchAllStatesOnce timed out after ${elapsedMs(startedAt)}ms",
                )
            }
        } catch (e: CancellationException) {
            received = false
            cancelled = true
            throw e
        } catch (e: Exception) {
            received = false
            log.e(
                "HomeAssistantWebSocketApi",
                "[TIMING] Failed to fetch initial entity states after ${elapsedMs(startedAt)}ms: ${e.message}",
            )
        } finally {
            withContext(NonCancellable) {
                entityStateMutex.withLock {
                    if (_connectionEpoch.value == epoch && _coreConfigRevision.value == configRevision) {
                        if (received) {
                            _allEntities.value =
                                changesDuringSnapshot.values.fold(results.toList()) { states, change ->
                                    states.applying(change)
                                }
                            _liveEntitySnapshot.value =
                                LiveEntitySnapshot(
                                    states = _allEntities.value,
                                    hasCompleted = true,
                                    connectionEpoch = epoch,
                                    configRevision = configRevision,
                                )
                        } else {
                            _liveEntitySnapshot.update {
                                it.copy(
                                    isRefreshing = false,
                                    error =
                                        if (cancelled) {
                                            it.error
                                        } else {
                                            "Could not load device states. Reconnect to retry."
                                        },
                                )
                            }
                        }
                    }
                    snapshotPending = false
                    changesDuringSnapshot.clear()
                }
            }
        }
        log.d(
            "HomeAssistantWebSocketApi",
            "[TIMING] fetchAllStatesOnce emitted size=${results.size} total=${elapsedMs(startedAt)}ms",
        )
    }

    /**
     * Fetches the Area Registry from Home Assistant via websocket.
     * Uses the config/area_registry/list command.
     */
    private suspend fun fetchAreaRegistry(): Boolean {
        val startedAt = nowMs()
        log.d("HomeAssistantWebSocketApi", "[TIMING] fetchAreaRegistry start")
        val requestId = nextRequestId()
        val results = mutableListOf<AreaInfo>()
        var received = false
        registryStarted("area")

        try {
            val completed =
                withTimeoutOrNull(REGISTRY_FETCH_TIMEOUT_MS) {
                    openSocket {
                        if (!authenticate()) return@openSocket
                        log.d(
                            "HomeAssistantWebSocketApi",
                            "[TIMING] fetchAreaRegistry authenticated +${elapsedMs(startedAt)}ms",
                        )

                        val requestJson =
                            buildJsonObject {
                                put("id", requestId)
                                put("type", "config/area_registry/list")
                            }
                        send(Frame.Text(requestJson.toString()))

                        for (frame in incoming) {
                            val text = (frame as? Frame.Text)?.readText() ?: continue
                            try {
                                val element: JsonElement = Json.parseToJsonElement(text)
                                val obj = element.jsonObject
                                val idElem = obj["id"]?.jsonPrimitive?.content?.toIntOrNull()
                                val typeElem = obj["type"]?.jsonPrimitive?.content
                                if (idElem == requestId && typeElem == "result") {
                                    val resultElement = obj["result"] ?: break
                                    val decoded: List<AreaInfo> = json.decodeFromJsonElement(resultElement)
                                    results.addAll(decoded)
                                    received = true
                                    log.d(
                                        "HomeAssistantWebSocketApi",
                                        "[TIMING] fetchAreaRegistry result decoded size=${decoded.size} +${elapsedMs(
                                            startedAt,
                                        )}ms",
                                    )
                                    break
                                }
                            } catch (e: Exception) {
                                // Log parsing errors for debugging
                                log.e(
                                    "HomeAssistantWebSocketApi",
                                    "Failed to parse area registry response: ${e.message}",
                                )
                            }
                        }
                    }
                }
            if (completed == null) {
                log.e(
                    "HomeAssistantWebSocketApi",
                    "[TIMING] fetchAreaRegistry timed out after ${elapsedMs(startedAt)}ms",
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Log or handle connection errors
            log.e(
                "HomeAssistantWebSocketApi",
                "[TIMING] Failed to fetch area registry after ${elapsedMs(startedAt)}ms: ${e.message}",
            )
        }

        if (received) _areas.value = results
        registryFinished("area", received)
        log.d(
            "HomeAssistantWebSocketApi",
            "[TIMING] fetchAreaRegistry emitted size=${results.size} total=${elapsedMs(startedAt)}ms",
        )
        return received
    }

    /**
     * Fetches the Device Registry from Home Assistant via websocket.
     * Uses the config/device_registry/list command.
     */
    private suspend fun fetchDeviceRegistry(): Boolean {
        val startedAt = nowMs()
        log.d("HomeAssistantWebSocketApi", "[TIMING] fetchDeviceRegistry start")
        val requestId = nextRequestId()
        val results = mutableListOf<DeviceRegistryEntry>()
        var received = false
        registryStarted("device")

        try {
            val completed =
                withTimeoutOrNull(REGISTRY_FETCH_TIMEOUT_MS) {
                    openSocket {
                        if (!authenticate()) return@openSocket
                        log.d(
                            "HomeAssistantWebSocketApi",
                            "[TIMING] fetchDeviceRegistry authenticated +${elapsedMs(startedAt)}ms",
                        )

                        val requestJson =
                            buildJsonObject {
                                put("id", requestId)
                                put("type", "config/device_registry/list")
                            }
                        send(Frame.Text(requestJson.toString()))

                        for (frame in incoming) {
                            val text = (frame as? Frame.Text)?.readText() ?: continue
                            try {
                                val element: JsonElement = Json.parseToJsonElement(text)
                                val obj = element.jsonObject
                                val idElem = obj["id"]?.jsonPrimitive?.content?.toIntOrNull()
                                val typeElem = obj["type"]?.jsonPrimitive?.content
                                if (idElem == requestId && typeElem == "result") {
                                    val resultElement = obj["result"] ?: break
                                    val decoded: List<DeviceRegistryEntry> = json.decodeFromJsonElement(resultElement)
                                    results.addAll(decoded)
                                    received = true
                                    log.d(
                                        "HomeAssistantWebSocketApi",
                                        "[TIMING] fetchDeviceRegistry result decoded size=${decoded.size} +${elapsedMs(
                                            startedAt,
                                        )}ms",
                                    )
                                    break
                                }
                            } catch (e: Exception) {
                                log.e(
                                    "HomeAssistantWebSocketApi",
                                    "Failed to parse fetchDeviceRegistry frame: ${e.message}",
                                )
                            }
                        }
                    }
                }
            if (completed == null) {
                log.e(
                    "HomeAssistantWebSocketApi",
                    "[TIMING] fetchDeviceRegistry timed out after ${elapsedMs(startedAt)}ms",
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Log or handle connection errors
            log.e(
                "HomeAssistantWebSocketApi",
                "[TIMING] Failed to fetch device registry after ${elapsedMs(startedAt)}ms: ${e.message}",
            )
        }

        if (received) _devices.value = results
        registryFinished("device", received)
        log.d(
            "HomeAssistantWebSocketApi",
            "[TIMING] fetchDeviceRegistry emitted size=${results.size} total=${elapsedMs(startedAt)}ms",
        )
        return received
    }

    /**
     * Fetches the Entity Registry from Home Assistant via websocket.
     * Uses the config/entity_registry/list command.
     */
    private suspend fun fetchEntityRegistry(): Boolean {
        val startedAt = nowMs()
        log.d("HomeAssistantWebSocketApi", "[TIMING] fetchEntityRegistry start")
        val requestId = nextRequestId()
        val results = mutableListOf<EntityRegistryEntry>()
        var received = false
        registryStarted("entity")

        try {
            val completed =
                withTimeoutOrNull(REGISTRY_FETCH_TIMEOUT_MS) {
                    openSocket {
                        if (!authenticate()) return@openSocket
                        log.d(
                            "HomeAssistantWebSocketApi",
                            "[TIMING] fetchEntityRegistry authenticated +${elapsedMs(startedAt)}ms",
                        )

                        val requestJson =
                            buildJsonObject {
                                put("id", requestId)
                                put("type", "config/entity_registry/list")
                            }
                        send(Frame.Text(requestJson.toString()))

                        for (frame in incoming) {
                            val text = (frame as? Frame.Text)?.readText() ?: continue
                            try {
                                val element: JsonElement = Json.parseToJsonElement(text)
                                val obj = element.jsonObject
                                val idElem = obj["id"]?.jsonPrimitive?.content?.toIntOrNull()
                                val typeElem = obj["type"]?.jsonPrimitive?.content
                                if (idElem == requestId && typeElem == "result") {
                                    val resultElement = obj["result"] ?: break
                                    val decoded: List<EntityRegistryEntry> = json.decodeFromJsonElement(resultElement)
                                    results.addAll(decoded)
                                    received = true
                                    log.d(
                                        "HomeAssistantWebSocketApi",
                                        "[TIMING] fetchEntityRegistry result decoded size=${decoded.size} +${elapsedMs(
                                            startedAt,
                                        )}ms",
                                    )
                                    break
                                }
                            } catch (e: Exception) {
                                log.e(
                                    "HomeAssistantWebSocketApi",
                                    "Failed to parse fetchEntityRegistry frame: ${e.message}",
                                )
                            }
                        }
                    }
                }
            if (completed == null) {
                log.e(
                    "HomeAssistantWebSocketApi",
                    "[TIMING] fetchEntityRegistry timed out after ${elapsedMs(startedAt)}ms",
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Log or handle connection errors
            log.e(
                "HomeAssistantWebSocketApi",
                "[TIMING] Failed to fetch entity registry after ${elapsedMs(startedAt)}ms: ${e.message}",
            )
        }

        if (received) _entities.value = results
        registryFinished("entity", received)
        log.d(
            "HomeAssistantWebSocketApi",
            "[TIMING] fetchEntityRegistry emitted size=${results.size} total=${elapsedMs(startedAt)}ms",
        )
        return received
    }

    /**
     * Fetches the currently authenticated user from Home Assistant via a short-lived
     * WebSocket session using the `auth/current_user` command.
     *
     * @return [CurrentUser] on success, or `null` if the request fails or times out.
     */
    suspend fun fetchCurrentUser(): CurrentUser? {
        val startedAt = nowMs()
        log.d("HomeAssistantWebSocketApi", "[TIMING] fetchCurrentUser start")
        val requestId = nextRequestId()
        var result: CurrentUser? = null

        try {
            val completed =
                withTimeoutOrNull(REGISTRY_FETCH_TIMEOUT_MS) {
                    openSocket {
                        if (!authenticate()) return@openSocket
                        log.d(
                            "HomeAssistantWebSocketApi",
                            "[TIMING] fetchCurrentUser authenticated +${elapsedMs(startedAt)}ms",
                        )

                        val requestJson =
                            buildJsonObject {
                                put("id", requestId)
                                put("type", "auth/current_user")
                            }
                        send(Frame.Text(requestJson.toString()))

                        for (frame in incoming) {
                            val text = (frame as? Frame.Text)?.readText() ?: continue
                            try {
                                val element: JsonElement = Json.parseToJsonElement(text)
                                val obj = element.jsonObject
                                val idElem = obj["id"]?.jsonPrimitive?.content?.toIntOrNull()
                                val typeElem = obj["type"]?.jsonPrimitive?.content
                                if (idElem == requestId && typeElem == "result") {
                                    val resultElement = obj["result"] ?: break
                                    result = json.decodeFromJsonElement<CurrentUser>(resultElement)
                                    log.d(
                                        "HomeAssistantWebSocketApi",
                                        "[TIMING] fetchCurrentUser decoded +${elapsedMs(startedAt)}ms",
                                    )
                                    break
                                }
                            } catch (e: Exception) {
                                log.e(
                                    "HomeAssistantWebSocketApi",
                                    "Failed to parse fetchCurrentUser frame: ${e.message}",
                                )
                            }
                        }
                    }
                }
            if (completed == null) {
                log.e(
                    "HomeAssistantWebSocketApi",
                    "[TIMING] fetchCurrentUser timed out after ${elapsedMs(startedAt)}ms",
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            log.e(
                "HomeAssistantWebSocketApi",
                "[TIMING] Failed to fetch current user after ${elapsedMs(startedAt)}ms: ${e.message}",
            )
        }

        log.d(
            "HomeAssistantWebSocketApi",
            "[TIMING] fetchCurrentUser done result=${result != null} total=${elapsedMs(startedAt)}ms",
        )
        return result
    }
}

internal suspend fun superviseHomeAssistantConnection(
    connect: suspend () -> Boolean,
    shouldContinue: () -> Boolean,
    retryDelaysMs: List<Long> = HomeAssistantWebSocketApi.RECONNECT_DELAYS_MS,
    wait: suspend (Long) -> Unit = { delay(it) },
) {
    var retryIndex = 0
    while (shouldContinue()) {
        if (connect()) retryIndex = 0
        if (!shouldContinue()) return
        val retryDelay = retryDelaysMs.getOrNull(retryIndex++) ?: return
        wait(retryDelay)
    }
}

private fun nowMs(): Long = Clock.System.now().toEpochMilliseconds()

private fun elapsedMs(startedAt: Long): Long = nowMs() - startedAt

private val EntityStateChange.entityId: String
    get() =
        when (this) {
            is EntityStateChange.Upsert -> state.entityId
            is EntityStateChange.Remove -> entityId
        }

private fun List<EntityState>.applying(change: EntityStateChange): List<EntityState> =
    when (change) {
        is EntityStateChange.Upsert -> {
            val index = indexOfFirst { it.entityId == change.state.entityId }
            if (index < 0) {
                this + change.state
            } else {
                toMutableList().also { it[index] = change.state }
            }
        }

        is EntityStateChange.Remove -> {
            filterNot { it.entityId == change.entityId }
        }
    }

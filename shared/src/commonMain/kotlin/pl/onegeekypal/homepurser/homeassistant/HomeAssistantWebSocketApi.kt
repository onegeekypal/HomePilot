package pl.onegeekypal.homepurser.homeassistant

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
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.yield
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import pl.onegeekypal.homepurser.Logger
import pl.onegeekypal.homepurser.homeassistant.dataModels.AreaInfo
import pl.onegeekypal.homepurser.homeassistant.dataModels.ConnectionState
import pl.onegeekypal.homepurser.homeassistant.dataModels.CurrentUser
import pl.onegeekypal.homepurser.homeassistant.dataModels.DeviceRegistryEntry
import pl.onegeekypal.homepurser.homeassistant.dataModels.EntityRegistryEntry
import pl.onegeekypal.homepurser.homeassistant.dataModels.EntityState
import pl.onegeekypal.homepurser.homeassistant.dataModels.EntityStateChange
import pl.onegeekypal.homepurser.homeassistant.dataModels.HAAuthMessage
import pl.onegeekypal.homepurser.homeassistant.dataModels.HAEventMessage
import pl.onegeekypal.homepurser.homeassistant.dataModels.HAEventWrapper
import pl.onegeekypal.homepurser.homeassistant.dataModels.HATodoItem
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
     * Only used for the long-lived main WebSocket session. Commands normally travel over that
     * session; the one-shot fallback sockets used when it is absent do not participate in the
     * refresh flow.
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
        /** One-shot sockets: the budget covers connect, authentication and the response. */
        private const val ONE_SHOT_COMMAND_TIMEOUT_MS = 6_000L

        /** Main-session commands: the socket is already authenticated, so only the response counts. */
        private const val SHARED_REGISTRY_TIMEOUT_MS = 15_000L
        private const val SHARED_STATES_TIMEOUT_MS = 20_000L
        private const val SHARED_CURRENT_USER_TIMEOUT_MS = 6_000L

        /** Detects half-open connections: without traffic, a dead socket is otherwise only noticed by TCP. */
        internal const val HEARTBEAT_INTERVAL_MS = 30_000L
        internal const val HEARTBEAT_TIMEOUT_MS = 10_000L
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

    // Request ID generator. Callers run on several threads; HA rejects non-increasing ids on a socket.
    private var currentRequestId = 1
    private val requestIdMutex = Mutex()

    private suspend fun nextRequestId(): Int = requestIdMutex.withLock { currentRequestId++ }

    // Hold a reference to the active WebSocket session.
    @Volatile
    private var session: DefaultClientWebSocketSession? = null

    /**
     * Commands are multiplexed over the authenticated main session instead of opening extra
     * sockets. Its [WebSocketCommandRouter.active] session is `null` while connecting,
     * reconnecting, or for probe-only clients that never open a main session.
     */
    private val commands = WebSocketCommandRouter<DefaultClientWebSocketSession>(::nextRequestId)

    /** Frames read by the main reader loop (its only writer). The heartbeat treats new frames as proof of life. */
    @Volatile
    private var framesReceived = 0L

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
        var openedSession: DefaultClientWebSocketSession? = null
        var heartbeat: Job? = null
        val heartbeatAborted = CompletableDeferred<Unit>()
        try {
            openSocket {
                session = this
                openedSession = this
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
                // Only an authenticated socket may carry commands; sending earlier would break the auth handshake.
                commands.activate(this)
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
                heartbeat = startHeartbeat(this, heartbeatAborted)

                for (frame in incoming) {
                    framesReceived++
                    if (_connectionEpoch.value != epoch) break
                    val text = (frame as? Frame.Text)?.readText() ?: continue
                    // Parse each frame once; command results and events share this socket.
                    val message =
                        try {
                            json.parseToJsonElement(text).jsonObject
                        } catch (e: Exception) {
                            log.e("HomeAssistantWebSocketApi", "Failed to parse incoming frame: ${e.message}")
                            continue
                        }
                    if (commands.complete(message)) continue
                    handleIncomingJson(message)
                }
            }
        } catch (ex: CancellationException) {
            // A heartbeat abort cancels only the dead session, not this coroutine: end the session
            // like a dropped socket so the supervisor reconnects. Real cancellation still propagates.
            if (!heartbeatAborted.isCompleted || !currentCoroutineContext().isActive) throw ex
            if (_connectionEpoch.value == epoch) _connectionState?.value = ConnectionState.Error(ex)
        } catch (ex: Exception) {
            log.e(
                "HomeAssistantWebSocketApi",
                "[TIMING] openWebSocketSession failed after ${elapsedMs(startedAt)}ms: ${ex.message}",
            )
            if (_connectionEpoch.value == epoch) _connectionState?.value = ConnectionState.Error(ex)
        } finally {
            heartbeat?.cancel()
            // Cancel this connection's fetches before failing its commands, so a disconnect is not
            // reported as a failed states or registry refresh. The next connection fetches again.
            if (_connectionEpoch.value == epoch) {
                initialStatesJob?.cancel()
                registryRefreshJob?.cancel()
            }
            openedSession?.let { closed -> commands.close(closed) }
            if (_connectionEpoch.value == epoch) {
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
        // Ordered with commands: ids on the main socket must reach HA in increasing order.
        commands.sendOrdered { id ->
            val subscribeJson =
                buildJsonObject {
                    put("id", id)
                    put("type", "subscribe_events")
                    put("event_type", eventType)
                }
            send(Frame.Text(subscribeJson.toString()))
        }
    }

    /**
     * Sends [type] and returns the `result` payload of a successful response, or `null` on an
     * error response, timeout or closed connection.
     *
     * Uses the authenticated main session when there is one; otherwise (while reconnecting, or
     * for a probe-only client that never opened a main session) falls back to a one-shot socket.
     */
    private suspend fun command(
        type: String,
        sharedTimeoutMs: Long,
    ): JsonElement? {
        val shared = commands.active
        val response =
            if (shared != null) {
                commands.request(shared, sharedTimeoutMs) { id ->
                    shared.send(
                        Frame.Text(
                            buildJsonObject {
                                put("id", id)
                                put("type", type)
                            }.toString(),
                        ),
                    )
                }
                    // The session closed mid-request (not a timeout): retry once on a dedicated socket.
                    ?: if (commands.active !== shared) oneShotCommand(type) else null
            } else {
                oneShotCommand(type)
            }
        if (response == null) {
            log.e("HomeAssistantWebSocketApi", "Command $type failed or timed out")
            return null
        }
        if (response["success"]?.jsonPrimitive?.content != "true") return null
        return response["result"]
    }

    /** Opens a dedicated socket for one command, used only when no main session is available. */
    private suspend fun oneShotCommand(type: String): JsonObject? {
        val requestId = nextRequestId()
        var response: JsonObject? = null
        try {
            withTimeoutOrNull(ONE_SHOT_COMMAND_TIMEOUT_MS) {
                openSocket {
                    if (!authenticate()) return@openSocket
                    send(
                        Frame.Text(
                            buildJsonObject {
                                put("id", requestId)
                                put("type", type)
                            }.toString(),
                        ),
                    )
                    for (frame in incoming) {
                        val text = (frame as? Frame.Text)?.readText() ?: continue
                        val message =
                            try {
                                json.parseToJsonElement(text).jsonObject
                            } catch (e: Exception) {
                                log.e("HomeAssistantWebSocketApi", "Failed to parse $type frame: ${e.message}")
                                continue
                            }
                        if (message.isResultFor(requestId)) {
                            response = message
                            break
                        }
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            log.e("HomeAssistantWebSocketApi", "One-shot $type failed: ${e.message}")
        }
        return response
    }

    /**
     * Pings HA on [ws] and aborts it when the connection shows no sign of life, so the supervisor
     * reconnects. Completes [aborted] first so the reader treats the abort as a dropped socket.
     */
    private fun startHeartbeat(
        ws: DefaultClientWebSocketSession,
        aborted: CompletableDeferred<Unit>,
    ): Job =
        _scope.launch {
            superviseHeartbeat(
                ping = {
                    val framesBefore = framesReceived
                    val answered =
                        commands.request(ws, HEARTBEAT_TIMEOUT_MS) { id ->
                            ws.send(
                                Frame.Text(
                                    buildJsonObject {
                                        put("id", id)
                                        put("type", "ping")
                                    }.toString(),
                                ),
                            )
                        } != null
                    heartbeatShowsLife(answered, framesBefore, framesReceived, commands.pendingCount())
                },
                onDead = {
                    log.e("HomeAssistantWebSocketApi", "Heartbeat unanswered; closing connection")
                    aborted.complete(Unit)
                    // Abort rather than close: a graceful close waits for a Close reply a dead peer never sends.
                    ws.cancel(CancellationException("Heartbeat unanswered"))
                },
            )
        }

    private fun JsonObject.isResultFor(requestId: Int): Boolean =
        this["type"]?.jsonPrimitive?.content == "result" &&
            this["id"]?.jsonPrimitive?.content?.toIntOrNull() == requestId

    /**
     * Processes an incoming JSON message and updates the devices map for state_changed events.
     */
    private suspend fun handleIncomingJson(message: JsonObject) {
        try {
            val eventType =
                message["event"]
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
            parseHomeAssistantEvent(message)?.let { change ->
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
    private fun parseHomeAssistantEvent(message: JsonObject): EntityStateChange? {
        return try {
            val type = message["type"]?.jsonPrimitive?.content
            if (type != "event") return null // not an event message — ignore silently
            val wrapper = json.decodeFromJsonElement<HAEventWrapper>(message)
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
     * Suspends and fetches all entity states once (`get_states`), over the main session when
     * connected or a one-shot socket otherwise.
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
        val results = mutableListOf<EntityState>()
        var received = false
        var cancelled = false

        try {
            val result = command("get_states", SHARED_STATES_TIMEOUT_MS)
            if (result != null) {
                val decoded: List<EntityState> = json.decodeFromJsonElement(result)
                results.addAll(decoded)
                received = true
                log.d("HomeAssistantWebSocketApi", "[TIMING] fetchAllStatesOnce decoded size=${decoded.size}")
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

    /** Fetches the area registry (`config/area_registry/list`) into [areas]. */
    private suspend fun fetchAreaRegistry(): Boolean =
        fetchRegistry<AreaInfo>("area", "config/area_registry/list") { _areas.value = it }

    /** Fetches the device registry (`config/device_registry/list`) into [devices]. */
    private suspend fun fetchDeviceRegistry(): Boolean =
        fetchRegistry<DeviceRegistryEntry>("device", "config/device_registry/list") { _devices.value = it }

    /** Fetches the entity registry (`config/entity_registry/list`) into [entities]. */
    private suspend fun fetchEntityRegistry(): Boolean =
        fetchRegistry<EntityRegistryEntry>("entity", "config/entity_registry/list") { _entities.value = it }

    private suspend inline fun <reified T> fetchRegistry(
        name: String,
        type: String,
        publish: (List<T>) -> Unit,
    ): Boolean {
        val startedAt = nowMs()
        registryStarted(name)
        var received = false
        try {
            val result = command(type, SHARED_REGISTRY_TIMEOUT_MS)
            if (result != null) {
                val decoded: List<T> = json.decodeFromJsonElement(result)
                publish(decoded)
                received = true
                log.d(
                    "HomeAssistantWebSocketApi",
                    "[TIMING] $name registry decoded size=${decoded.size} +${elapsedMs(startedAt)}ms",
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            log.e(
                "HomeAssistantWebSocketApi",
                "[TIMING] Failed to fetch $name registry after ${elapsedMs(startedAt)}ms: ${e.message}",
            )
        }
        registryFinished(name, received)
        return received
    }

    /**
     * Fetches the currently authenticated user (`auth/current_user`).
     *
     * Uses the main session when connected; a probe-only client falls back to a one-shot socket.
     *
     * @return [CurrentUser] on success, or `null` if the request fails or times out.
     */
    suspend fun fetchCurrentUser(): CurrentUser? {
        val startedAt = nowMs()
        val user =
            try {
                command("auth/current_user", SHARED_CURRENT_USER_TIMEOUT_MS)
                    ?.let { json.decodeFromJsonElement<CurrentUser>(it) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log.e("HomeAssistantWebSocketApi", "Failed to decode current user: ${e.message}")
                null
            }
        log.d(
            "HomeAssistantWebSocketApi",
            "[TIMING] fetchCurrentUser done result=${user != null} total=${elapsedMs(startedAt)}ms",
        )
        return user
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

/**
 * Whether a heartbeat round shows the connection is alive.
 *
 * A pong queues behind result frames already on the socket, so a slow pong alone is not proof of
 * death: any frame read during the wait, or another command still awaiting its (possibly large)
 * response, keeps the connection. [otherPending] excludes the ping itself.
 */
internal fun heartbeatShowsLife(
    answered: Boolean,
    framesBefore: Long,
    framesAfter: Long,
    otherPending: Int,
): Boolean = answered || framesAfter != framesBefore || otherPending > 0

/**
 * Sends a ping every [intervalMs]; on the first unanswered ping calls [onDead] once and stops.
 * Runs until cancelled with its session.
 */
internal suspend fun superviseHeartbeat(
    ping: suspend () -> Boolean,
    onDead: suspend () -> Unit,
    intervalMs: Long = HomeAssistantWebSocketApi.HEARTBEAT_INTERVAL_MS,
    wait: suspend (Long) -> Unit = { delay(it) },
) {
    while (true) {
        wait(intervalMs)
        if (!ping()) {
            onDead()
            return
        }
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

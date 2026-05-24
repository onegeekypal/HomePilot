package pl.onegeekypal.homepilot.homeassistant

import io.ktor.client.HttpClient
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.ws
import io.ktor.serialization.kotlinx.json.json
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.yield
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import pl.onegeekypal.homepilot.homeassistant.dataModels.AreaInfo
import pl.onegeekypal.homepilot.homeassistant.dataModels.ConnectionState
import pl.onegeekypal.homepilot.homeassistant.dataModels.DeviceRegistryEntry
import pl.onegeekypal.homepilot.homeassistant.dataModels.EntityRegistryEntry
import pl.onegeekypal.homepilot.homeassistant.dataModels.EntityState
import pl.onegeekypal.homepilot.Logger
import pl.onegeekypal.homepilot.homeassistant.dataModels.HAAuthMessage
import pl.onegeekypal.homepilot.homeassistant.dataModels.HAEventMessage
import pl.onegeekypal.homepilot.homeassistant.dataModels.HAEventWrapper
import kotlin.concurrent.Volatile

/**
 * Repository responsible for managing the WebSocket connection with Home Assistant,
 * handling authentication, subscriptions, event processing, and disconnecting.
 *
 * This variant emits individual EntityState updates via a StateFlow instead of
 * producing a map of all states. Consumers can access [entityStateUpdates] to observe updates;
 * accessing the property will also start the WebSocket session if it isn't running.
 */
internal class HomeAssistantWebSocketApi(
    private val _scope: CoroutineScope,
    private val host: String,
    private val port: Int,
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
) {

    // Use the shared HAJson configuration created in Serialization.kt
    private val json = HAJson

    companion object {
        private const val REGISTRY_FETCH_TIMEOUT_MS = 15_000L
    }

    // Centralized HttpClient instance for reuse. If none provided, create one with defaults.
    private val httpClient: HttpClient =
        httpClientProvided ?: HttpClient(provideHttpClientEngine()) {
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

    /**
     * Set to `true` by [authenticate] when `auth_invalid` was received AND a token refresh
     * succeeded. The [openWebSocketSession] finally-block uses this flag to kick off one
     * reconnect attempt with the freshly refreshed token.
     */
    @Volatile
    private var shouldReconnectAfterTokenRefresh = false

    // StateFlow that emits individual EntityState updates (nullable until first event).
    private val _entityStateUpdates: MutableStateFlow<EntityState?> = MutableStateFlow(null)
    val entityStateUpdates: StateFlow<EntityState?> = _entityStateUpdates.asStateFlow()

    private val _allEntities: MutableStateFlow<List<EntityState>> = MutableStateFlow(emptyList())
    val allEntities: StateFlow<List<EntityState>> = _allEntities.asStateFlow()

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
        val firstMessageText = receiveTextFrame() ?: return false

        val authRequiredMessage = try {
            // parse the JSON string into HAAuthMessage
            json.decodeFromString<HAAuthMessage>(firstMessageText)
        } catch (e: Exception) {
            Logger.e("HomeAssistantWebSocketApi", "Failed to decode authentication request message: ${e.message}")
            return false
        }

        if (authRequiredMessage.type == "auth_required") {
            // Send authentication JSON.
            val authJson = buildJsonObject {
                put("type", "auth")
                put("access_token", requireNotNull(tokenProvider()) { "HomeAssistant token is required. Configure the client via the discovery flow." })
            }
            send(Frame.Text(authJson.toString()))
        } else {
            return false
        }

        // Wait for the post-authentication message.
        val nextMessageText = receiveTextFrame() ?: return false

        val authResultMessage = try {
            json.decodeFromString<HAAuthMessage>(nextMessageText)
        } catch (e: Exception) {
            Logger.e("HomeAssistantWebSocketApi", "Failed to decode authentication result message: ${e.message}")
            return false
        }

        return when (authResultMessage.type) {
            "auth_ok" -> true
            "auth_invalid" -> {
                // HA closes the connection after auth_invalid, so we cannot retry within this
                // session. Instead we trigger a token refresh and let the finally-block in
                // openWebSocketSession() schedule a new connection attempt.
                if (onAuthInvalid != null) {
                    val refreshed = onAuthInvalid.invoke()
                    if (refreshed) shouldReconnectAfterTokenRefresh = true
                }
                false
            }
            else -> false
        }
    }

    /**
     * Core, suspending implementation that opens a WebSocket and processes messages until closed.
     * This is extracted so callers can either launch it (non-blocking) or call it directly (suspending).
     *
     * When `auth_invalid` is received AND a token refresh succeeds, the session exits cleanly and
     * [shouldReconnectAfterTokenRefresh] is set to `true`. The `finally` block then recurses once
     * (with [onAuthInvalid] cleared) to reconnect using the fresh token.
     */
    private suspend fun openWebSocketSession() {
        shouldReconnectAfterTokenRefresh = false
        _connectionState?.value = ConnectionState.Connecting
        try {
            httpClient.ws(host = host, port = port, path = "/api/websocket") {
                session = this

                // Authenticate with Home Assistant — pass the auth_invalid callback so a failed
                // auth triggers a token refresh and a subsequent reconnect.
                if (!authenticate(onAuthInvalid = this@HomeAssistantWebSocketApi.onAuthInvalid)) {
                    _connectionState?.value =
                        ConnectionState.Error(IllegalStateException("Authentication failed"))
                    return@ws
                }

                _connectionState?.value = ConnectionState.DataLoading
                fetchAllStatesOnce()
                // Subscribe to "state_changed" events.
                subscribeToEvent("state_changed")
                _connectionState?.value = ConnectionState.Connected

                // Process incoming WebSocket messages.
                for (frame in incoming) {
                    val text = (frame as? Frame.Text)?.readText() ?: continue
                    handleIncomingJson(text)
                }
            }
        } catch (ex: Exception) {
            _connectionState?.value = ConnectionState.Error(ex)
        } finally {
            session = null
            _connectionState?.value = ConnectionState.Disconnected
            // If auth_invalid triggered a successful token refresh, reconnect once with the new
            // token. The recursive call does NOT pass onAuthInvalid, preventing retry loops.
            if (shouldReconnectAfterTokenRefresh) {
                shouldReconnectAfterTokenRefresh = false
                openWebSocketSessionNoAuthRetry()
            }
        }
    }

    /**
     * Reconnect attempt used after a successful token refresh. Does NOT propagate the
     * [onAuthInvalid] callback to [authenticate], so a second consecutive `auth_invalid` does
     * not schedule another reconnect. However, [onAuthInvalid] is still invoked directly (with
     * the result ignored) so the repository can signal `reauthRequired` to the user.
     */
    private suspend fun openWebSocketSessionNoAuthRetry() {
        _connectionState?.value = ConnectionState.Connecting
        try {
            httpClient.ws(host = host, port = port, path = "/api/websocket") {
                session = this
                if (!authenticate()) {
                    // Second consecutive auth_invalid — the fresh token is also rejected.
                    // Notify the repository so it can surface the reauth dialog, but do NOT
                    // set shouldReconnectAfterTokenRefresh (that would create an infinite loop).
                    onAuthInvalid?.invoke()
                    _connectionState?.value =
                        ConnectionState.Error(IllegalStateException("Authentication failed after token refresh"))
                    return@ws
                }
                _connectionState?.value = ConnectionState.DataLoading
                fetchAllStatesOnce()
                subscribeToEvent("state_changed")
                _connectionState?.value = ConnectionState.Connected

                // Re-fetch registries — same as the primary session path in bindToClient().
                _scope.launch { fetchAreaRegistry() }
                _scope.launch { fetchDeviceRegistry() }
                _scope.launch { fetchEntityRegistry() }

                for (frame in incoming) {
                    val text = (frame as? Frame.Text)?.readText() ?: continue
                    handleIncomingJson(text)
                }
            }
        } catch (ex: Exception) {
            _connectionState?.value = ConnectionState.Error(ex)
        } finally {
            session = null
            _connectionState?.value = ConnectionState.Disconnected
        }
    }

    /**
     * Non-blocking helper: launches the connection logic in the provided scope.
     */
    fun connectAndSubscribe() {
        _scope.launch {
            openWebSocketSession()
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
        _scope.launch {
            session?.let { ws ->
                try {
                    ws.close() // Use default close reason; customize if needed.
                } catch (e: Exception) {
                    Logger.e("HomeAssistantWebSocketApi", "Error closing WebSocket connection: ${e.message}")
                }
            }
        }
    }

    /**
     * Close the active session and suspend until the repository reports disconnected (or timeout).
     */
    suspend fun disconnectAndAwait(timeoutMs: Long = 5_000L) {
        session?.let { ws ->
            try {
                ws.close()
            } catch (e: Exception) {
                Logger.e("HomeAssistantWebSocketApi", "Error closing WebSocket connection in disconnectAndAwait: ${e.message}")
            }
        }
        // Wait until session becomes null or connection state becomes Disconnected
        withTimeoutOrNull(timeoutMs) {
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
        val subscribeJson = buildJsonObject {
            put("id", nextRequestId())
            put("type", "subscribe_events")
            put("event_type", eventType)
        }
        send(Frame.Text(subscribeJson.toString()))
    }

    /**
     * Processes an incoming JSON message and updates the devices map for state_changed events.
     */
    private fun handleIncomingJson(jsonText: String) {
        try {
            val newState = parseHomeAssistantEvent(jsonText)
            if (newState != null) {
                _entityStateUpdates.value = newState
            }
        } catch (e: Exception) {
            Logger.e("HomeAssistantWebSocketApi", "Failed to handle incoming JSON event: ${e.message}")
        }
    }

    /**
     * Parses an incoming JSON message and returns a [EntityState] if it contains a state_changed event.
     *
     * Only messages with `"type": "event"` carry an [HAEventWrapper]; all other message types
     * (result, pong, auth_ok, etc.) are silently ignored. This avoids noisy serialization
     * errors when HA sends non-event messages on the same WebSocket connection.
     */
    private fun parseHomeAssistantEvent(jsonText: String): EntityState? {
        return try {
            val element = Json.parseToJsonElement(jsonText)
            val type = element.jsonObject["type"]?.jsonPrimitive?.content
            if (type != "event") return null  // not an event message — ignore silently
            val wrapper = json.decodeFromString<HAEventWrapper>(jsonText)
            when (val event = wrapper.event) {
                is HAEventMessage.StateChanged -> event.data.newState
            }
        } catch (e: Exception) {
            Logger.e("HomeAssistantWebSocketApi", "Failed to parse Home Assistant event: ${e.message}")
            null
        }
    }

    /**
     * Suspends and fetches all entity states once using a short-lived WebSocket session.
     * This is used to obtain the initial list of all entities without relying on the REST API.
     *
     * Additionally, populate the internal `_allEntities` StateFlow.
     */

    private suspend fun fetchAllStatesOnce() {
        val requestId = nextRequestId()
        val results = mutableListOf<EntityState>()

        httpClient.ws(host = host, port = port, path = "/api/websocket") {
            // Short-lived session — no auth_invalid callback; just returns false on failure.
            if (!authenticate()) return@ws

            // Send the get_states request.
            val requestJson = buildJsonObject {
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
                        val resultElement = obj["result"] ?: break
                        val decoded: List<EntityState> = json.decodeFromJsonElement(resultElement)
                        results.addAll(decoded)
                        break
                    }
                } catch (e: Exception) {
                    Logger.e("HomeAssistantWebSocketApi", "Failed to parse fetchAllStatesOnce frame: ${e.message}")
                }
            }
        }

        _allEntities.value = results
    }

    /**
     * Fetches the Area Registry from Home Assistant via websocket.
     * Uses the config/area_registry/list command.
     */
    suspend fun fetchAreaRegistry() {
        val requestId = nextRequestId()
        val results = mutableListOf<AreaInfo>()

        try {
            withTimeoutOrNull(REGISTRY_FETCH_TIMEOUT_MS) {
                httpClient.ws(host = host, port = port, path = "/api/websocket") {
                    if (!authenticate()) return@ws

                    val requestJson = buildJsonObject {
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
                                break
                            }
                        } catch (e: Exception) {
                            // Log parsing errors for debugging
                            Logger.e("HomeAssistantWebSocketApi", "Failed to parse area registry response: ${e.message}")
                        }
                    }
                }
            }
        } catch (e: Exception) {
            // Log or handle connection errors
            Logger.e("HomeAssistantWebSocketApi", "Failed to fetch area registry: ${e.message}")
        }

        _areas.value = results
    }

    /**
     * Fetches the Device Registry from Home Assistant via websocket.
     * Uses the config/device_registry/list command.
     */
    suspend fun fetchDeviceRegistry() {
        val requestId = nextRequestId()
        val results = mutableListOf<DeviceRegistryEntry>()

        try {
            withTimeoutOrNull(REGISTRY_FETCH_TIMEOUT_MS) {
                httpClient.ws(host = host, port = port, path = "/api/websocket") {
                    if (!authenticate()) return@ws

                    val requestJson = buildJsonObject {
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
                                break
                            }
                        } catch (e: Exception) {
                            Logger.e("HomeAssistantWebSocketApi", "Failed to parse fetchDeviceRegistry frame: ${e.message}")
                        }
                    }
                }
            }
        } catch (e: Exception) {
            // Log or handle connection errors
            Logger.e("HomeAssistantWebSocketApi", "Failed to fetch device registry: ${e.message}")
        }

        _devices.value = results
    }

    /**
     * Fetches the Entity Registry from Home Assistant via websocket.
     * Uses the config/entity_registry/list command.
     */
    suspend fun fetchEntityRegistry() {
        val requestId = nextRequestId()
        val results = mutableListOf<EntityRegistryEntry>()

        try {
            withTimeoutOrNull(REGISTRY_FETCH_TIMEOUT_MS) {
                httpClient.ws(host = host, port = port, path = "/api/websocket") {
                    if (!authenticate()) return@ws

                    val requestJson = buildJsonObject {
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
                                break
                            }
                        } catch (e: Exception) {
                            Logger.e("HomeAssistantWebSocketApi", "Failed to parse fetchEntityRegistry frame: ${e.message}")
                        }
                    }
                }
            }
        } catch (e: Exception) {
            // Log or handle connection errors
            Logger.e("HomeAssistantWebSocketApi", "Failed to fetch entity registry: ${e.message}")
        }

        _entities.value = results
    }

}

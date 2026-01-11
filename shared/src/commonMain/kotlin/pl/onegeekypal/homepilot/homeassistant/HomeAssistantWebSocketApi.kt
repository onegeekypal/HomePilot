package pl.onegeekypal.homepilot.homeassistant

import com.rickclephas.kmp.nativecoroutines.NativeCoroutines
import com.rickclephas.kmp.nativecoroutines.NativeCoroutinesState
import com.rickclephas.kmp.observableviewmodel.ViewModelScope
import com.rickclephas.kmp.observableviewmodel.coroutineScope
import io.ktor.client.HttpClient
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.ws
import io.ktor.serialization.kotlinx.json.json
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readText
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
import pl.onegeekypal.homepilot.BuildKonfig.homeAssistantToken
import pl.onegeekypal.homepilot.homeassistant.dataModels.ConnectionState
import pl.onegeekypal.homepilot.homeassistant.dataModels.DeviceState
import pl.onegeekypal.homepilot.homeassistant.dataModels.HAAuthMessage
import pl.onegeekypal.homepilot.homeassistant.dataModels.HAEventMessage
import pl.onegeekypal.homepilot.homeassistant.dataModels.HAEventWrapper
import kotlin.concurrent.Volatile
import com.rickclephas.kmp.observableviewmodel.MutableStateFlow as KmpMutableStateFlow

/**
 * Repository responsible for managing the WebSocket connection with Home Assistant,
 * handling authentication, subscriptions, event processing, and disconnecting.
 *
 * This variant emits individual DeviceState updates via a StateFlow instead of
 * producing a map of all states. Consumers can access [deviceStateUpdates] to observe updates;
 * accessing the property will also start the WebSocket session if it isn't running.
 */
class HomeAssistantWebSocketApi(
    private val _scope: ViewModelScope,
    private val host: String,
    private val port: Int,
    private val _connectionState: MutableStateFlow<ConnectionState>?,
    httpClientProvided: HttpClient? = null,
    private val token: String? = null,
) {

    // Use the shared HAJson configuration created in Serialization.kt
    private val json = HAJson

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

    // StateFlow that emits individual DeviceState updates (nullable until first event).
    private val _deviceStateUpdates: MutableStateFlow<DeviceState?> =
        KmpMutableStateFlow<DeviceState?>(_scope, null)

    @NativeCoroutinesState
    val deviceStateUpdates: StateFlow<DeviceState?> = _deviceStateUpdates.asStateFlow()

    private val _allDevices: MutableStateFlow<List<DeviceState>> =
        KmpMutableStateFlow(_scope, emptyList())

    @NativeCoroutinesState
    val allDevices: StateFlow<List<DeviceState>> = _allDevices.asStateFlow()


    // Map of all devices keyed by entityId.


    /**
     * Extension function to receive a text frame from the WebSocket.
     */
    private suspend fun DefaultClientWebSocketSession.receiveTextFrame(): String? {
        val frame = incoming.receiveCatching().getOrNull() as? Frame.Text
        return frame?.readText()
    }

    /**
     * Authenticates the WebSocket connection with Home Assistant.
     */
    @NativeCoroutines
    suspend fun DefaultClientWebSocketSession.authenticate(): Boolean {
        val firstMessageText = receiveTextFrame() ?: return false

        val authRequiredMessage = try {
            // parse the JSON string into HAAuthMessage
            json.decodeFromString<HAAuthMessage>(firstMessageText)
        } catch (_: Exception) {
            return false
        }

        if (authRequiredMessage.type == "auth_required") {
            // Send authentication JSON.
            val authJson = buildJsonObject {
                put("type", "auth")
                put("access_token", token ?: homeAssistantToken)
            }
            send(Frame.Text(authJson.toString()))
        } else {
            return false
        }

        // Wait for the post-authentication message.
        val nextMessageText = receiveTextFrame() ?: return false

        val authResultMessage = try {
            json.decodeFromString<HAAuthMessage>(nextMessageText)
        } catch (_: Exception) {
            return false
        }

        return when (authResultMessage.type) {
            "auth_ok" -> true
            "auth_invalid" -> false
            else -> false
        }
    }

    /**
     * Core, suspending implementation that opens a WebSocket and processes messages until closed.
     * This is extracted so callers can either launch it (non-blocking) or call it directly (suspending).
     */
    private suspend fun openWebSocketSession() {
        _connectionState?.value = ConnectionState.Connecting
        print("connecting")
        try {
            httpClient.ws(host = host, port = port, path = "/api/websocket") {
                session = this

                // Authenticate with Home Assistant.
                if (!authenticate()) {
                    _connectionState?.value =
                        ConnectionState.Error(IllegalStateException("Authentication failed"))
                    return@ws
                }

                _connectionState?.value = ConnectionState.DataLoading
                fetchAllStatesOnce()
                // Subscribe to "state_changed" events.
                subscribeToEvent("state_changed")
                _connectionState?.value = ConnectionState.Connected
                print("Connected")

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
        }
    }

    /**
     * Non-blocking helper: launches the connection logic in the provided scope.
     */
    fun connectAndSubscribe() {
        _scope.coroutineScope.launch {
            openWebSocketSession()
        }
    }

    /**
     * Suspends until the WebSocket session is opened, authenticated and subscribed.
     */
    @NativeCoroutines
    suspend fun connectAndSubscribeSuspend() {
        openWebSocketSession()
    }

    /**
     * Disconnects from the Home Assistant WebSocket by closing the active session asynchronously.
     * This does not wait for the session teardown; use [disconnectAndAwait] to wait.
     */
    fun disconnect() {
        _scope.coroutineScope.launch {
            session?.let { ws ->
                try {
                    ws.close() // Use default close reason; customize if needed.
                } catch (_: Exception) {
                    // Optionally log or handle the exception.
                }
            }
        }
    }

    /**
     * Close the active session and suspend until the repository reports disconnected (or timeout).
     */
    @NativeCoroutines
    suspend fun disconnectAndAwait(timeoutMs: Long = 5_000L) {
        session?.let { ws ->
            try {
                ws.close()
            } catch (_: Exception) {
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
                _deviceStateUpdates.value = newState
            }
        } catch (_: Exception) {
            // ignore malformed events
        }
    }

    /**
     * Parses an incoming JSON message and returns a [DeviceState] if it contains a state_changed event.
     *
     * This implementation leverages Kotlinx Serialization’s sealed class polymorphism.
     */
    private fun parseHomeAssistantEvent(jsonText: String): DeviceState? {
        return try {
            val wrapper = json.decodeFromString<HAEventWrapper>(jsonText)
            when (val event = wrapper.event) {
                is HAEventMessage.StateChanged -> event.data.newState
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Suspends and fetches all entity states once using a short-lived WebSocket session.
     * This is used to obtain the initial list of all devices without relying on the REST API.
     *
     * Additionally, populate the internal `_devices` map using entityId as the key.
     */

    private suspend fun fetchAllStatesOnce() {
        val requestId = nextRequestId()
        val results = mutableListOf<DeviceState>()

        httpClient.ws(host = host, port = port, path = "/api/websocket") {
            // Use the same authentication flow used for the long-lived session.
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
                        val decoded: List<DeviceState> = json.decodeFromJsonElement(resultElement)
                        results.addAll(decoded)
                        break
                    }
                } catch (_: Exception) {
                    // ignore and continue listening
                }
            }
        }

        _allDevices.value = results
    }

}

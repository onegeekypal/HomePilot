package pl.onegeekypal.homepilot.homeAssistant

import com.rickclephas.kmp.nativecoroutines.NativeCoroutines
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import pl.onegeekypal.homepilot.BuildKonfig.homeAssistantToken
import pl.onegeekypal.homepilot.homeAssistant.dataModels.ConnectionState
import pl.onegeekypal.homepilot.homeAssistant.dataModels.DeviceState
import pl.onegeekypal.homepilot.homeAssistant.dataModels.HAAuthMessage
import pl.onegeekypal.homepilot.homeAssistant.dataModels.HAEventMessage
import pl.onegeekypal.homepilot.homeAssistant.dataModels.HAEventWrapper

/**
 * Repository responsible for managing the WebSocket connection with Home Assistant,
 * handling authentication, subscriptions, event processing, and disconnecting.
 */
class HomeAssistantWebSocketRepository(
    private val _scope: CoroutineScope,
    private val host: String,
    private val port: Int,
    private val _deviceStates: MutableStateFlow<Map<String, DeviceState>>,
    private val _connectionState: MutableStateFlow<ConnectionState>?,
) {

    // Configure a Json instance with a discriminator for events.

    private val json = Json {
        ignoreUnknownKeys = true
        classDiscriminator = "event_type"
        serializersModule = SerializersModule {
            polymorphic(HAEventMessage::class) {
                subclass(
                    HAEventMessage.StateChanged::class,
                    HAEventMessage.StateChanged.serializer()
                )
            }
        }
    }

    // Centralized HttpClient instance for reuse.
    private val httpClient = HttpClient(provideHttpClientEngine()) {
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
    private var session: DefaultClientWebSocketSession? = null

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
            json.decodeFromJsonElement<HAAuthMessage>(json.parseToJsonElement(firstMessageText))
        } catch (e: Exception) {
            return false
        }

        if (authRequiredMessage.type == "auth_required") {
            // Send authentication JSON.
            val authJson = buildJsonObject {
                put("type", "auth")
                put("access_token", homeAssistantToken)
            }
            send(Frame.Text(authJson.toString()))
        } else {
            return false
        }

        // Wait for the post-authentication message.
        val nextMessageText = receiveTextFrame() ?: return false

        val authResultMessage = try {
            json.decodeFromJsonElement<HAAuthMessage>(json.parseToJsonElement(nextMessageText))
        } catch (e: Exception) {
            return false
        }

        return when (authResultMessage.type) {
            "auth_ok" -> true
            "auth_invalid" -> false
            else -> false
        }
    }

    /**
     * Connects to the Home Assistant WebSocket and subscribes to state change events.
     */
    fun connectAndSubscribe() {
        _scope.launch {
            _connectionState?.value = ConnectionState.Connecting
            try {
                // Establish the WebSocket connection.
                httpClient.ws(host = host, port = port, path = "/api/websocket") {
                    // Save the session reference.
                    session = this

                    // Authenticate with Home Assistant.
                    if (!authenticate()) {
                        _connectionState?.value = ConnectionState.Error(
                            IllegalStateException("Authentication failed")
                        )
                        return@ws
                    }
                    _connectionState?.value = ConnectionState.DataLoading
                    // Fetch initial device states.

                    val statesList = getAllStates()
                    _deviceStates.value = statesList.associateBy { it.entityId }

                    // Subscribe to "state_changed" events.
                    subscribeToEvent("state_changed")
                    _connectionState?.value = ConnectionState.Connected

                    // Process incoming WebSocket messages.
                    for (frame in incoming) {
                        val text = (frame as? Frame.Text)?.readText() ?: continue
                        handleIncomingJson(text)
                    }
                }
            } catch (e: Exception) {
                _connectionState?.value = ConnectionState.Error(e)
            } finally {
                // When exiting the ws block, clear the session.
                session = null
                _connectionState?.value = ConnectionState.Disconnected
            }
        }
    }

    /**
     * Disconnects from the Home Assistant WebSocket by closing the active session.
     */
    fun disconnect() {
        _scope.launch {
            session?.let { ws ->
                try {
                    ws.close() // Use default close reason; customize if needed.
                } catch (e: Exception) {
                    // Optionally log or handle the exception.
                } finally {
                    session = null
                    _connectionState?.value = ConnectionState.Disconnected
                }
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
     * Processes an incoming JSON message, updating device states if applicable.
     */
    private fun handleIncomingJson(jsonText: String) {
        val newState = parseHomeAssistantEvent(jsonText)
        if (newState != null) {
            _deviceStates.value = updateDeviceStates(_deviceStates.value, newState)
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
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Sends a request to retrieve all device states and waits for the corresponding response.
     */
    private suspend fun DefaultClientWebSocketSession.getAllStates(): List<DeviceState> {
        // Generate the request ID once.
        val requestId = nextRequestId()
        // Build and send the "get_states" command with the generated requestId.
        val requestJson = buildJsonObject {
            put("id", requestId)
            put("type", "get_states")
        }
        send(Frame.Text(requestJson.toString()))

        return withTimeoutOrNull(5000L) { // 5-second timeout
            while (true) {
                val text = receiveTextFrame() ?: continue
                val root = json.parseToJsonElement(text).jsonObject

                val type = root["type"]?.jsonPrimitive?.contentOrNull
                val responseId = root["id"]?.jsonPrimitive?.intOrNull
                if (type == "result" && responseId == requestId) {
                    val success = root["success"]?.jsonPrimitive?.booleanOrNull
                    if (success == true) {
                        val resultArray = root["result"]?.jsonArray ?: JsonArray(emptyList())
                        return@withTimeoutOrNull try {
                            json.decodeFromJsonElement<List<DeviceState>>(resultArray)
                        } catch (e: SerializationException) {
                            emptyList<DeviceState>()
                        }
                    } else {
                        return@withTimeoutOrNull emptyList<DeviceState>()
                    }
                }
            }
            // This point should not be reached.
            @Suppress("UNREACHABLE_CODE")
            (emptyList())
        } ?: emptyList()
    }

    /**
     * Merges the current map of device states with a new state, replacing any existing state with the same entityId.
     */
    private fun updateDeviceStates(
        oldStates: Map<String, DeviceState>,
        newState: DeviceState
    ): Map<String, DeviceState> {
        return oldStates.toMutableMap().apply {
            put(newState.entityId, newState)
        }
    }
}
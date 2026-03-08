package pl.onegeekypal.homepilot.homeassistant

import io.ktor.client.HttpClient
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import pl.onegeekypal.homepilot.homeassistant.dataModels.ConnectionState

internal open class HomeAssistantClient(
    private val host: String,
    private val port: Int,
    private val token: String? = null,
    private val scope: CoroutineScope,
) {
    private val httpClient: HttpClient = HttpClient(provideHttpClientEngine()) {
        install(ContentNegotiation) {
            json(HAJson)
        }
        install(WebSockets)
        install(io.ktor.client.plugins.HttpTimeout) {
            requestTimeoutMillis = 15000
            connectTimeoutMillis = 10000
            socketTimeoutMillis = 10000
        }
    }

    val rest: HomeAssistantRestApi =
        HomeAssistantRestApi(
            baseUrl = "http://$host:$port",
            token = token,
            clientProvided = httpClient
        )

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)

    val connectionState: StateFlow<ConnectionState> = _connectionState

    val ws: HomeAssistantWebSocketApi = HomeAssistantWebSocketApi(
        _scope = scope,
        host = host,
        port = port,
        _connectionState = _connectionState,
        httpClientProvided = httpClient,
        token = token
    )

    fun shutdown() {
        ws.disconnect()
        httpClient.close()
    }

    suspend fun shutdownAndAwait(timeoutMs: Long = 5_000L) {
        ws.disconnectAndAwait(timeoutMs)
        httpClient.close()
    }
}

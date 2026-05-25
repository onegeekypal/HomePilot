package pl.onegeekypal.homepilot.homeassistant

import io.ktor.client.HttpClient
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import pl.onegeekypal.homepilot.homeassistant.dataModels.ConnectionState

/**
 * Owns the shared [HttpClient] and wires the REST and WebSocket APIs.
 *
 * @param tokenProvider  Lambda that always returns the current (possibly just-refreshed) Bearer
 *                       access token. Evaluated lazily so both APIs pick up fresh tokens after
 *                       a silent token refresh without needing a new client instance.
 * @param onUnauthorized Called by [HomeAssistantRestApi] when a REST response returns 401.
 *                       Should perform a silent token refresh and return `true` on success.
 *                       The same callback is forwarded to [HomeAssistantWebSocketApi] as
 *                       `onAuthInvalid` to handle WebSocket auth failures.
 */
internal open class HomeAssistantClient(
    private val host: String,
    private val port: Int,
    private val tokenProvider: () -> String?,
    private val onUnauthorized: suspend () -> Boolean,
    private val scope: CoroutineScope,
) {
    private val httpClient: HttpClient =
        HttpClient(provideHttpClientEngine()) {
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
            tokenProvider = tokenProvider,
            onUnauthorized = onUnauthorized,
            clientProvided = httpClient,
        )

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)

    val connectionState: StateFlow<ConnectionState> = _connectionState

    val ws: HomeAssistantWebSocketApi =
        HomeAssistantWebSocketApi(
            _scope = scope,
            host = host,
            port = port,
            _connectionState = _connectionState,
            httpClientProvided = httpClient,
            tokenProvider = tokenProvider,
            onAuthInvalid = onUnauthorized,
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

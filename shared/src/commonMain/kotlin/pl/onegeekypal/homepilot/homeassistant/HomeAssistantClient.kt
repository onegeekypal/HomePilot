package pl.onegeekypal.homepilot.homeassistant

import com.rickclephas.kmp.nativecoroutines.NativeCoroutines
import com.rickclephas.kmp.nativecoroutines.NativeCoroutinesState
import com.rickclephas.kmp.observableviewmodel.MutableStateFlow
import com.rickclephas.kmp.observableviewmodel.ViewModelScope
import com.rickclephas.kmp.observableviewmodel.coroutineScope
import io.ktor.client.HttpClient
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import pl.onegeekypal.homepilot.homeassistant.dataModels.ConnectionState

/**
 * Thin facade composing a shared HttpClient, a REST API and a WebSocket API.
 *
 * WebSocket connection lifecycle (connect/disconnect) is owned by [HomeAssistantWebSocketApi]
 * and should be controlled by consumers directly via `ws.connectAndSubscribe()` / `ws.connectAndSubscribeSuspend()`
 * and `ws.disconnect()` / `ws.disconnectAndAwait()`.
 *
 * The facade manages shared resources (the HttpClient and coroutine scope) and provides
 * shutdown helpers to close them.
 */
open class HomeAssistantClient(
    private val host: String,
    private val port: Int,
    private val token: String? = null,
    private val scope: ViewModelScope,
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

    private val _connectionState =
        MutableStateFlow<ConnectionState>(scope, ConnectionState.Disconnected)

    @NativeCoroutinesState
    open val connectionState: StateFlow<ConnectionState> = _connectionState

    val ws: HomeAssistantWebSocketApi = HomeAssistantWebSocketApi(
        _scope = scope,
        host = host,
        port = port,
        _connectionState = _connectionState,
        httpClientProvided = httpClient,
        token = token
    )

    /**
     * Close shared resources managed by the facade. This does not block waiting for WS disconnect.
     * Call `ws.disconnectAndAwait()` before `shutdown()` if you want to actively close the WebSocket session first.
     */
    fun shutdown() {
        // Fire-and-forget disconnect request to WS API (do not wait here).
        ws.disconnect()
        httpClient.close()
        scope.coroutineScope.cancel()
    }

    /**
     * Suspending shutdown: wait for websocket to be fully disconnected then close shared resources.
     */
    @NativeCoroutines
    suspend fun shutdownAndAwait(timeoutMs: Long = 5_000L) {
        // Ask WS to close and wait until disconnected (or timeout)
        ws.disconnectAndAwait(timeoutMs)
        httpClient.close()
        scope.coroutineScope.cancel()
    }
}

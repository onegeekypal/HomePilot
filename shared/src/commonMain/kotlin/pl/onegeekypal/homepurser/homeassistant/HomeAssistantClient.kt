package pl.onegeekypal.homepurser.homeassistant

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import pl.onegeekypal.homepurser.homeassistant.dataModels.ConnectionState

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
    private val isSecure: Boolean,
    private val tokenProvider: () -> String?,
    private val onUnauthorized: suspend () -> Boolean,
    private val scope: CoroutineScope,
    private val onUnauthorizedToken: (suspend (String?) -> Boolean)? = null,
) {
    private val httpClient = homeAssistantHttpClient()

    val rest: HomeAssistantRestApi =
        HomeAssistantRestApi(
            baseUrl = homeAssistantBaseUrl(host, port, isSecure),
            tokenProvider = tokenProvider,
            onUnauthorized = onUnauthorized,
            clientProvided = httpClient,
            onUnauthorizedToken = onUnauthorizedToken,
        )

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)

    val connectionState: StateFlow<ConnectionState> = _connectionState

    val ws: HomeAssistantWebSocketApi =
        HomeAssistantWebSocketApi(
            _scope = scope,
            host = host,
            port = port,
            isSecure = isSecure,
            _connectionState = _connectionState,
            httpClientProvided = httpClient,
            tokenProvider = tokenProvider,
            onAuthInvalid = onUnauthorized,
            onInvalidToken = onUnauthorizedToken,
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

internal fun homeAssistantHttpClient(engine: HttpClientEngine? = null): HttpClient {
    val configure: HttpClientConfig<*>.() -> Unit = {
        followRedirects = false
        install(ContentNegotiation) { json(HAJson) }
        install(WebSockets)
        install(io.ktor.client.plugins.HttpTimeout) {
            requestTimeoutMillis = 6000
            connectTimeoutMillis = 4000
            socketTimeoutMillis = 4000
        }
    }
    return if (engine == null) HttpClient(provideHttpClientEngine(), configure) else HttpClient(engine, configure)
}

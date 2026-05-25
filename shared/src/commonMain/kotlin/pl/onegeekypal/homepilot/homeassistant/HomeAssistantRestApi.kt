package pl.onegeekypal.homepilot.homeassistant

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.ResponseException
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import pl.onegeekypal.homepilot.homeassistant.dataModels.EntityState

/**
 * Small REST client for Home Assistant. Accepts an externally provided [HttpClient] so it can
 * share one client with the WebSocket repository.
 *
 * **Token refresh & retry:**
 * Calls [onUnauthorized] on a 401 response. If it returns `true` (token was refreshed), the
 * original request is retried once with the fresh token supplied by [tokenProvider]. If the
 * refresh fails or the retry also returns 401, an exception is thrown to the caller.
 */
internal class HomeAssistantRestApi(
    private val baseUrl: String,
    /** Returns the current (possibly just-refreshed) Bearer token. */
    private val tokenProvider: () -> String?,
    /** Called on 401; returns `true` if a new token was obtained and the call should be retried. */
    private val onUnauthorized: (suspend () -> Boolean)? = null,
    clientProvided: HttpClient? = null,
) {
    private val client: HttpClient =
        clientProvided ?: HttpClient(provideHttpClientEngine()) {
            install(ContentNegotiation) {
                json(HAJson)
            }
        }

    private fun authHeader(): String =
        "Bearer ${requireNotNull(
            tokenProvider(),
        ) { "HomeAssistant token is required. Configure the client via the discovery flow." }}"

    // ── Public API ─────────────────────────────────────────────────────────

    suspend fun getStates(): List<EntityState> =
        retryOn401 { client.get("$baseUrl/api/states") { header("Authorization", authHeader()) } }
            .body()

    suspend fun getState(entityId: String): EntityState =
        retryOn401 { client.get("$baseUrl/api/states/$entityId") { header("Authorization", authHeader()) } }
            .body()

    suspend fun callService(
        domain: String,
        service: String,
        payload: Any,
    ) {
        retryOn401 {
            client.post("$baseUrl/api/services/$domain/$service") {
                header("Authorization", authHeader())
                setBody(payload)
            }
        }
    }

    fun close() {
        client.close()
    }

    // ── Retry helper ───────────────────────────────────────────────────────

    /**
     * Executes [block] and retries it once on HTTP 401 after calling [onUnauthorized].
     *
     * - If the first response is successful, returns it immediately.
     * - On 401: calls [onUnauthorized]. If it returns `true` (fresh token obtained), retries.
     * - If the retry also fails (any non-2xx), throws [ResponseException] so callers can
     *   distinguish 404 from 500 etc., matching Ktor's standard error-handling contract.
     * - If [onUnauthorized] is null or returns `false`, throws [ResponseException] immediately.
     */
    private suspend fun retryOn401(block: suspend () -> HttpResponse): HttpResponse {
        val first = block()
        if (first.status == HttpStatusCode.Unauthorized) {
            val refreshed = onUnauthorized?.invoke() ?: false
            if (refreshed) {
                val retry = block()
                if (!retry.status.isSuccess()) {
                    throw ResponseException(retry, "Request failed after token refresh: HTTP ${retry.status.value}")
                }
                return retry
            }
            throw ResponseException(first, "Unauthorized — token refresh unavailable or failed.")
        }
        if (!first.status.isSuccess()) {
            throw ResponseException(first, "HTTP ${first.status.value}")
        }
        return first
    }
}

package pl.onegeekypal.homepilot.homeassistant

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.serialization.kotlinx.json.json
import pl.onegeekypal.homepilot.homeassistant.dataModels.EntityState

/**
 * Small REST client for Home Assistant. Accepts an externally provided [HttpClient] so it can share
 * one client with the WebSocket repository.
 */
internal class HomeAssistantRestApi(
    private val baseUrl: String,
    private val token: String? = null,
    clientProvided: HttpClient? = null
) {
    private val client: HttpClient = clientProvided ?: HttpClient(provideHttpClientEngine()) {
        install(ContentNegotiation) {
            json(HAJson)
        }
    }

    private fun authHeader() = token?.let { "Bearer $it" }
        ?: "Bearer ${pl.onegeekypal.homepilot.BuildKonfig.homeAssistantToken}"

    suspend fun getStates(): List<EntityState> {
        val url = "$baseUrl/api/states"
        return client.get(url) {
            header("Authorization", authHeader())
        }.body()
    }

    suspend fun getState(entityId: String): EntityState {
        val url = "$baseUrl/api/states/$entityId"
        return client.get(url) {
            header("Authorization", authHeader())
        }.body()
    }

    suspend fun callService(domain: String, service: String, payload: Any) {
        val url = "$baseUrl/api/services/$domain/$service"
        client.post(url) {
            header("Authorization", authHeader())
            setBody(payload)
        }
    }

    fun close() {
        client.close()
    }
}

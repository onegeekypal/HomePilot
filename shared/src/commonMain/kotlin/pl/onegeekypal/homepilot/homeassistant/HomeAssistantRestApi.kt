package pl.onegeekypal.homepilot.homeassistant

import com.rickclephas.kmp.nativecoroutines.NativeCoroutines
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.serialization.kotlinx.json.json
import pl.onegeekypal.homepilot.homeassistant.dataModels.DeviceState

/**
 * Small REST client for Home Assistant. Accepts an externally provided [HttpClient] so it can share
 * one client with the WebSocket repository.
 */
class HomeAssistantRestApi(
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

    @NativeCoroutines
    suspend fun getStates(): List<DeviceState> {
        val url = "$baseUrl/api/states"
        return client.get(url) {
            header("Authorization", authHeader())
        }.body()
    }

    @NativeCoroutines
    suspend fun getState(entityId: String): DeviceState {
        val url = "$baseUrl/api/states/$entityId"
        return client.get(url) {
            header("Authorization", authHeader())
        }.body()
    }

    @NativeCoroutines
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

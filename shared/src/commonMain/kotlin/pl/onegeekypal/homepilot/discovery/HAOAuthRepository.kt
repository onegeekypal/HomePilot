package pl.onegeekypal.homepilot.discovery

import com.rickclephas.kmp.nativecoroutines.NativeCoroutines
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.forms.submitForm
import io.ktor.http.Parameters
import io.ktor.http.URLBuilder
import io.ktor.http.URLProtocol
import io.ktor.serialization.kotlinx.json.json
import pl.onegeekypal.homepilot.homeassistant.HAJson
import pl.onegeekypal.homepilot.homeassistant.provideHttpClientEngine

class HAOAuthRepository(
    // Home Assistant requires the client_id to be a URL. The trailing slash
    // is intentional and expected per the HA OAuth2 specification.
    val clientId: String = "https://homepilot.app/",
    // redirect_uri must share the same origin as client_id so that HA accepts
    // it without requiring IndieAuth metadata at the client_id URL.
    // The in-app WKWebView (iOS) / WebView (Android) intercepts the redirect
    // before it is loaded, extracting code and state from the query params.
    val redirectUri: String = "https://homepilot.app/",
    private val client: HttpClient = HttpClient(provideHttpClientEngine()) {
        install(ContentNegotiation) { json(HAJson) }
    },
) {
    fun buildAuthorizationUrl(server: DiscoveredServer, state: String): String =
        URLBuilder().apply {
            protocol = if (server.isSecure) URLProtocol.HTTPS else URLProtocol.HTTP
            host = server.host
            port = server.port
            pathSegments = listOf("auth", "authorize")
            parameters.append("response_type", "code")
            parameters.append("client_id", clientId)
            parameters.append("redirect_uri", redirectUri)
            parameters.append("state", state)
        }.buildString()

    @NativeCoroutines
    suspend fun exchangeCodeForToken(server: DiscoveredServer, code: String): HAOAuthToken {
        val tokenUrl = URLBuilder().apply {
            protocol = if (server.isSecure) URLProtocol.HTTPS else URLProtocol.HTTP
            host = server.host
            port = server.port
            pathSegments = listOf("auth", "token")
        }.buildString()

        return client.submitForm(
            url = tokenUrl,
            formParameters = Parameters.build {
                append("grant_type", "authorization_code")
                append("code", code)
                append("client_id", clientId)
                append("redirect_uri", redirectUri)
            },
        ).body()
    }
}

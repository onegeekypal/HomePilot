package pl.onegeekypal.homepilot.auth

import com.rickclephas.kmp.nativecoroutines.NativeCoroutines
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.forms.submitForm
import io.ktor.http.Parameters
import io.ktor.http.URLBuilder
import io.ktor.http.URLProtocol
import io.ktor.serialization.kotlinx.json.json
import pl.onegeekypal.homepilot.discovery.DiscoveredServer
import pl.onegeekypal.homepilot.homeassistant.HAJson
import pl.onegeekypal.homepilot.homeassistant.provideHttpClientEngine

class HAOAuthRepository(
    // Home Assistant requires the client_id to be a URL. The trailing slash
    // is intentional and expected per the HA OAuth2 specification.
    internal val clientId: String = "https://homepilot.app/",
    // redirect_uri must share the same origin as client_id so that HA accepts
    // it without requiring IndieAuth metadata at the client_id URL.
    // The in-app WKWebView (iOS) / WebView (Android) intercepts the redirect
    // before it is loaded, extracting code and state from the query params.
    internal val redirectUri: String = "https://homepilot.app/",
    private val client: HttpClient =
        HttpClient(provideHttpClientEngine()) {
            install(ContentNegotiation) { json(HAJson) }
        },
) {
    fun buildAuthorizationUrl(
        server: DiscoveredServer,
        state: String,
    ): String =
        URLBuilder(serverBaseUrl(server))
            .apply {
                pathSegments = listOf("auth", "authorize")
                parameters.append("response_type", "code")
                parameters.append("client_id", clientId)
                parameters.append("redirect_uri", redirectUri)
                parameters.append("state", state)
            }.buildString()

    @NativeCoroutines
    suspend fun exchangeCodeForToken(
        server: DiscoveredServer,
        code: String,
    ): HAOAuthToken {
        val tokenUrl = buildTokenUrl(server)
        return client
            .submitForm(
                url = tokenUrl,
                formParameters =
                    Parameters.build {
                        append("grant_type", "authorization_code")
                        append("code", code)
                        append("client_id", clientId)
                        append("redirect_uri", redirectUri)
                    },
            ).body()
    }

    /**
     * Exchanges a refresh token for a new access token.
     *
     * HA's response includes a new [HAOAuthToken.accessToken] and [HAOAuthToken.expiresIn].
     * It typically does NOT return a new [HAOAuthToken.refreshToken] — the original refresh
     * token remains valid until it is revoked or expires after 90 days of inactivity.
     */
    @NativeCoroutines
    suspend fun refreshToken(
        server: DiscoveredServer,
        refreshToken: String,
    ): HAOAuthToken {
        val tokenUrl = buildTokenUrl(server)
        return client
            .submitForm(
                url = tokenUrl,
                formParameters =
                    Parameters.build {
                        append("grant_type", "refresh_token")
                        append("refresh_token", refreshToken)
                        append("client_id", clientId)
                    },
            ).body()
    }

    private fun buildTokenUrl(server: DiscoveredServer): String =
        URLBuilder(serverBaseUrl(server))
            .apply {
                pathSegments = listOf("auth", "token")
            }.buildString()

    /**
     * URLBuilder expects IPv6 literals in URI form. Discovery stores hosts without
     * brackets and appends the interface scope required by link-local addresses.
     */
    private fun serverBaseUrl(server: DiscoveredServer): String {
        val host = server.host.removeSurrounding("[", "]")
        val formattedHost =
            if (host.contains(':')) "[${host.replace("%", "%25")}]" else host
        val protocol = if (server.isSecure) URLProtocol.HTTPS else URLProtocol.HTTP
        return "${protocol.name}://$formattedHost:${server.port}"
    }
}

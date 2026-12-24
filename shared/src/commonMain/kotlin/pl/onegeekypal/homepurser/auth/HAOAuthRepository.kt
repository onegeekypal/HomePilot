package pl.onegeekypal.homepurser.auth

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.forms.submitForm
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.http.Parameters
import io.ktor.http.URLBuilder
import io.ktor.http.URLProtocol
import io.ktor.http.Url
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import pl.onegeekypal.homepurser.discovery.DiscoveredServer
import pl.onegeekypal.homepurser.homeassistant.HAJson
import pl.onegeekypal.homepurser.homeassistant.provideHttpClientEngine

internal enum class RefreshFailureKind { INVALID_GRANT, TRANSIENT, ACCESS_BLOCKED, PROTOCOL }

internal class RefreshFailure(
    val kind: RefreshFailureKind,
) : Exception("OAuth refresh failed: $kind")

internal data class OAuthServerMetadata(
    val issuer: String?,
    val authorizationEndpoint: String,
    val tokenEndpoint: String,
)

internal class OAuthProtocolFailure(
    message: String,
) : Exception(message)

internal class UnsupportedOAuthServer : Exception("Home Assistant must support S256 PKCE authorization")

internal class HAOAuthRepository(
    private val client: HttpClient = oauthHttpClient(),
) {
    /** Called only after exact-destination HTTP consent has been explicitly recorded. */
    internal suspend fun discoverCapabilities(
        server: DiscoveredServer,
        httpApproved: Boolean,
    ): OAuthServerMetadata {
        if (!server.isSecure && !httpApproved) throw OAuthProtocolFailure("HTTP consent is required")
        val origin = serverBaseUrl(server)
        val response = client.get("$origin/.well-known/oauth-authorization-server")
        if (response.status == HttpStatusCode.NotFound) throw UnsupportedOAuthServer()
        if (response.status != HttpStatusCode.OK) throw OAuthProtocolFailure("Authorization metadata unavailable")
        val data =
            try {
                HAJson.parseToJsonElement(response.bodyAsText()).jsonObject
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                throw OAuthProtocolFailure("Invalid authorization metadata")
            }

        fun string(name: String): String =
            try {
                data[name]?.jsonPrimitive?.contentOrNull
                    ?: throw OAuthProtocolFailure("Missing authorization metadata field")
            } catch (_: IllegalArgumentException) {
                throw OAuthProtocolFailure("Invalid authorization metadata field")
            }

        fun values(name: String): List<String> =
            try {
                data[name]?.jsonArray?.map { it.jsonPrimitive.content } ?: emptyList()
            } catch (_: Exception) {
                throw OAuthProtocolFailure("Invalid authorization capabilities")
            }

        fun resolve(value: String): String =
            if (value.startsWith("/") &&
                !value.startsWith("//")
            ) {
                "$origin$value"
            } else {
                value
            }
        val issuer = data["issuer"]?.let { string("issuer") }
        val authorization = resolve(string("authorization_endpoint"))
        val token = resolve(string("token_endpoint"))
        if ("S256" !in values("code_challenge_methods_supported") || "code" !in values("response_types_supported")) {
            throw UnsupportedOAuthServer()
        }
        if ((issuer != null && !sameOrigin(origin, issuer, rootOnly = true)) || !sameOrigin(origin, authorization) ||
            !sameOrigin(origin, token) ||
            Url(authorization).encodedPath != "/auth/authorize" || Url(token).encodedPath != "/auth/token"
        ) {
            throw OAuthProtocolFailure("Unsupported or inconsistent authorization server")
        }
        return OAuthServerMetadata(issuer, authorization, token)
    }

    private fun sameOrigin(
        origin: String,
        endpoint: String,
        rootOnly: Boolean = false,
    ): Boolean {
        if ('#' in endpoint || '?' in endpoint || '@' in endpoint || '\\' in endpoint) return false
        return try {
            val base = Url(origin)
            val target = Url(endpoint)
            base.protocol == target.protocol && base.host.equals(target.host, ignoreCase = true) &&
                base.port == target.port &&
                (!rootOnly || target.encodedPath in setOf("", "/")) &&
                !target.encodedPath.contains('%') && !target.encodedPath.contains("/../") &&
                !target.encodedPath.contains("/./")
        } catch (_: Exception) {
            false
        }
    }

    internal suspend fun exchangePkce(
        metadata: OAuthServerMetadata,
        exchange: OAuthCodeExchange,
        originalClientId: String,
    ): HAOAuthToken {
        val response =
            client.submitForm(
                url = metadata.tokenEndpoint,
                formParameters =
                    Parameters.build {
                        append("grant_type", "authorization_code")
                        append("code", exchange.code)
                        append("client_id", originalClientId)
                        append("redirect_uri", exchange.redirectUri)
                        append("code_verifier", exchange.verifier)
                    },
            )
        if (response.status != HttpStatusCode.OK) throw OAuthProtocolFailure("Authorization exchange failed")
        return try {
            response.body<HAOAuthToken>().also {
                if (it.accessToken.isBlank()) throw OAuthProtocolFailure("Invalid authorization response")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            throw OAuthProtocolFailure("Invalid authorization response")
        }
    }

    /**
     * Exchanges a refresh token for a new access token.
     *
     * HA's response includes a new [HAOAuthToken.accessToken] and [HAOAuthToken.expiresIn].
     * It typically does NOT return a new [HAOAuthToken.refreshToken] — the original refresh
     * token remains valid until it is revoked or expires after 90 days of inactivity.
     */
    internal suspend fun refreshTokenForClient(
        server: DiscoveredServer,
        refreshToken: String,
        originalClientId: String,
    ): HAOAuthToken {
        val tokenUrl = buildTokenUrl(server)
        val response =
            client
                .submitForm(
                    url = tokenUrl,
                    formParameters =
                        Parameters.build {
                            append("grant_type", "refresh_token")
                            append("refresh_token", refreshToken)
                            append("client_id", originalClientId)
                        },
                )
        val status = response.status
        if (status != HttpStatusCode.OK) {
            val kind =
                when {
                    status == HttpStatusCode.BadRequest -> {
                        val error =
                            try {
                                HAJson
                                    .parseToJsonElement(
                                        response.bodyAsText(),
                                    ).jsonObject["error"]
                                    ?.jsonPrimitive
                                    ?.contentOrNull
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                null
                            }
                        if (error == "invalid_grant") RefreshFailureKind.INVALID_GRANT else RefreshFailureKind.PROTOCOL
                    }

                    status == HttpStatusCode.Unauthorized || status == HttpStatusCode.Forbidden -> {
                        RefreshFailureKind.ACCESS_BLOCKED
                    }

                    status == HttpStatusCode.TooManyRequests || status.value >= 500 -> {
                        RefreshFailureKind.TRANSIENT
                    }

                    else -> {
                        RefreshFailureKind.PROTOCOL
                    }
                }
            throw RefreshFailure(kind)
        }
        return try {
            response.body<HAOAuthToken>().also {
                if (it.accessToken.isBlank()) throw RefreshFailure(RefreshFailureKind.PROTOCOL)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: RefreshFailure) {
            throw e
        } catch (_: Exception) {
            throw RefreshFailure(RefreshFailureKind.PROTOCOL)
        }
    }

    internal suspend fun revoke(
        server: DiscoveredServer,
        refreshToken: String,
    ) {
        val response =
            client.submitForm(
                url = "${serverBaseUrl(server)}/auth/revoke",
                formParameters = Parameters.build { append("token", refreshToken) },
            )
        if (response.status != HttpStatusCode.OK) throw OAuthProtocolFailure("Revocation was not acknowledged")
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

internal fun oauthHttpClient(engine: HttpClientEngine? = null): HttpClient {
    val configure: HttpClientConfig<*>.() -> Unit = {
        followRedirects = false
        install(ContentNegotiation) { json(HAJson) }
    }
    return if (engine == null) HttpClient(provideHttpClientEngine(), configure) else HttpClient(engine, configure)
}

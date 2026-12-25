package pl.onegeekypal.homepurser.auth

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.forms.FormDataContent
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import pl.onegeekypal.homepurser.discovery.DiscoveredServer
import kotlin.test.Test
import kotlin.test.assertEquals

class OAuthTokenRequestTest {
    @Test
    fun refreshUsesSavedClientIdentityRatherThanDefaultAppIdentity() =
        runTest {
            val client =
                oauthHttpClient(
                    MockEngine { request ->
                        assertEquals("https://ha.example:8443/auth/token", request.url.toString())
                        val form = (request.body as FormDataContent).formData
                        assertEquals("refresh_token", form["grant_type"])
                        assertEquals("https://owned-client.example/app", form["client_id"])
                        assertEquals("refresh", form["refresh_token"])
                        respond(
                            """{"access_token":"access","token_type":"Bearer","expires_in":1800}""",
                            HttpStatusCode.OK,
                            headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                    },
                )
            try {
                val token =
                    HAOAuthRepository(client = client).refreshTokenForClient(
                        DiscoveredServer("ha", "Home", "ha.example", 8443, emptyList(), true),
                        "refresh",
                        "https://owned-client.example/app",
                    )
                assertEquals("access", token.accessToken)
            } finally {
                client.close()
            }
        }

    @Test
    fun exchangeAlwaysSendsPkceVerifierAndOriginalClientIdentity() =
        runTest {
            val client =
                oauthHttpClient(
                    MockEngine { request ->
                        val form = (request.body as FormDataContent).formData
                        assertEquals("authorization_code", form["grant_type"])
                        assertEquals("https://owned-client.example/app", form["client_id"])
                        assertEquals("verifier", form["code_verifier"])
                        assertEquals("code", form["code"])
                        assertEquals("https://owned-client.example/oauth/ios/server", form["redirect_uri"])
                        respond(
                            """{"access_token":"access","token_type":"Bearer","refresh_token":"refresh"}""",
                            HttpStatusCode.OK,
                            headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                    },
                )
            try {
                HAOAuthRepository(client = client).exchangePkce(
                    OAuthServerMetadata(
                        "https://ha.example",
                        "https://ha.example/auth/authorize",
                        "https://ha.example/auth/token",
                    ),
                    OAuthCodeExchange("code", "verifier", "https://owned-client.example/oauth/ios/server"),
                    "https://owned-client.example/app",
                )
            } finally {
                client.close()
            }
        }
}

package pl.onegeekypal.homepurser.homeassistant

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.get
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.URLProtocol
import io.ktor.http.headersOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import pl.onegeekypal.homepurser.auth.HAOAuthRepository
import pl.onegeekypal.homepurser.auth.oauthHttpClient
import pl.onegeekypal.homepurser.discovery.DiscoveredServer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class HomeAssistantTransportPolicyTest {
    @Test
    fun allSixSocketPathsUseSelectedTransport() =
        runTest {
            for (secure in listOf(false, true)) {
                val requests = mutableListOf<URLProtocol>()
                val engine =
                    MockEngine { request ->
                        requests += request.url.protocol
                        respond("not a websocket", HttpStatusCode.BadRequest)
                    }
                val client = homeAssistantHttpClient(engine)
                val api =
                    HomeAssistantWebSocketApi(
                        _scope = this,
                        host = "example.invalid",
                        port = 8123,
                        isSecure = secure,
                        _connectionState = null,
                        httpClientProvided = client,
                        log =
                            object : WebSocketLog {
                                override fun d(
                                    tag: String,
                                    message: String,
                                ) = Unit

                                override fun e(
                                    tag: String,
                                    message: String,
                                ) = Unit
                            },
                    )
                try {
                    // MockEngine runs on a real dispatcher. Keep the production timeouts on the
                    // same clock so runTest cannot advance them before the mock handler runs.
                    withContext(Dispatchers.Default) {
                        api.connectAndSubscribeSuspend()
                        api.fetchAllStatesOnce(1, 0)
                        api.fetchRegistries()
                        api.fetchCurrentUser()
                    }
                    assertEquals(List(6) { if (secure) URLProtocol.WSS else URLProtocol.WS }, requests)
                } finally {
                    client.close()
                    engine.close()
                }
            }
        }

    @Test
    fun restUsesSelectedTransport() =
        runTest {
            for (secure in listOf(false, true)) {
                val requests = mutableListOf<String>()
                val client =
                    homeAssistantHttpClient(
                        MockEngine { request ->
                            requests += request.url.toString()
                            respond("[]", HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
                        },
                    )
                val rest =
                    HomeAssistantRestApi(
                        homeAssistantBaseUrl("example.invalid", 8123, secure),
                        { "test-only" },
                        clientProvided = client,
                    )
                assertEquals(emptyList(), rest.getStates())
                assertEquals(listOf("${if (secure) "https" else "http"}://example.invalid:8123/api/states"), requests)
                client.close()
            }
        }

    @Test
    fun runtimeDoesNotFollowRedirects() =
        runTest {
            var requests = 0
            val client =
                homeAssistantHttpClient(
                    MockEngine {
                        requests++
                        respond(
                            "",
                            HttpStatusCode.TemporaryRedirect,
                            headersOf(HttpHeaders.Location, "https://other.invalid/"),
                        )
                    },
                )
            assertEquals(HttpStatusCode.TemporaryRedirect, client.get("https://example.invalid/").status)
            assertEquals(1, requests)
            client.close()
        }

    @Test
    fun oauthTokenExchangeDoesNotFollowRedirects() =
        runTest {
            var requests = 0
            val client =
                oauthHttpClient(
                    MockEngine {
                        requests++
                        respond(
                            "",
                            HttpStatusCode.TemporaryRedirect,
                            headersOf(HttpHeaders.Location, "https://other.invalid/"),
                        )
                    },
                )
            val repository = HAOAuthRepository(client = client)
            val metadata =
                pl.onegeekypal.homepurser.auth.OAuthServerMetadata(
                    "https://example.invalid:8123",
                    "https://example.invalid:8123/auth/authorize",
                    "https://example.invalid:8123/auth/token",
                )
            assertFailsWith<Exception> {
                repository.exchangePkce(
                    metadata,
                    pl.onegeekypal.homepurser.auth.OAuthCodeExchange(
                        "test-only",
                        "verifier",
                        "https://client.invalid/callback",
                    ),
                    "https://client.invalid/",
                )
            }
            assertEquals(1, requests)
            client.close()
        }
}

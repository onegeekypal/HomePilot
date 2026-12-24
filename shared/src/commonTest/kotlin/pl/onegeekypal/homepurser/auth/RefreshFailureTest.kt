package pl.onegeekypal.homepurser.auth

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import pl.onegeekypal.homepurser.discovery.DiscoveredServer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class RefreshFailureTest {
    @Test
    fun invalidGrantRequiresExplicitOAuthError() =
        runTest {
            val cases =
                listOf(
                    Triple(
                        HttpStatusCode.BadRequest,
                        "{\"error\":\"invalid_grant\"}",
                        RefreshFailureKind.INVALID_GRANT,
                    ),
                    Triple(HttpStatusCode.BadRequest, "not json", RefreshFailureKind.PROTOCOL),
                    Triple(HttpStatusCode.BadRequest, "{\"error\":\"invalid_client\"}", RefreshFailureKind.PROTOCOL),
                    Triple(HttpStatusCode.Forbidden, "{}", RefreshFailureKind.ACCESS_BLOCKED),
                    Triple(HttpStatusCode.TooManyRequests, "{}", RefreshFailureKind.TRANSIENT),
                    Triple(HttpStatusCode.ServiceUnavailable, "{}", RefreshFailureKind.TRANSIENT),
                    Triple(HttpStatusCode.OK, "not json", RefreshFailureKind.PROTOCOL),
                )
            for ((status, response, kind) in cases) {
                val client =
                    oauthHttpClient(
                        MockEngine {
                            respond(
                                response,
                                status,
                                headersOf(HttpHeaders.ContentType, "application/json"),
                            )
                        },
                    )
                val repository = HAOAuthRepository(client = client)
                try {
                    val failure =
                        assertFailsWith<RefreshFailure> {
                            repository.refreshTokenForClient(
                                DiscoveredServer("test", null, "example.invalid", 443, emptyList(), true),
                                "secret",
                                "https://client.example/",
                            )
                        }
                    assertEquals(kind, failure.kind)
                } finally {
                    client.close()
                }
            }
        }
}

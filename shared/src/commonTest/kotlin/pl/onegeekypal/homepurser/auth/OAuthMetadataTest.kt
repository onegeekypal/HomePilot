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
import kotlin.test.assertNull

class OAuthMetadataTest {
    @Test
    fun missingMetadataRequiresUpgradeWithoutLegacyRetry() =
        runTest {
            var calls = 0
            val client =
                oauthHttpClient(
                    MockEngine {
                        calls++
                        respond("Not found", HttpStatusCode.NotFound)
                    },
                )
            try {
                val repository = HAOAuthRepository(client = client)
                assertFailsWith<UnsupportedOAuthServer> {
                    repository.discoverCapabilities(
                        DiscoveredServer("a", null, "example.invalid", 443, emptyList(), true),
                        false,
                    )
                }
                assertEquals(1, calls)
            } finally {
                client.close()
            }
        }

    @Test
    fun httpRequiresApprovalBeforeMetadataRequest() =
        runTest {
            var calls = 0
            val client =
                oauthHttpClient(
                    MockEngine {
                        calls++
                        respond("{}")
                    },
                )
            try {
                val repo = HAOAuthRepository(client = client)
                assertFailsWith<OAuthProtocolFailure> {
                    repo.discoverCapabilities(
                        DiscoveredServer("a", null, "example.invalid", 8123, emptyList(), false),
                        false,
                    )
                }
                assertEquals(0, calls)
            } finally {
                client.close()
            }
        }

    @Test
    fun metadataRejectsMissingS256AndCrossOriginEndpoints() =
        runTest {
            val origin = "https://example.invalid:443"
            var tokenEndpoint = "$origin/auth/token"
            var s256 = true
            val client =
                oauthHttpClient(
                    MockEngine {
                        val methods = if (s256) "\"S256\"" else "\"plain\""
                        respond(
                            """{
                              "issuer":"$origin",
                              "authorization_endpoint":"$origin/auth/authorize",
                              "token_endpoint":"$tokenEndpoint",
                              "code_challenge_methods_supported":[$methods],"response_types_supported":["code"]
                            }""",
                            HttpStatusCode.OK,
                            headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                    },
                )
            try {
                val repo = HAOAuthRepository(client = client)
                val server = DiscoveredServer("a", null, "example.invalid", 443, emptyList(), true)
                assertEquals(tokenEndpoint, repo.discoverCapabilities(server, false).tokenEndpoint)
                s256 = false
                assertFailsWith<UnsupportedOAuthServer> { repo.discoverCapabilities(server, false) }
                s256 = true
                tokenEndpoint = "https://attacker.invalid/auth/token"
                assertFailsWith<OAuthProtocolFailure> { repo.discoverCapabilities(server, false) }
            } finally {
                client.close()
            }
        }

    @Test
    fun metadataAcceptsEquivalentDefaultPortAndRelativeEndpointsWithoutInventingIssuer() =
        runTest {
            var omitIssuer = false
            val client =
                oauthHttpClient(
                    MockEngine {
                        val issuer = if (omitIssuer) "" else "\"issuer\":\"https://example.invalid\","
                        respond(
                            """{$issuer
                              "authorization_endpoint":"/auth/authorize","token_endpoint":"/auth/token",
                              "code_challenge_methods_supported":["S256"],"response_types_supported":["code"]
                            }""",
                            HttpStatusCode.OK,
                            headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                    },
                )
            try {
                val repo = HAOAuthRepository(client = client)
                val server = DiscoveredServer("a", null, "example.invalid", 443, emptyList(), true)
                assertEquals("https://example.invalid", repo.discoverCapabilities(server, false).issuer)
                omitIssuer = true
                val metadata = repo.discoverCapabilities(server, false)
                assertNull(metadata.issuer)
                assertEquals("https://example.invalid:443/auth/token", metadata.tokenEndpoint)
            } finally {
                client.close()
            }
        }
}

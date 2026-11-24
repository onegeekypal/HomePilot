package pl.onegeekypal.homepilot.auth

import io.ktor.http.Url
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import pl.onegeekypal.homepilot.connection.ConnectionCommitUncertain
import pl.onegeekypal.homepilot.discovery.DiscoveredServer
import pl.onegeekypal.homepilot.homeassistant.dataModels.CurrentUser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class AuthorizationSessionTest {
    private val server = DiscoveredServer("ha", "Home", "ha.example", 443, emptyList(), true)
    private val metadata =
        OAuthServerMetadata(
            "https://ha.example:443",
            "https://ha.example:443/auth/authorize",
            "https://ha.example:443/auth/token",
        )

    @Test
    fun developmentCallbackRequiresExplicitModeAndExactUri() =
        runTest {
            val session =
                AuthorizationSession(
                    discover = { _, _ -> metadata },
                    exchange = { _, _, _ -> error("No exchange") },
                    probe = { _, _ -> error("No probe") },
                    commit = { _, _, _, _, _, _ -> error("No commit") },
                    publish = {},
                )
            assertNull(session.begin(server, "https://client.example/metadata", IOS_DEVELOPMENT_CALLBACK, "ios", null))
            assertNull(
                session.begin(
                    server,
                    "https://client.example/metadata",
                    "$IOS_DEVELOPMENT_CALLBACK/other",
                    "ios-development",
                    null,
                ),
            )
            val launch =
                assertNotNull(
                    session.begin(
                        server,
                        "https://client.example/metadata",
                        IOS_DEVELOPMENT_CALLBACK,
                        "ios-development",
                        null,
                    ),
                )
            assertEquals(IOS_DEVELOPMENT_CALLBACK, launch.callbackUrl)
            session.cancel()
        }

    @Test
    fun validationTimeoutLeavesRetryableError() =
        runTest {
            var state = AuthorizationUiState()
            val session =
                AuthorizationSession(
                    discover = { _, _ ->
                        delay(9_000)
                        metadata
                    },
                    exchange = { _, _, _ -> error("No exchange") },
                    probe = { _, _ -> error("No probe") },
                    commit = { _, _, _, _, _, _ -> error("No commit") },
                    publish = { state = it },
                )
            assertNull(session.begin(server, "https://callback.example/", "https://callback.example", "ios", null))
            assertEquals("error", state.stage)
            assertTrue(state.error.orEmpty().contains("timed out"))
        }

    @Test
    fun probeTimeoutRevokesIssuedGrant() =
        runTest {
            var state = AuthorizationUiState()
            var revoked = 0
            val session =
                AuthorizationSession(
                    discover = { _, _ -> metadata },
                    exchange = { _, _, _ -> HAOAuthToken("access", "Bearer", refreshToken = "refresh") },
                    probe = { _, _ ->
                        delay(9_000)
                        CurrentUser("id", "User")
                    },
                    commit = { _, _, _, _, _, _ -> error("No commit") },
                    publish = { state = it },
                    revoke = { _, _ -> revoked++ },
                )
            val launch =
                assertNotNull(
                    session.begin(server, "https://callback.example/", "https://callback.example", "ios", null),
                )
            session.acceptCallback("${launch.callbackUrl}?state=${Url(launch.url).parameters["state"]}&code=code")
            assertEquals("error", state.stage)
            assertEquals(1, revoked)
        }

    @Test
    fun externalCancellationCleansIssuedTokenEvenWhenParentIsCancelled() =
        runTest {
            var revoked = 0
            val probeStarted = CompletableDeferred<Unit>()
            val session =
                AuthorizationSession(
                    discover = { _, _ -> metadata },
                    exchange = { _, _, _ -> HAOAuthToken("access", "Bearer", refreshToken = "refresh") },
                    probe = { _, _ ->
                        probeStarted.complete(Unit)
                        CompletableDeferred<CurrentUser>().await()
                    },
                    commit = { _, _, _, _, _, _ -> error("No commit") },
                    publish = {},
                    revoke = { _, _ ->
                        delay(1)
                        revoked++
                    },
                )
            val browser =
                assertNotNull(
                    session.begin(server, "https://callback.example/", "https://callback.example", "ios", null),
                )
            val job =
                launch {
                    session.acceptCallback(
                        "${browser.callbackUrl}?state=${Url(browser.url).parameters["state"]}&code=code",
                    )
                }
            probeStarted.await()
            job.cancelAndJoin()
            assertEquals(1, revoked)
        }

    @Test
    fun cancellationDuringCommitCannotRevokeCommittedCredentials() =
        runTest {
            var state = AuthorizationUiState()
            var revoked = 0
            val started = CompletableDeferred<Unit>()
            val finish = CompletableDeferred<Unit>()
            val session =
                AuthorizationSession(
                    discover = { _, _ -> metadata },
                    exchange = { _, _, _ -> HAOAuthToken("access", "Bearer", refreshToken = "refresh") },
                    probe = { _, _ -> CurrentUser("id", "User") },
                    commit = { _, _, _, _, _, _ ->
                        started.complete(Unit)
                        finish.await()
                    },
                    publish = { state = it },
                    revoke = { _, _ -> revoked++ },
                )
            val browser =
                assertNotNull(
                    session.begin(server, "https://callback.example/", "https://callback.example", "ios", null),
                )
            session.acceptCallback("${browser.callbackUrl}?state=${Url(browser.url).parameters["state"]}&code=code")
            val id = assertNotNull(state.candidate).id
            val job = launch { session.confirm(id) }
            started.await()
            job.cancel()
            finish.complete(Unit)
            job.join()
            assertEquals("complete", state.stage)
            session.cancel()
            assertEquals(0, revoked)
        }

    @Test
    fun uncertainCommitDoesNotRevokePotentiallyActiveGrant() =
        runTest {
            var state = AuthorizationUiState()
            var revoked = 0
            val session =
                AuthorizationSession(
                    discover = { _, _ -> metadata },
                    exchange = { _, _, _ -> HAOAuthToken("access", "Bearer", refreshToken = "refresh") },
                    probe = { _, _ -> CurrentUser("id", "User") },
                    commit = { _, _, _, _, _, _ -> throw ConnectionCommitUncertain() },
                    publish = { state = it },
                    revoke = { _, _ -> revoked++ },
                )
            val browser =
                assertNotNull(
                    session.begin(server, "https://callback.example/", "https://callback.example", "ios", null),
                )
            session.acceptCallback("${browser.callbackUrl}?state=${Url(browser.url).parameters["state"]}&code=code")
            assertTrue(!session.confirm(assertNotNull(state.candidate).id))
            assertNull(state.candidate)
            session.cancel()
            assertEquals(0, revoked)
        }

    @Test
    fun unsupportedServerShowsUpgradeMessageWithoutOpeningBrowserOrExchanging() =
        runTest {
            var state = AuthorizationUiState()
            val session =
                AuthorizationSession(
                    discover = { _, _ -> throw UnsupportedOAuthServer() },
                    exchange = { _, _, _ -> error("Legacy exchange must not run") },
                    probe = { _, _ -> error("No token may be sent") },
                    commit = { _, _, _, _, _, _ -> error("No grant may be saved") },
                    publish = { state = it },
                )
            assertNull(session.begin(server, "https://callback.example/", "https://callback.example", "android", null))
            assertEquals("error", state.stage)
            assertTrue(state.error.orEmpty().contains("Upgrade Home Assistant"))
        }

    @Test
    fun candidateIsPrivateAndOnlyConfirmCommits() =
        runTest {
            var state = AuthorizationUiState()
            var commits = 0
            val session =
                AuthorizationSession(
                    discover = { _, _ -> metadata },
                    exchange = { _, _, _ -> HAOAuthToken("secret-access", "Bearer", refreshToken = "secret-refresh") },
                    probe = { _, _ -> CurrentUser("user", "Alice") },
                    commit = { _, _, _, _, _, _ -> commits++ },
                    publish = { state = it },
                    random = { size -> ByteArray(size) { it.toByte() } },
                )
            val launch =
                assertNotNull(
                    session.begin(server, "https://callback.example/", "https://callback.example", "android", null),
                )
            val stateParameter = Url(launch.url).parameters["state"]!!
            session.acceptCallback("${launch.callbackUrl}?code=abc&state=$stateParameter")
            assertEquals(0, commits)
            assertEquals("Alice", state.candidate?.accountName)
            assertTrue(!state.toString().contains("secret"))
            assertTrue(session.confirm(assertNotNull(state.candidate).id))
            assertEquals(1, commits)
        }

    @Test
    fun cancelFencesLateExchange() =
        runTest {
            var state = AuthorizationUiState()
            val exchange = CompletableDeferred<HAOAuthToken>()
            var probes = 0
            val session =
                AuthorizationSession(
                    discover = { _, _ -> metadata },
                    exchange = { _, _, _ -> exchange.await() },
                    probe = { _, _ ->
                        probes++
                        CurrentUser("user", "Alice")
                    },
                    commit = { _, _, _, _, _, _ -> error("must not commit") },
                    publish = { state = it },
                    random = { size -> ByteArray(size) { it.toByte() } },
                )
            val browser =
                assertNotNull(
                    session.begin(server, "https://callback.example/", "https://callback.example", "ios", null),
                )
            val stateParameter = Url(browser.url).parameters["state"]!!
            val job = launch { session.acceptCallback("${browser.callbackUrl}?code=abc&state=$stateParameter") }
            runCurrent()
            session.cancel()
            exchange.complete(HAOAuthToken("access", "Bearer"))
            job.join()
            assertNull(state.candidate)
            assertEquals(0, probes)
        }

    @Test
    fun httpWithoutExactConsentDoesNotStartDiscovery() =
        runTest {
            var calls = 0
            val session =
                AuthorizationSession(
                    discover = { _, _ ->
                        calls++
                        metadata
                    },
                    exchange = { _, _, _ -> error("unexpected") },
                    probe = { _, _ -> error("unexpected") },
                    commit = { _, _, _, _, _, _ -> error("unexpected") },
                    publish = {},
                )
            assertNull(
                session.begin(
                    server.copy(isSecure = false, port = 8123),
                    "https://callback.example/",
                    "https://callback.example",
                    "android",
                    null,
                ),
            )
            assertEquals(0, calls)
        }
}

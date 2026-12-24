package pl.onegeekypal.homepurser.auth

import io.ktor.http.Url
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal const val DEVELOPMENT_CALLBACK = "com.example.homepurser.debug://oauth/callback"

class OAuthTransactionCoordinatorTest {
    private fun coordinator(clock: () -> Long = { 1000L }): OAuthTransactionCoordinator {
        var next = 0
        return OAuthTransactionCoordinator(
            OAuthClientConfiguration("https://client.example/", "https://callback.example", "android"),
            random = { size -> ByteArray(size) { (++next).toByte() } },
            now = clock,
        )
    }

    @Test
    fun callbackIsOneShotAndBoundToOriginAndState() {
        val coordinator = coordinator()
        val first = coordinator.begin("https://ha.example/auth/authorize", "https://ha.example", null)
        val state = Url(first.url).parameters["state"]!!
        assertEquals("S256", Url(first.url).parameters["code_challenge_method"])
        assertNull(coordinator.consume("${first.callback}?state=wrong&code=x"))
        assertNull(coordinator.consume("${first.callback}?state=$state&state=$state&code=x"))
        assertNull(coordinator.consume("${first.callback}?state=$state&code=x&iss=https%3A%2F%2Fevil"))
        val result = assertNotNull(coordinator.consume("${first.callback}?state=$state&code=x"))
        assertEquals(43, result.verifier.length)
        assertNull(coordinator.consume("${first.callback}?state=$state&code=x"))
        val second = coordinator.begin("https://other.example/auth/authorize", "https://other.example", null)
        assertTrue(first.callback != second.callback)
        assertNull(coordinator.consume("${first.callback}?state=$state&code=x"))
    }

    @Test
    fun cancellationExpiryAndMissingConfigurationFailClosed() {
        assertFails { OAuthTransactionCoordinator(null).begin("https://ha/auth/authorize", "https://ha", null) }
        var time = 0L
        val coordinator = coordinator { time }
        val launch = coordinator.begin("https://ha/auth/authorize", "https://ha", null)
        val state = Url(launch.url).parameters["state"]!!
        coordinator.cancel()
        assertNull(coordinator.consume("${launch.callback}?state=$state&code=x"))
        val next = coordinator.begin("https://ha/auth/authorize", "https://ha", null)
        time = 300_000L
        assertNull(coordinator.consume("${next.callback}?state=${Url(next.url).parameters["state"]}&code=x"))
    }

    @Test
    fun developmentCallbackIsExplicitExactAndSingleUse() {
        val coordinator =
            OAuthTransactionCoordinator(
                OAuthClientConfiguration(
                    "https://client.example/metadata",
                    DEVELOPMENT_CALLBACK,
                    "ios-development",
                ),
            )
        val launch = coordinator.begin("https://ha.example/auth/authorize", "https://ha.example", null)
        val state = Url(launch.url).parameters["state"]!!
        assertEquals(DEVELOPMENT_CALLBACK, launch.callback)
        assertEquals("S256", Url(launch.url).parameters["code_challenge_method"])
        assertNull(coordinator.consume("$DEVELOPMENT_CALLBACK/other?state=$state&code=x"))
        assertNull(coordinator.consume("$DEVELOPMENT_CALLBACK?state=wrong&code=x"))
        assertEquals(
            DEVELOPMENT_CALLBACK,
            assertNotNull(coordinator.consume("$DEVELOPMENT_CALLBACK?state=$state&code=x")).redirectUri,
        )
        assertNull(coordinator.consume("$DEVELOPMENT_CALLBACK?state=$state&code=x"))
        assertFails {
            OAuthTransactionCoordinator(
                OAuthClientConfiguration("https://client.example/", DEVELOPMENT_CALLBACK, "ios"),
            ).begin("https://ha.example/auth/authorize", "https://ha.example", null)
        }
    }

    @Test
    fun developmentCallbackNeedsAReverseDomainSchemeAndExactPath() {
        assertTrue(isIosDevelopmentCallback(DEVELOPMENT_CALLBACK))
        listOf(
            "https://oauth/callback",
            "homepurser://oauth/callback",
            "com.example.homepurser.debug://oauth/other",
            "com.example.homepurser.debug://evil/oauth/callback",
            "\$(HOMEPURSER_DEBUG_URL_SCHEME)://oauth/callback",
            "://oauth/callback",
        ).forEach { assertFalse(isIosDevelopmentCallback(it), it) }
    }
}

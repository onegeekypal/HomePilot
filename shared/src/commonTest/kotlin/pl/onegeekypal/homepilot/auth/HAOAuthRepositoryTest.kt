@file:OptIn(ExperimentalNativeApi::class)

package pl.onegeekypal.homepilot.auth

import pl.onegeekypal.homepilot.discovery.DiscoveredServer
import kotlin.experimental.ExperimentalNativeApi
import kotlin.test.Test
import kotlin.test.assertContains

class HAOAuthRepositoryTest {
    private val repository = HAOAuthRepository()

    private val testServer =
        DiscoveredServer(
            id = "test",
            name = "Test HA",
            host = "homeassistant.local",
            port = 8123,
            addresses = listOf("192.168.1.100"),
            isSecure = false,
        )

    @Test
    fun testBuildAuthorizationUrlContainsResponseTypeCode() {
        val url = repository.buildAuthorizationUrl(testServer, state = "teststate")
        assertContains(url, "response_type=code")
    }

    @Test
    fun testBuildAuthorizationUrlUsesCorrectRedirectUri() {
        val url = repository.buildAuthorizationUrl(testServer, state = "teststate")
        // redirect_uri is same origin as client_id; HA accepts it without IndieAuth lookup
        assertContains(url, "redirect_uri=https%3A%2F%2Fhomepilot.app%2F")
    }

    @Test
    fun testBuildAuthorizationUrlContainsClientId() {
        val url = repository.buildAuthorizationUrl(testServer, state = "teststate")
        assertContains(url, "client_id=https%3A%2F%2Fhomepilot.app%2F")
    }

    @Test
    fun testBuildAuthorizationUrlContainsState() {
        val state = "randomstate123"
        val url = repository.buildAuthorizationUrl(testServer, state = state)
        assertContains(url, "state=$state")
    }

    @Test
    fun testBuildAuthorizationUrlUsesHttpForInsecureServer() {
        val url = repository.buildAuthorizationUrl(testServer, state = "s")
        assert(url.startsWith("http://")) { "Expected http:// scheme, got: $url" }
    }

    @Test
    fun testBuildAuthorizationUrlUsesHttpsForSecureServer() {
        val secureServer = testServer.copy(isSecure = true)
        val url = repository.buildAuthorizationUrl(secureServer, state = "s")
        assert(url.startsWith("https://")) { "Expected https:// scheme, got: $url" }
    }

    @Test
    fun testBuildAuthorizationUrlFormatsScopedIpv6Host() {
        val ipv6Server = testServer.copy(host = "fe80::1234%en0")

        val url = repository.buildAuthorizationUrl(ipv6Server, state = "s")

        assertContains(url, "http://[fe80::1234%25en0]:8123")
    }
}

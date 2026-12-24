package pl.onegeekypal.homepurser.homeassistant

import kotlin.test.Test
import kotlin.test.assertEquals

class HomeAssistantEndpointTest {
    @Test
    fun preservesTransportAndPort() {
        assertEquals("https://example.org:8123", homeAssistantBaseUrl("example.org", 8123, true))
        assertEquals("http://example.org:8123", homeAssistantBaseUrl("example.org", 8123, false))
    }

    @Test
    fun formatsIpv6AuthorityAndZone() {
        assertEquals("https://[::1]:8123", homeAssistantBaseUrl("[::1]", 8123, true))
        assertEquals("http://[fe80::1%25en0]:8123", homeAssistantBaseUrl("fe80::1%en0", 8123, false))
    }
}

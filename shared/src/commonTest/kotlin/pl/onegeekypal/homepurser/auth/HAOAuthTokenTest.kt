package pl.onegeekypal.homepurser.auth

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class HAOAuthTokenTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun testHAOAuthTokenDeserialization() {
        val tokenJson =
            """
            {
                "access_token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9",
                "token_type": "Bearer",
                "expires_in": 1800,
                "ha_auth_provider_type": "homeassistant",
                "ha_auth_provider_id": "homeassistant"
            }
            """.trimIndent()

        val token = json.decodeFromString<HAOAuthToken>(tokenJson)

        assertEquals("eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9", token.accessToken)
        assertEquals("Bearer", token.tokenType)
        assertEquals(1800, token.expiresIn)
        assertEquals("homeassistant", token.haAuthProviderType)
        assertEquals("homeassistant", token.haAuthProviderId)
    }

    @Test
    fun testHAOAuthTokenDeserializationMinimal() {
        val tokenJson =
            """
            {
                "access_token": "sometoken",
                "token_type": "Bearer"
            }
            """.trimIndent()

        val token = json.decodeFromString<HAOAuthToken>(tokenJson)

        assertEquals("sometoken", token.accessToken)
        assertEquals("Bearer", token.tokenType)
        assertNull(token.expiresIn)
        assertNull(token.haAuthProviderType)
        assertNull(token.haAuthProviderId)
    }
}

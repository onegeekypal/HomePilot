package pl.onegeekypal.homepilot.discovery

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class HAOAuthToken(
    @SerialName("access_token") val accessToken: String,
    @SerialName("token_type") val tokenType: String,
    @SerialName("expires_in") val expiresIn: Int? = null,
    @SerialName("ha_auth_provider_type") val haAuthProviderType: String? = null,
    @SerialName("ha_auth_provider_id") val haAuthProviderId: String? = null,
)

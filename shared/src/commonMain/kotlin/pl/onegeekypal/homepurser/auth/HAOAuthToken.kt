package pl.onegeekypal.homepurser.auth

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class HAOAuthToken(
    @SerialName("access_token") val accessToken: String,
    @SerialName("token_type") val tokenType: String,
    @SerialName("expires_in") val expiresIn: Int? = null,
    /** Present on initial authorization_code exchange; absent on refresh_token responses. */
    @SerialName("refresh_token") val refreshToken: String? = null,
    @SerialName("ha_auth_provider_type") val haAuthProviderType: String? = null,
    @SerialName("ha_auth_provider_id") val haAuthProviderId: String? = null,
) {
    /**
     * Returns a safe string representation with token values redacted.
     * Prevents accidental credential leakage in logs or crash reports.
     */
    override fun toString(): String =
        "HAOAuthToken(accessToken=<redacted>, tokenType=$tokenType, expiresIn=$expiresIn, " +
            "refreshToken=${if (refreshToken != null) "<redacted>" else "null"}, " +
            "haAuthProviderType=$haAuthProviderType, haAuthProviderId=$haAuthProviderId)"
}

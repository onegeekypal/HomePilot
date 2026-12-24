package pl.onegeekypal.homepurser.homeassistant.dataModels

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class CurrentUser(
    val id: String,
    val name: String,
    @SerialName("is_owner") val isOwner: Boolean = false,
    @SerialName("is_admin") val isAdmin: Boolean = false,
    val credentials: List<UserCredential> = emptyList(),
    @SerialName("mfa_modules") val mfaModules: List<MfaModule> = emptyList(),
)

@Serializable
data class UserCredential(
    @SerialName("auth_provider_type") val authProviderType: String,
    @SerialName("auth_provider_id") val authProviderId: String? = null,
)

@Serializable
data class MfaModule(
    val id: String,
    val name: String,
    val enabled: Boolean,
)

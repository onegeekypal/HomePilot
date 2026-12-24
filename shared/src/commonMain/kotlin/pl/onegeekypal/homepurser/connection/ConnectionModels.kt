package pl.onegeekypal.homepurser.connection

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.Serializable

/** Opaque application-generated identifiers, not Home Assistant instance or user IDs. */
@Serializable
data class ConnectionId(
    val value: String,
)

@Serializable
data class RouteId(
    val value: String,
)

@Serializable
enum class RouteRole { LOCAL, REMOTE }

@Serializable
data class HttpConsent(
    val endpoint: String,
    val policyVersion: Int,
)

@Serializable
data class RouteRecord(
    val id: RouteId,
    val role: RouteRole,
    val endpoint: String,
    val approvedEndpoint: String?,
    val httpConsent: HttpConsent? = null,
) {
    fun permitsCredentials(): Boolean =
        approvedEndpoint == endpoint &&
            (
                endpoint.startsWith("https://") ||
                    (
                        endpoint.startsWith("http://") && httpConsent?.endpoint == endpoint &&
                            httpConsent.policyVersion > 0
                    )
            )
}

@Serializable
data class GrantReference(
    val epoch: String,
    val revision: Long,
)

@Serializable
data class ConnectionRecord(
    val id: ConnectionId,
    val displayName: String,
    val routes: List<RouteRecord>,
    val selectedRouteId: RouteId?,
    val grant: GrantReference?,
    val accountId: String,
    val accountName: String,
)

@Serializable
data class ConnectionCatalog(
    @EncodeDefault(EncodeDefault.Mode.ALWAYS)
    val schemaVersion: Int = 1,
    val revision: Long = 0,
    val selectedConnectionId: ConnectionId? = null,
    val connections: List<ConnectionRecord> = emptyList(),
)

/** One grant belongs to the connection, never to an individual route. */
@Serializable
data class ConnectionGrant(
    val connectionId: ConnectionId,
    val epoch: String,
    val revision: Long,
    val clientId: String,
    val accessToken: String?,
    val refreshToken: String?,
    val tokenType: String,
    val receivedAtEpochMs: Long? = null,
    val expiresAtEpochMs: Long? = null,
) {
    override fun toString(): String =
        "ConnectionGrant(connectionId=$connectionId, epoch=$epoch, revision=$revision, credentials=<redacted>)"
}

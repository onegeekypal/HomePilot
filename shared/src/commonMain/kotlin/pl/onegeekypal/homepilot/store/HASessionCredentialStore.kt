package pl.onegeekypal.homepilot.store

import pl.onegeekypal.homepilot.auth.HAOAuthToken
import pl.onegeekypal.homepilot.discovery.DiscoveredServer

/**
 * Persists and restores a Home Assistant session (server + OAuth token) using [SecretStore].
 *
 * All values are stored as individual string entries with a `ha_session_` prefix so they sit
 * alongside any other KVault secrets without collisions.
 *
 * Token persistence strategy:
 * - [KEY_REFRESH_TOKEN] is the primary persistent credential. It is long-lived and survives
 *   app restarts. It is the only token needed to obtain a fresh access token.
 * - [KEY_ACCESS_TOKEN] is stored as a convenience for session restore (avoids a forced refresh
 *   on every cold start). It is treated as ephemeral — a 401 from the server triggers a silent
 *   refresh without involving the user.
 */
class HASessionCredentialStore(
    private val secretStore: SecretStore,
) {
    companion object {
        private const val KEY_HOST = "ha_session_host"
        private const val KEY_PORT = "ha_session_port"
        private const val KEY_IS_SECURE = "ha_session_is_secure"
        private const val KEY_SERVER_ID = "ha_session_server_id"
        private const val KEY_SERVER_NAME = "ha_session_server_name"
        private const val KEY_SERVER_ADDRESSES = "ha_session_server_addresses"
        private const val KEY_INSTANCE_UUID = "ha_session_instance_uuid"
        private const val KEY_ACCESS_TOKEN = "ha_session_access_token"
        private const val KEY_REFRESH_TOKEN = "ha_session_refresh_token"
        private const val KEY_TOKEN_TYPE = "ha_session_token_type"
        private const val KEY_EXPIRES_IN = "ha_session_expires_in"
        private const val KEY_AUTH_PROVIDER_TYPE = "ha_session_auth_provider_type"
        private const val KEY_AUTH_PROVIDER_ID = "ha_session_auth_provider_id"

        /** Address list separator — newline is safe for both IP addresses and hostnames. */
        private const val ADDR_SEP = "\n"
    }

    // ── Write ──────────────────────────────────────────────────────────────

    /**
     * Persist [server] and [token] so they survive app restarts.
     *
     * If [token] contains a [HAOAuthToken.refreshToken], it is stored as the primary
     * persistent credential. The access token is stored separately as a convenience;
     * it will be silently refreshed if expired (via a 401 or explicit pre-check).
     */
    fun save(
        server: DiscoveredServer,
        token: HAOAuthToken,
    ) {
        secretStore.putString(KEY_HOST, server.host)
        secretStore.putString(KEY_PORT, server.port.toString())
        secretStore.putString(KEY_IS_SECURE, server.isSecure.toString())
        secretStore.putString(KEY_SERVER_ID, server.id)
        server.name?.let { secretStore.putString(KEY_SERVER_NAME, it) }
            ?: secretStore.remove(KEY_SERVER_NAME)
        secretStore.putString(KEY_SERVER_ADDRESSES, server.addresses.joinToString(ADDR_SEP))
        server.instanceUuid?.let { secretStore.putString(KEY_INSTANCE_UUID, it) }
            ?: secretStore.remove(KEY_INSTANCE_UUID)

        secretStore.putString(KEY_ACCESS_TOKEN, token.accessToken)
        token.refreshToken?.let { secretStore.putString(KEY_REFRESH_TOKEN, it) }
            ?: secretStore.remove(KEY_REFRESH_TOKEN)
        secretStore.putString(KEY_TOKEN_TYPE, token.tokenType)
        token.expiresIn?.let { secretStore.putString(KEY_EXPIRES_IN, it.toString()) }
            ?: secretStore.remove(KEY_EXPIRES_IN)
        token.haAuthProviderType?.let { secretStore.putString(KEY_AUTH_PROVIDER_TYPE, it) }
            ?: secretStore.remove(KEY_AUTH_PROVIDER_TYPE)
        token.haAuthProviderId?.let { secretStore.putString(KEY_AUTH_PROVIDER_ID, it) }
            ?: secretStore.remove(KEY_AUTH_PROVIDER_ID)
    }

    // ── Read ───────────────────────────────────────────────────────────────

    /**
     * Load the persisted session. Returns `null` when no session has been saved yet.
     *
     * Note: a non-null return does **not** guarantee a refresh token is present — [save] removes
     * [KEY_REFRESH_TOKEN] when the token's [HAOAuthToken.refreshToken] is `null`. Use [hasSession]
     * to check whether the session is fully restorable (access token + refresh token present).
     */
    fun load(): Pair<DiscoveredServer, HAOAuthToken>? {
        val host = secretStore.getString(KEY_HOST) ?: return null
        val port = secretStore.getString(KEY_PORT)?.toIntOrNull() ?: return null
        val accessToken = secretStore.getString(KEY_ACCESS_TOKEN) ?: return null

        val isSecure = secretStore.getString(KEY_IS_SECURE)?.toBooleanStrictOrNull() ?: true
        val id = secretStore.getString(KEY_SERVER_ID) ?: host
        val name = secretStore.getString(KEY_SERVER_NAME)
        val addressesRaw = secretStore.getString(KEY_SERVER_ADDRESSES) ?: ""
        val addresses = if (addressesRaw.isBlank()) emptyList() else addressesRaw.split(ADDR_SEP)

        val tokenType = secretStore.getString(KEY_TOKEN_TYPE) ?: "Bearer"
        val refreshToken = secretStore.getString(KEY_REFRESH_TOKEN)
        val expiresIn = secretStore.getString(KEY_EXPIRES_IN)?.toIntOrNull()
        val authProviderType = secretStore.getString(KEY_AUTH_PROVIDER_TYPE)
        val authProviderId = secretStore.getString(KEY_AUTH_PROVIDER_ID)

        val server =
            DiscoveredServer(
                id = id,
                name = name,
                host = host,
                port = port,
                addresses = addresses,
                isSecure = isSecure,
                instanceUuid = secretStore.getString(KEY_INSTANCE_UUID),
            )
        val token =
            HAOAuthToken(
                accessToken = accessToken,
                tokenType = tokenType,
                expiresIn = expiresIn,
                refreshToken = refreshToken,
                haAuthProviderType = authProviderType,
                haAuthProviderId = authProviderId,
            )
        return server to token
    }

    /**
     * Returns the persisted server without requiring a full session load.
     * Used by the token-refresh flow to know which HA instance to call.
     */
    fun loadServer(): DiscoveredServer? {
        val host = secretStore.getString(KEY_HOST) ?: return null
        val port = secretStore.getString(KEY_PORT)?.toIntOrNull() ?: return null
        val isSecure = secretStore.getString(KEY_IS_SECURE)?.toBooleanStrictOrNull() ?: true
        val id = secretStore.getString(KEY_SERVER_ID) ?: host
        val name = secretStore.getString(KEY_SERVER_NAME)
        val addressesRaw = secretStore.getString(KEY_SERVER_ADDRESSES) ?: ""
        val addresses = if (addressesRaw.isBlank()) emptyList() else addressesRaw.split(ADDR_SEP)
        return DiscoveredServer(
            id = id,
            name = name,
            host = host,
            port = port,
            addresses = addresses,
            isSecure = isSecure,
            instanceUuid = secretStore.getString(KEY_INSTANCE_UUID),
        )
    }

    /** Returns the persisted refresh token, or `null` if none is stored. */
    fun loadRefreshToken(): String? = secretStore.getString(KEY_REFRESH_TOKEN)

    /**
     * Updates only the access token after a silent token refresh.
     * The refresh token and server details are left unchanged.
     * If a new [newRefreshToken] is provided (rare for HA), it replaces the stored one.
     */
    fun updateAccessToken(
        newAccessToken: String,
        newRefreshToken: String? = null,
    ) {
        secretStore.putString(KEY_ACCESS_TOKEN, newAccessToken)
        newRefreshToken?.let { secretStore.putString(KEY_REFRESH_TOKEN, it) }
    }

    /**
     * Returns `true` when a fully restorable session is persisted: host, access token, **and**
     * refresh token are all present.
     *
     * This is intentionally stricter than [load], which succeeds without a refresh token.
     * A session without a refresh token cannot survive access-token expiry (silent refresh
     * requires it), so such a session is not considered fully valid here.
     */
    fun hasSession(): Boolean =
        secretStore.contains(KEY_HOST) &&
            secretStore.contains(KEY_ACCESS_TOKEN) &&
            secretStore.contains(KEY_REFRESH_TOKEN)

    // ── Clear ──────────────────────────────────────────────────────────────

    /** Remove all stored session keys. Call this on logout or when refresh fails. */
    fun clear() {
        listOf(
            KEY_HOST,
            KEY_PORT,
            KEY_IS_SECURE,
            KEY_SERVER_ID,
            KEY_SERVER_NAME,
            KEY_SERVER_ADDRESSES,
            KEY_INSTANCE_UUID,
            KEY_ACCESS_TOKEN,
            KEY_REFRESH_TOKEN,
            KEY_TOKEN_TYPE,
            KEY_EXPIRES_IN,
            KEY_AUTH_PROVIDER_TYPE,
            KEY_AUTH_PROVIDER_ID,
        ).forEach { secretStore.remove(it) }
    }
}

package pl.onegeekypal.homepurser.auth

import io.ktor.http.URLBuilder
import io.ktor.http.Url
import pl.onegeekypal.homepurser.store.currentEpochMs

/** Provisioned by the platform build, never a presumed publicly deployed domain. */
internal data class OAuthClientConfiguration(
    val clientId: String,
    val callbackBase: String,
    val platformPath: String,
)

private val iosDevelopmentCallback = Regex("[a-z][a-z0-9-]*(?:\\.[a-z0-9-]+)+://oauth/callback")

/** iOS Debug builds return through a reverse-domain custom URL scheme chosen by the build. */
internal fun isIosDevelopmentCallback(callback: String): Boolean = iosDevelopmentCallback.matches(callback)

internal data class OAuthLaunch(
    val url: String,
    val callback: String,
) {
    override fun toString(): String = "OAuthLaunch(<redacted>)"
}

internal data class OAuthCodeExchange(
    val code: String,
    val verifier: String,
    val redirectUri: String,
) {
    override fun toString(): String = "OAuthCodeExchange(<redacted>)"
}

/** Memory-only, single-attempt transaction state. Never expose this object through UI state. */
internal class OAuthTransactionCoordinator(
    private val config: OAuthClientConfiguration?,
    private val random: (Int) -> ByteArray = SecureOAuthCrypto::randomBytes,
    private val hash: (ByteArray) -> ByteArray = SecureOAuthCrypto::sha256,
    private val now: () -> Long = ::currentEpochMs,
) {
    private data class Pending(
        val state: String,
        val verifier: String,
        val callback: String,
        val issuer: String?,
        val expiresAt: Long,
    )

    private var pending: Pending? = null

    /** Capability and origin validation must be performed by the caller before this point. */
    fun begin(
        authorizationEndpoint: String,
        authorizationOrigin: String,
        issuer: String?,
    ): OAuthLaunch {
        val configuration = config ?: error("Secure sign-in is unavailable: configure an owned callback domain")
        val developmentCallback = configuration.platformPath == "ios-development"
        require(
            if (developmentCallback) {
                isIosDevelopmentCallback(configuration.callbackBase)
            } else {
                configuration.platformPath in listOf("android", "ios") &&
                    configuration.callbackBase.matches(Regex("https://[A-Za-z0-9.-]+(?::[0-9]+)?"))
            },
        )
        require(configuration.clientId.startsWith("https://"))
        val state = base64Url(random(32).also { require(it.size == 32) })
        val verifier = base64Url(random(32).also { require(it.size == 32) })
        val serverKey = base64Url(hash(authorizationOrigin.encodeToByteArray()).also { require(it.size == 32) })
        val callback =
            if (developmentCallback) {
                configuration.callbackBase
            } else {
                "${configuration.callbackBase}/oauth/${configuration.platformPath}/$serverKey"
            }
        val url =
            URLBuilder(authorizationEndpoint)
                .apply {
                    parameters.append("response_type", "code")
                    parameters.append("client_id", configuration.clientId)
                    parameters.append("redirect_uri", callback)
                    parameters.append("state", state)
                    parameters.append("code_challenge", base64Url(hash(verifier.encodeToByteArray())))
                    parameters.append("code_challenge_method", "S256")
                }.buildString()
        pending = Pending(state, verifier, callback, issuer, now() + 300_000L)
        return OAuthLaunch(url, callback)
    }

    fun cancel() {
        pending = null
    }

    fun isPending(): Boolean = pending != null

    fun consume(callbackUrl: String): OAuthCodeExchange? {
        val transaction = pending ?: return null
        if (now() >= transaction.expiresAt) {
            pending = null
            return null
        }
        if ('#' in callbackUrl || callbackUrl.substringBefore('?') != transaction.callback ||
            '?' !in callbackUrl
        ) {
            return null
        }
        val query = callbackUrl.substringAfter('?')
        if (Regex("%(?![0-9A-Fa-f]{2})").containsMatchIn(query)) return null
        val parameters =
            try {
                Url(callbackUrl).parameters
            } catch (_: Exception) {
                return null
            }
        if (parameters.names().any { parameters.getAll(it)?.size != 1 }) return null
        val state = parameters["state"] ?: return null
        if (state != transaction.state) return null
        val issuer = parameters["iss"]
        if (issuer != null && issuer != transaction.issuer) return null
        val code = parameters["code"]
        val error = parameters["error"]
        if ((code == null) == (error == null) || code?.isBlank() == true || error?.isBlank() == true) return null
        pending = null
        return code?.let { OAuthCodeExchange(it, transaction.verifier, transaction.callback) }
    }
}

package pl.onegeekypal.homepurser.auth

import io.ktor.http.Url
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import pl.onegeekypal.homepurser.connection.ConnectionCommitUncertain
import pl.onegeekypal.homepurser.discovery.DiscoveredServer
import pl.onegeekypal.homepurser.homeassistant.dataModels.CurrentUser
import pl.onegeekypal.homepurser.homeassistant.homeAssistantBaseUrl

data class BrowserLaunch(
    val url: String,
    val callbackUrl: String,
) {
    override fun toString(): String = "BrowserLaunch(<redacted>)"
}

data class AuthCandidateSummary(
    val id: String,
    val serverName: String,
    val accountName: String,
    val accountId: String = "",
)

data class AuthorizationUiState(
    val stage: String = "idle",
    val candidate: AuthCandidateSummary? = null,
    val error: String? = null,
)

/** Owns in-memory authorization secrets and never publishes a token in state. */
internal class AuthorizationSession(
    private val discover: suspend (DiscoveredServer, Boolean) -> OAuthServerMetadata,
    private val exchange: suspend (OAuthServerMetadata, OAuthCodeExchange, String) -> HAOAuthToken,
    private val probe: suspend (DiscoveredServer, HAOAuthToken) -> CurrentUser?,
    private val commit: suspend (DiscoveredServer, HAOAuthToken, String, String?, String, String) -> Unit,
    private val publish: (AuthorizationUiState) -> Unit,
    private val random: (Int) -> ByteArray = SecureOAuthCrypto::randomBytes,
    private val revoke: suspend (DiscoveredServer, HAOAuthToken) -> Unit = { _, _ -> },
) {
    private data class Attempt(
        val generation: Long,
        val server: DiscoveredServer,
        val clientId: String,
        val approvedHttpEndpoint: String?,
        val metadata: OAuthServerMetadata,
        val coordinator: OAuthTransactionCoordinator,
    )

    private data class Candidate(
        val attempt: Attempt,
        val token: HAOAuthToken,
        val summary: AuthCandidateSummary,
    )

    private val mutex = Mutex()
    private var generation = 0L
    private var attempt: Attempt? = null
    private var candidate: Candidate? = null

    suspend fun begin(
        server: DiscoveredServer,
        clientId: String,
        callbackBase: String,
        platformPath: String,
        approvedHttpEndpoint: String?,
    ): BrowserLaunch? {
        cancel()
        val epoch =
            mutex.withLock {
                generation++
                attempt?.coordinator?.cancel()
                attempt = null
                candidate = null
                publish(AuthorizationUiState(stage = "validating"))
                generation
            }
        val endpoint = homeAssistantBaseUrl(server.host, server.port, server.isSecure)
        val client =
            try {
                Url(clientId)
            } catch (_: Exception) {
                null
            }
        val callback =
            try {
                Url(callbackBase)
            } catch (_: Exception) {
                null
            }
        val developmentCallback = platformPath == "ios-development" && isIosDevelopmentCallback(callbackBase)
        if ((!server.isSecure && approvedHttpEndpoint != endpoint) || server.port !in 1..65535 ||
            !server.host.removeSurrounding("[", "]").matches(Regex("[A-Za-z0-9:._%~-]+")) ||
            client == null || client.protocol.name != "https" ||
            (
                !developmentCallback &&
                    (callback == null || client.host != callback.host || client.port != callback.port)
            ) ||
            clientId.any { it == '@' || it == '?' || it == '#' || it == '\\' } ||
            (!developmentCallback && !callbackBase.matches(Regex("https://[A-Za-z0-9.-]+(?::[0-9]+)?"))) ||
            platformPath !in listOf("android", "ios", "ios-development")
        ) {
            fail(epoch, "Secure sign-in configuration or exact HTTP consent is required")
            return null
        }
        return try {
            val metadata =
                authorizationStep(8_000L) { discover(server, !server.isSecure && approvedHttpEndpoint == endpoint) }
            val coordinator =
                OAuthTransactionCoordinator(
                    OAuthClientConfiguration(clientId, callbackBase, platformPath),
                    random = random,
                )
            val launch = coordinator.begin(metadata.authorizationEndpoint, endpoint, metadata.issuer)
            mutex.withLock {
                if (generation != epoch) return@withLock null
                attempt = Attempt(epoch, server, clientId, approvedHttpEndpoint, metadata, coordinator)
                publish(AuthorizationUiState(stage = "browser"))
                BrowserLaunch(launch.url, launch.callback)
            }
        } catch (e: CancellationException) {
            withContext(NonCancellable) { fail(epoch, "Sign-in was canceled") }
            throw e
        } catch (_: AuthorizationStepTimeout) {
            fail(epoch, "Server validation timed out. Retry sign-in.")
            null
        } catch (_: UnsupportedOAuthServer) {
            fail(
                epoch,
                "Upgrade Home Assistant: this app requires authorization metadata and S256 PKCE. Legacy sign-in is not supported.",
            )
            null
        } catch (_: Exception) {
            fail(epoch, "Unable to start secure sign-in for this server")
            null
        }
    }

    suspend fun acceptCallback(url: String) {
        val accepted =
            mutex.withLock {
                val current = attempt ?: return
                val code = current.coordinator.consume(url)
                if (code == null) {
                    if (!current.coordinator.isPending()) {
                        attempt = null
                        publish(AuthorizationUiState(stage = "error", error = "Sign-in was canceled or expired"))
                    }
                    return
                }
                attempt = null
                publish(AuthorizationUiState(stage = "verifying"))
                current to code
            }
        val current = accepted.first
        var issuedToken: HAOAuthToken? = null
        try {
            val token = authorizationStep(8_000L) { exchange(current.metadata, accepted.second, current.clientId) }
            issuedToken = token
            if (mutex.withLock { generation != current.generation }) {
                discard(current.server, token)
                return
            }
            val user = authorizationStep(8_000L) { probe(current.server, token) } ?: error("Identity probe failed")
            require(user.id.isNotBlank() && user.name.isNotBlank())
            val retained =
                mutex.withLock {
                    if (generation != current.generation) return@withLock false
                    val id = base64Url(random(32))
                    val summary =
                        AuthCandidateSummary(id, current.server.name ?: current.server.host, user.name, user.id)
                    candidate = Candidate(current, token, summary)
                    publish(AuthorizationUiState(stage = "confirm", candidate = summary))
                    true
                }
            if (!retained) discard(current.server, token)
        } catch (e: CancellationException) {
            issuedToken?.let { discard(current.server, it) }
            withContext(NonCancellable) { fail(current.generation, "Sign-in was canceled") }
            throw e
        } catch (_: AuthorizationStepTimeout) {
            issuedToken?.let { discard(current.server, it) }
            fail(current.generation, "Account verification timed out. Retry sign-in.")
        } catch (_: Exception) {
            issuedToken?.let { discard(current.server, it) }
            fail(current.generation, "Unable to verify the signed-in account")
        }
    }

    suspend fun confirm(id: String): Boolean {
        currentCoroutineContext().ensureActive()
        // Transfer token ownership and clear the candidate inside the same protected
        // local commit boundary, including cancellation during IO dispatcher hops.
        return withContext(NonCancellable) {
            mutex.withLock {
                val current = candidate ?: return@withLock false
                if (current.summary.id != id || generation != current.attempt.generation) return@withLock false
                try {
                    commit(
                        current.attempt.server,
                        current.token,
                        current.attempt.clientId,
                        current.attempt.approvedHttpEndpoint,
                        current.summary.accountId,
                        current.summary.accountName,
                    )
                    candidate = null
                    generation++
                    publish(AuthorizationUiState(stage = "complete"))
                    true
                } catch (_: ConnectionCommitUncertain) {
                    candidate = null
                    generation++
                    publish(
                        AuthorizationUiState(
                            stage = "error",
                            error =
                                "Save status is uncertain. Reconnect after unlocking storage; " +
                                    "do not repeat this authorization.",
                        ),
                    )
                    false
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    publish(
                        AuthorizationUiState(
                            stage = "confirm",
                            candidate = current.summary,
                            error = "Unable to save the connection",
                        ),
                    )
                    false
                }
            }
        }
    }

    suspend fun cancel() {
        val abandoned =
            mutex.withLock {
                generation++
                attempt?.coordinator?.cancel()
                attempt = null
                val abandoned = candidate
                candidate = null
                publish(AuthorizationUiState())
                abandoned
            }
        abandoned?.let { discard(it.attempt.server, it.token) }
    }

    private suspend fun discard(
        server: DiscoveredServer,
        token: HAOAuthToken,
    ) {
        revokeWithinDeadline { revoke(server, token) }
    }

    private suspend fun fail(
        epoch: Long,
        message: String,
    ) = mutex.withLock {
        if (epoch == generation) publish(AuthorizationUiState(stage = "error", error = message))
    }
}

package pl.onegeekypal.homepurser.auth

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

internal class AuthorizationStepTimeout : Exception("Authorization operation timed out")

private data class Completed<T>(
    val value: T,
)

/** Only our own deadline becomes a retryable timeout; outer cancellation still propagates. */
internal suspend fun <T> authorizationStep(
    timeoutMs: Long,
    action: suspend () -> T,
): T = withTimeoutOrNull(timeoutMs) { Completed(action()) }?.value ?: throw AuthorizationStepTimeout()

/** Cleanup cannot inherit an already-cancelled job, but always has its own short deadline. */
internal suspend fun revokeWithinDeadline(
    timeoutMs: Long = 3_000L,
    action: suspend () -> Unit,
): Boolean =
    withContext(NonCancellable) {
        try {
            withTimeoutOrNull(timeoutMs) {
                action()
                true
            } ?: false
        } catch (_: Exception) {
            false
        }
    }

package pl.onegeekypal.homepurser.homeassistant

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import pl.onegeekypal.homepurser.connection.RuntimeSession

internal data class OverviewSessionOwner(
    val instanceId: String,
    val generation: Long,
    val connectionEpoch: Long,
    val websocketEpoch: Long,
)

/** Identifies an activation, not a server: A→B→A always has a different generation. */
internal data class ActiveConnectionOwner(
    val connectionId: String,
    val generation: Long,
)

/** Keep runtime address ownership and never publish an older or different account grant. */
internal fun RuntimeSession.withRefreshedGrant(incoming: RuntimeSession): RuntimeSession? {
    if (connectionId != incoming.connectionId || grant.epoch != incoming.grant.epoch) return null
    return if (incoming.grant.revision > grant.revision) copy(grant = incoming.grant) else this
}

/** Shared owner gate; local IO finishes before activation/sign-out can take this mutex. */
internal suspend fun <T> withConnectionOwner(
    mutex: Mutex,
    current: () -> ActiveConnectionOwner?,
    expected: ActiveConnectionOwner,
    block: suspend () -> T,
): T? = mutex.withLock { if (current() == expected) block() else null }

internal data class OverviewTemperatureUnitSnapshot(
    val owner: OverviewSessionOwner,
    val revision: Long,
    val unit: String?,
)

internal class OverviewRoutineUncertainException : Exception("Request outcome is uncertain; it was not retried")

internal class OverviewRequestRejectedException : Exception("Request rejected by Home Assistant")

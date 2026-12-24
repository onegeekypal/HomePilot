package pl.onegeekypal.homepurser.dashboard

import pl.onegeekypal.homepurser.homeassistant.LiveEntitySnapshot
import pl.onegeekypal.homepurser.homeassistant.OverviewSessionOwner
import pl.onegeekypal.homepurser.homeassistant.RegistrySnapshot
import pl.onegeekypal.homepurser.homeassistant.overviewSnapshotsReady
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DashboardSnapshotReadinessTest {
    private val owner = OverviewSessionOwner("server", 7, 4, 3)
    private val live =
        LiveEntitySnapshot(hasCompleted = true, instanceId = "server", generation = 7, connectionEpoch = 3)
    private val registry =
        RegistrySnapshot(hasCompleted = true, instanceId = "server", generation = 7, connectionEpoch = 3)

    @Test
    fun completeSnapshotsAreLiveAndAcceptCommands() {
        val readiness = dashboardSnapshotReadiness(live, registry, owner)

        assertTrue(readiness.displayReady)
        assertTrue(readiness.commandsReady)
        assertFalse(readiness.isLoading)
        assertFalse(readiness.hasBlockingFailure)
        assertNull(readiness.refreshNotice)
    }

    @Test
    fun registryRefreshKeepsTheDashboardLiveButHoldsCommands() {
        val refreshing = registry.copy(isRefreshing = true)
        val readiness = dashboardSnapshotReadiness(live, refreshing, owner)

        assertTrue(readiness.displayReady)
        assertFalse(readiness.isLoading)
        assertFalse(readiness.commandsReady)
        assertNull(readiness.refreshNotice)
        // Mirrors the repository gate, which refuses overview commands during a refresh.
        assertFalse(overviewSnapshotsReady(owner, live, refreshing, 3, 3, 0))
    }

    @Test
    fun failedRefreshShowsANonBlockingNoticeWithTheLastGoodRegistry() {
        val failed = registry.copy(error = "Could not load all room and device information. Reconnect to retry.")
        val readiness = dashboardSnapshotReadiness(live, failed, owner)

        assertTrue(readiness.displayReady)
        assertFalse(readiness.hasBlockingFailure)
        assertFalse(readiness.commandsReady)
        assertEquals(DASHBOARD_REGISTRY_REFRESH_NOTICE, readiness.refreshNotice)
    }

    @Test
    fun firstRegistryLoadStillCountsAsLoading() {
        val firstLoad = registry.copy(hasCompleted = false, isRefreshing = true)
        val readiness = dashboardSnapshotReadiness(live, firstLoad, owner)

        assertFalse(readiness.displayReady)
        assertTrue(readiness.isLoading)
        assertFalse(readiness.commandsReady)
    }

    @Test
    fun firstRegistryLoadFailureIsBlocking() {
        val failed = registry.copy(hasCompleted = false, error = "Could not load")
        val readiness = dashboardSnapshotReadiness(live, failed, owner)

        assertFalse(readiness.displayReady)
        assertTrue(readiness.hasBlockingFailure)
        assertNull(readiness.refreshNotice)
    }

    @Test
    fun liveStateProblemsStillBlockTheDashboard() {
        assertFalse(dashboardSnapshotReadiness(live.copy(isRefreshing = true), registry, owner).displayReady)
        assertTrue(dashboardSnapshotReadiness(live.copy(error = "states"), registry, owner).hasBlockingFailure)
        assertFalse(dashboardSnapshotReadiness(live.copy(hasCompleted = false), registry, owner).displayReady)
    }

    @Test
    fun snapshotsFromAnotherConnectionOrOwnerAreNeverReady() {
        assertFalse(dashboardSnapshotReadiness(live, registry.copy(connectionEpoch = 2), owner).displayReady)
        assertFalse(dashboardSnapshotReadiness(live, registry.copy(generation = 6), owner).sameOwner)
        assertFalse(dashboardSnapshotReadiness(live, registry, owner.copy(websocketEpoch = 4)).displayReady)
        assertFalse(dashboardSnapshotReadiness(live, registry, null).displayReady)
    }
}

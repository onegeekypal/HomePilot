package pl.onegeekypal.homepilot.dashboard

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import pl.onegeekypal.homepilot.connection.ConnectionId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DashboardConnectionRepositoryTest {
    @Test
    fun sameInstanceAccountsKeepSeparateLayoutsAndSelections() =
        runTest {
            val repository = DashboardRepository(this, null)
            val first = ConnectionId("account-a")
            val second = ConnectionId("account-b")
            val sharedId = DashboardDefinition("same-id", "Shared ID", rank = 0)
            repository.createDashboard(first, sharedId)
            repository.createDashboard(second, sharedId)
            val firstExtra = repository.createDashboard(first, "First only")
            val secondExtra = repository.createDashboard(second, "Second only")
            repository.selectDashboard(first, sharedId.id)
            repository.renameDashboard(second, sharedId.id, "Second account")

            val firstDashboards = requireNotNull(repository.observe(first).first())
            val secondDashboards = requireNotNull(repository.observe(second).first())
            assertEquals(sharedId.id, firstDashboards.activeDashboardId)
            assertEquals(secondExtra, secondDashboards.activeDashboardId)
            assertEquals("Shared ID", firstDashboards.dashboards.first { it.id == sharedId.id }.name)
            assertEquals("Second account", secondDashboards.dashboards.first { it.id == sharedId.id }.name)
            assertTrue(firstDashboards.dashboards.any { it.id == firstExtra })
            assertFalse(secondDashboards.dashboards.any { it.id == firstExtra })
            assertEquals(setOf(first.value, second.value), repository.document.value.connections.keys)
        }

    @Test
    fun editAndDeleteDoNotChangeAnotherConnection() =
        runTest {
            val repository = DashboardRepository(this, null)
            val first = ConnectionId("first")
            val other = ConnectionId("other")
            assertNull(repository.observe(first).first())
            val original = DashboardDefinition("same-id", "Original", rank = 0)
            repository.createDashboard(first, original)
            repository.createDashboard(other, original)
            val beforeOther = repository.observe(other).first()
            repository.commitDashboardDraft(
                first,
                original.id,
                original,
                original.copy(containers = listOf(DashboardContainerDefinition("block", rank = 0))),
            )
            val extra = repository.createDashboard(first, "Extra")
            repository.deleteDashboard(first, extra)
            assertEquals(
                1,
                repository
                    .observe(first)
                    .first()
                    ?.dashboards
                    ?.single()
                    ?.containers
                    ?.size,
            )
            assertEquals(beforeOther, repository.observe(other).first())
        }
}

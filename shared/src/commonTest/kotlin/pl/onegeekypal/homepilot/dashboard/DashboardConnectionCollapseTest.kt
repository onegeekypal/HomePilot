package pl.onegeekypal.homepilot.dashboard

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DashboardConnectionCollapseTest {
    @Test
    fun sameDashboardAndBlockArePrivateToConnection() =
        runTest {
            val store = DashboardCollapseStore(null)
            store.setCollapsed("account_a", "same_dashboard", "same_block", true)
            assertTrue(store.isCollapsed("account_a", "same_dashboard", "same_block"))
            assertFalse(store.isCollapsed("account_b", "same_dashboard", "same_block"))
            store.setCollapsed("account_b", "same_dashboard", "same_block", true)
            store.setCollapsed("account_a", "same_dashboard", "same_block", false)
            assertTrue(store.isCollapsed("account_b", "same_dashboard", "same_block"))
        }
}

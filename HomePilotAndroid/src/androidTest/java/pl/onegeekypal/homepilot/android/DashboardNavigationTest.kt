package pl.onegeekypal.homepilot.android

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import pl.onegeekypal.homepilot.dashboard.DashboardSummary
import pl.onegeekypal.homepilot.homeassistant.dataModels.ConnectionState

class DashboardNavigationTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun selectedChipExposesSelectionAndSwitchesDashboard() {
        var selectedId: String? = null
        val dashboards =
            listOf(
                DashboardSummary("home", "Home", 0, 2),
                DashboardSummary("energy", "Energy", 1, 4),
            )

        compose.setContent {
            MaterialTheme {
                DashboardNavigationRow(
                    dashboards = dashboards,
                    activeDashboardId = "home",
                    onSelect = { selectedId = it },
                    onManage = {},
                )
            }
        }

        compose.onNodeWithTag("dashboardChip-home").assertIsSelected()
        compose.onNodeWithTag("dashboardChip-energy").performClick()
        compose.runOnIdle { assertEquals("energy", selectedId) }
    }

    @Test
    fun offlineBannerRetriesAndConnectedStateHidesIt() {
        var retries = 0
        compose.setContent {
            MaterialTheme {
                DashboardConnectionBanner(ConnectionState.Disconnected) { retries += 1 }
            }
        }

        assertEquals(1, compose.onAllNodesWithTag("dashboardConnectionBanner").fetchSemanticsNodes().size)
        compose.onNodeWithTag("dashboardReconnect").performClick()
        compose.runOnIdle { assertEquals(1, retries) }

        compose.setContent {
            MaterialTheme {
                DashboardConnectionBanner(ConnectionState.Connected) { retries += 1 }
            }
        }
        assertEquals(0, compose.onAllNodesWithTag("dashboardConnectionBanner").fetchSemanticsNodes().size)
    }
}

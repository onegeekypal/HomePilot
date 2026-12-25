package pl.onegeekypal.homepurser.android

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import pl.onegeekypal.homepurser.dashboard.MockDashboardViewModel
import pl.onegeekypal.homepurser.dashboard.WidgetSize
import pl.onegeekypal.homepurser.homeassistant.dataModels.ConnectionState

class DashboardNavigationTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun homeOpensCategoriesAndEditingShowsRemoveBadges() {
        val viewModel = MockDashboardViewModel()
        compose.setContent {
            MaterialTheme {
                DashboardPagesScreen(viewModel, ConnectionState.Connected, onReconnect = {})
            }
        }

        compose.onNodeWithTag("statusChip_Lights").performClick()
        compose.onNodeWithTag("pageBackHome").assertExists()
        compose.onNodeWithTag("bulkAction_category:Lights").assertExists()
        compose.onNodeWithTag("pageBackHome").performClick()

        compose.runOnIdle { viewModel.beginPageEditing() }
        compose.onNodeWithTag("pageEditDone").assertExists()
        val removeBadges = compose.onAllNodes(hasTestTagStartingWith("editRemove_")).fetchSemanticsNodes().size
        assertEquals(true, removeBadges > 0)
    }

    private fun hasTestTagStartingWith(prefix: String) =
        SemanticsMatcher("testTag starts with $prefix") { node ->
            node.config.getOrNull(SemanticsProperties.TestTag)?.startsWith(prefix) == true
        }

    @Test
    fun offlineBannerRetriesAndConnectedStateHidesIt() {
        var retries = 0
        // Content can be set once per test, so the connection changes through state instead.
        var connection by mutableStateOf<ConnectionState>(ConnectionState.Disconnected)
        compose.setContent {
            MaterialTheme {
                DashboardConnectionBanner(connection) { retries += 1 }
            }
        }

        assertEquals(1, compose.onAllNodesWithTag("dashboardConnectionBanner").fetchSemanticsNodes().size)
        compose.onNodeWithTag("dashboardReconnect").performClick()
        compose.runOnIdle { assertEquals(1, retries) }

        compose.runOnIdle { connection = ConnectionState.Connected }
        assertEquals(0, compose.onAllNodesWithTag("dashboardConnectionBanner").fetchSemanticsNodes().size)
    }

    @Test
    fun roomCardsHideShowAndCustomiseInEditMode() {
        val viewModel = MockDashboardViewModel()
        compose.setContent {
            MaterialTheme {
                DashboardPagesScreen(viewModel, ConnectionState.Connected, onReconnect = {})
            }
        }
        compose.runOnIdle { viewModel.beginPageEditing() }

        compose.onNodeWithTag("roomHide_bathroom").performScrollTo().performClick()
        assertEquals(0, compose.onAllNodesWithTag("roomCard_bathroom").fetchSemanticsNodes().size)
        compose.onNodeWithTag("showHiddenRooms").performScrollTo().performClick()
        compose.onNodeWithText("Bathroom").performClick()
        compose.onNodeWithTag("roomHide_bathroom").assertExists()

        // Tapping a card in edit mode opens Customise Room.
        compose.onNodeWithTag("roomCard_kitchen", useUnmergedTree = true).performScrollTo().performClick()
        compose.onNodeWithTag("roomCustomiseSheet").assertExists()
        compose.onNodeWithText("Wide").performClick()
        compose.runOnIdle {
            assertEquals(
                WidgetSize.Wide,
                viewModel.pageState.value.rooms
                    .single { it.areaId == "kitchen" }
                    .size,
            )
        }
    }
}

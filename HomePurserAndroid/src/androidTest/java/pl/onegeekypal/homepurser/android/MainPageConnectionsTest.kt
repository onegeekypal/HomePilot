package pl.onegeekypal.homepurser.android

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.espresso.Espresso
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.FlowPreview
import org.junit.Rule
import org.junit.Test
import pl.onegeekypal.homepurser.store.setCacheAndFiles

/**
 * The app shell (MainPageView, on the app's own Koin graph): Connections are not in any
 * tab's top bar, and the profile sheet behind the avatar holds them. Matches the iOS
 * DashboardUITests check.
 */
@OptIn(ExperimentalTestApi::class, FlowPreview::class)
class MainPageConnectionsTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun connectionsAreReachedOnlyFromTheProfile() {
        // MainActivity does this before its content; the shared stores need the paths.
        setCacheAndFiles(InstrumentationRegistry.getInstrumentation().targetContext)
        compose.setContent { MyApplicationTheme { MainPageView() } }

        // Servers is left out: its content lists servers, not the top bar.
        for (tab in listOf("Dashboard", "Agenda", "Registries", "Messages")) {
            compose.onNode(hasText(tab) and isTab).performClick()
            compose.waitForIdle()
            compose.onNodeWithTag("accountToolbarButton").assertExists("$tab has the avatar")
            compose.onNodeWithText("Connections").assertDoesNotExist()
        }

        compose.onNodeWithTag("accountToolbarButton").performClick()
        compose.onNodeWithTag("profileSheetList").performScrollToNode(hasText("Connections"))
        compose.onNodeWithText("Connections").assertExists()
    }

    @Test
    fun profileSetupKeepsManualHttpConsent() {
        setCacheAndFiles(InstrumentationRegistry.getInstrumentation().targetContext)
        compose.setContent { MyApplicationTheme { MainPageView() } }

        compose.onNodeWithText("Home Assistant not configured").assertExists()
        compose.onNode(hasText("Messages") and isTab).performClick()
        compose.onNodeWithText("Messages coming soon").assertExists()
        compose.onNode(hasText("Registries") and isTab).performClick()
        compose.onNodeWithText("Registries coming soon").assertExists()

        compose.onNodeWithTag("accountToolbarButton").performClick()
        compose.onNodeWithTag("profileSheetList").performScrollToNode(hasText("Add connection / sign in"))
        compose.onNodeWithText("Add connection / sign in").performClick()

        compose.onNode(hasSetTextAction()).performTextInput("http://home.example:8123")
        Espresso.closeSoftKeyboard()
        compose.onNodeWithText("Continue").performClick()
        compose.waitUntilAtLeastOneExists(hasText("Use an unencrypted connection?"), 5_000)
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("Connect Home Assistant").assertExists()
    }

    // The bottom navigation items; tab names can also appear in a screen's content.
    private val isTab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
}

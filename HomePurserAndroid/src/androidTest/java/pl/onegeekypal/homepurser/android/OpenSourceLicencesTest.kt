package pl.onegeekypal.homepurser.android

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.espresso.Espresso
import org.junit.Rule
import org.junit.Test

/** Profile → About → Open source licences, on the notices bundled in the app's assets. */
@OptIn(ExperimentalTestApi::class)
class OpenSourceLicencesTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun aComponentShowsItsBundledLicenceAndBackReturnsToTheList() {
        // In the sheet, as in the app: the system back gesture has to reach the detail first.
        compose.setContent { MaterialTheme { OpenSourceLicencesSheet(onDismiss = {}) } }

        compose.waitUntilAtLeastOneExists(hasText("Accompanist Drawable Painter"), 5_000)
        compose.onNodeWithTag("licenceSearch").performTextInput("slf4j")
        Espresso.closeSoftKeyboard()
        compose.onNodeWithText("Accompanist Drawable Painter").assertDoesNotExist()
        compose.onNodeWithText("SLF4J API").performClick()

        val licence = hasText("Permission is hereby granted", substring = true)
        compose.waitUntilAtLeastOneExists(hasTestTag("licenceDetail"), 5_000)
        compose.waitUntil(5_000) {
            runCatching { compose.onNodeWithTag("licenceDetail").performScrollToNode(licence) }.isSuccess
        }

        Espresso.pressBack()
        compose.onNodeWithTag("licenceList").assertExists()
        compose.onNodeWithText("SLF4J API").assertExists()
    }
}

package pl.onegeekypal.homepurser.android

import pl.onegeekypal.homepurser.licences.ThirdPartyNotices
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** The real third-party/ folder, which both apps bundle as it is. */
class BundledNoticesTest {
    private val folder = File("../third-party")

    @Test
    fun everyEntryHasItsLicenceTexts() {
        for (platform in listOf("android", "ios")) {
            val notices = ThirdPartyNotices.forPlatform(folder.resolve("notices.json").readText(), platform)
            assertTrue(notices.isNotEmpty(), "$platform has notices")
            for (notice in notices) {
                assertTrue(notice.texts.isNotEmpty(), "${notice.id} names a licence text")
                for (text in notice.texts) {
                    assertTrue(folder.resolve("texts/$text").readText().isNotBlank(), "${notice.id}: $text")
                }
            }
        }
    }
}

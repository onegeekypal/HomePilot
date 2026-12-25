package pl.onegeekypal.homepurser.licences

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ThirdPartyNoticesTest {
    private val json =
        """
        {"schemaVersion": 1, "components": [
          {"id": "alpha", "name": "Alpha", "version": "1.0", "platforms": ["android", "ios"],
           "licence": "Apache-2.0", "copyright": "Copyright Alpha", "url": "https://example.com/alpha",
           "texts": ["Apache-2.0.txt", "NOTICE-alpha.txt"], "modules": {"android": ["a:a:1.0"]}},
          {"id": "beta", "name": "Beta", "version": "alpha 1.0", "platforms": ["ios"],
           "licence": "MIT", "copyright": null, "url": "https://example.com/beta",
           "texts": ["beta.txt"], "embeddedIn": "alpha", "remark": "Copied code."}
        ]}
        """.trimIndent()

    @Test
    fun eachPlatformGetsOnlyItsOwnEntries() {
        assertEquals(listOf("alpha"), ThirdPartyNotices.forPlatform(json, "android").map { it.id })
        assertEquals(listOf("alpha", "beta"), ThirdPartyNotices.forPlatform(json, "ios").map { it.id })
    }

    @Test
    fun textsRemarkAndContainingComponentAreKept() {
        val (alpha, beta) = ThirdPartyNotices.forPlatform(json, "ios")
        assertEquals(listOf("Apache-2.0.txt", "NOTICE-alpha.txt"), alpha.texts)
        assertNull(alpha.partOf)
        assertNull(beta.copyright)
        assertEquals("Copied code.", beta.remark)
        assertEquals("Alpha", beta.partOf)
    }

    @Test
    fun searchMatchesNameAndLicence() {
        val alpha = ThirdPartyNotices.forPlatform(json, "android").single()
        assertTrue(alpha.matches(""))
        assertTrue(alpha.matches(" alph "))
        assertTrue(alpha.matches("apache"))
        assertFalse(alpha.matches("MIT"))
    }
}

package pl.onegeekypal.homepurser.store

import platform.Security.*
import kotlin.test.*

class KeychainBackendTest {
    private class Driver : KeychainDriver {
        var clearStatus = errSecItemNotFound
        var readStatus = errSecItemNotFound
        var deleteStatus = errSecItemNotFound
        var clears = 0

        override fun read(key: String) = readStatus to if (readStatus == errSecSuccess) "secret" else null

        override fun write(
            key: String,
            value: String,
        ) = errSecSuccess

        override fun delete(key: String) = deleteStatus

        override fun clearService(): Int {
            clears++
            return clearStatus
        }
    }

    @Test
    fun emptyFirstInstallInitializesOnceWithoutThrowing() {
        val driver = Driver()
        var installed = false
        val backend = IosKeychainBackend(driver, { installed }, { installed = true })
        assertEquals(SecretRead.Absent, backend.read("key"))
        assertTrue(installed)
        assertTrue(backend.delete("key"))
        assertEquals(1, driver.clears)
    }

    @Test
    fun unavailableCleanupRetainsMarkerForRetryAndDoesNotPretendAbsent() {
        val driver = Driver().apply { clearStatus = errSecInteractionNotAllowed }
        var installed = false
        val backend = IosKeychainBackend(driver, { installed }, { installed = true })
        assertEquals(SecretRead.Unavailable, backend.read("key"))
        assertFalse(installed)
        driver.clearStatus = errSecItemNotFound
        assertEquals(SecretRead.Absent, backend.read("key"))
        assertTrue(installed)
    }

    @Test
    fun lockedReadsAndDeletesAreFailuresNotMissingItems() {
        val driver =
            Driver().apply {
                readStatus = errSecInteractionNotAllowed
                deleteStatus = errSecInteractionNotAllowed
            }
        val backend = IosKeychainBackend(driver, { true }, { error("Must not clear an existing installation") })
        val store = SecretStore(backend)
        assertFailsWith<SecretStorageUnavailable> { store.getString("key") }
        assertFalse(store.remove("key"))
        assertEquals(0, driver.clears)
        driver.readStatus = errSecSuccess
        assertEquals("secret", store.getString("key"))
        driver.deleteStatus = errSecItemNotFound
        assertTrue(store.remove("key"))
    }
}

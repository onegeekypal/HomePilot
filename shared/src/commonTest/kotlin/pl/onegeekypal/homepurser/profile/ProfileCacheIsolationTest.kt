package pl.onegeekypal.homepurser.profile

import kotlinx.coroutines.test.runTest
import pl.onegeekypal.homepurser.homeassistant.dataModels.CurrentUser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ProfileCacheIsolationTest {
    @Test
    fun sameInstanceAccountsNeverShareProfile() =
        runTest {
            val files = mutableMapOf<String, String>()
            val cache =
                ProfileCache(
                    root = { "/app" },
                    readText = { files[it] },
                    writeText = { path, data -> files[path] = data },
                    deleteFile = { files.remove(it) },
                )
            cache.save("account_a", CurrentUser("same-user-id", "Alice"), null)
            assertNull(cache.load("account_b"))
            cache.save("account_b", CurrentUser("same-user-id", "Bob"), null)
            assertEquals("Alice", cache.load("account_a")?.currentUser?.name)
            assertEquals("Bob", cache.load("account_b")?.currentUser?.name)
            cache.clear("account_a")
            assertNull(cache.load("account_a"))
            assertEquals("Bob", cache.load("account_b")?.currentUser?.name)
        }
}

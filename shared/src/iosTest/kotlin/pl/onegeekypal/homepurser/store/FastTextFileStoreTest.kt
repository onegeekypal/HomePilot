package pl.onegeekypal.homepurser.store

import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class FastTextFileStoreTest {
    @Test
    @OptIn(ExperimentalForeignApi::class)
    fun deletionIsVerifiedAbsenceIsIdempotentAndDirectoriesAreRejected() {
        val root = "${NSTemporaryDirectory()}/homepurser-cache-delete-${NSUUID().UUIDString}"
        val target = "$root/cache.json"
        val directory = "$root/not-a-cache"
        val child = "$directory/keep.json"
        val manager = NSFileManager.defaultManager
        try {
            check(manager.createDirectoryAtPath(root, true, null, null))
            FastTextFileStore.delete(target)
            FastTextFileStore.writeText(target, "test cache")
            assertEquals("test cache", FastTextFileStore.readText(target))
            FastTextFileStore.delete(target)
            assertFalse(manager.fileExistsAtPath(target))
            FastTextFileStore.delete(target)
            check(manager.createDirectoryAtPath(directory, true, null, null))
            FastTextFileStore.writeText(child, "must remain")
            assertFailsWith<IllegalStateException> { FastTextFileStore.delete(directory) }
            assertEquals("must remain", FastTextFileStore.readText(child))
        } finally {
            manager.removeItemAtPath(root, null)
        }
    }
}

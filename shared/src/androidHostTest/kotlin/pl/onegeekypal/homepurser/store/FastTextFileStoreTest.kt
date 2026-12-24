package pl.onegeekypal.homepurser.store

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class FastTextFileStoreTest {
    @Test
    fun deletionIsVerifiedAbsenceIsIdempotentAndDirectoriesAreRejected() {
        val root = Files.createTempDirectory("homepurser-cache-delete-")
        val target = root.resolve("cache.json")
        val directory = root.resolve("not-a-cache")
        val child = directory.resolve("keep.json")
        try {
            FastTextFileStore.delete(target.toString())
            FastTextFileStore.writeText(target.toString(), "test cache")
            assertEquals("test cache", FastTextFileStore.readText(target.toString()))
            FastTextFileStore.delete(target.toString())
            assertFalse(Files.exists(target))
            FastTextFileStore.delete(target.toString())
            Files.createDirectory(directory)
            FastTextFileStore.writeText(child.toString(), "must remain")
            assertFailsWith<IllegalStateException> { FastTextFileStore.delete(directory.toString()) }
            assertEquals("must remain", FastTextFileStore.readText(child.toString()))
        } finally {
            Files.deleteIfExists(target)
            Files.deleteIfExists(child)
            Files.deleteIfExists(directory)
            Files.deleteIfExists(root)
        }
    }
}

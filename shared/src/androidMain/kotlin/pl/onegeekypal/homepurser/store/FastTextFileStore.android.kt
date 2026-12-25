package pl.onegeekypal.homepurser.store

import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption

actual object FastTextFileStore {
    actual fun readText(path: String): String? {
        val file = File(path)
        return if (file.exists()) file.readText() else null
    }

    actual fun writeText(
        path: String,
        text: String,
    ) {
        val file = File(path)
        file.parentFile?.mkdirs()
        file.writeText(text)
    }

    actual fun delete(path: String) {
        val target = File(path).toPath()
        check(!Files.isDirectory(target, LinkOption.NOFOLLOW_LINKS)) { "Cache path is not a file" }
        Files.deleteIfExists(target)
        check(!Files.exists(target, LinkOption.NOFOLLOW_LINKS)) { "Cache file deletion could not be verified" }
    }
}

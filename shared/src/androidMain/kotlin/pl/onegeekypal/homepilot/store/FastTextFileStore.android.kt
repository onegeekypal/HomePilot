package pl.onegeekypal.homepilot.store

import java.io.File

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
        File(path).delete()
    }
}

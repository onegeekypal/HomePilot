package pl.onegeekypal.homepilot.store

import platform.Foundation.NSFileManager
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.stringWithContentsOfFile
import platform.Foundation.writeToFile

actual object FastTextFileStore {
    actual fun readText(path: String): String? =
        NSString.stringWithContentsOfFile(
            path = path,
            encoding = NSUTF8StringEncoding,
            error = null,
        )

    @OptIn(kotlinx.cinterop.BetaInteropApi::class)
    actual fun writeText(
        path: String,
        text: String,
    ) {
        val directory = path.substringBeforeLast('/', missingDelimiterValue = "")
        if (directory.isNotBlank()) {
            NSFileManager.defaultManager.createDirectoryAtPath(
                path = directory,
                withIntermediateDirectories = true,
                attributes = null,
                error = null,
            )
        }
        NSString.create(string = text).writeToFile(
            path = path,
            atomically = true,
            encoding = NSUTF8StringEncoding,
            error = null,
        )
    }

    actual fun delete(path: String) {
        NSFileManager.defaultManager.removeItemAtPath(path = path, error = null)
    }
}

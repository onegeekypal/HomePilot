package pl.onegeekypal.homepilot.store

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.BooleanVar
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import platform.Foundation.NSCocoaErrorDomain
import platform.Foundation.NSError
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileNoSuchFileError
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

    @OptIn(BetaInteropApi::class)
    actual fun delete(path: String) =
        memScoped {
            val error = alloc<ObjCObjectVar<NSError?>>()
            error.value = null
            val manager = NSFileManager.defaultManager
            val directory = alloc<BooleanVar>()
            directory.value = false
            check(!manager.fileExistsAtPath(path, directory.ptr) || !directory.value) { "Cache path is not a file" }
            if (!manager.removeItemAtPath(path, error.ptr)) {
                val failure = error.value
                check(
                    failure != null && failure.domain == NSCocoaErrorDomain &&
                        failure.code.toLong() == NSFileNoSuchFileError.toLong(),
                ) {
                    "Cache file deletion failed"
                }
            }
            check(!manager.fileExistsAtPath(path)) { "Cache file deletion could not be verified" }
        }
}

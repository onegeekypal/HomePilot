package pl.onegeekypal.homepurser.store

import kotlinx.io.files.Path
import platform.Foundation.NSCachesDirectory
import platform.Foundation.NSDate
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSURL
import platform.Foundation.NSUserDomainMask
import platform.Foundation.timeIntervalSince1970

val fileManager: NSFileManager = NSFileManager.defaultManager
val documentsUrl: NSURL =
    fileManager.URLForDirectory(
        directory = NSDocumentDirectory,
        appropriateForURL = null,
        create = false,
        inDomain = NSUserDomainMask,
        error = null,
    )!!

val cachesUrl: NSURL =
    fileManager.URLForDirectory(
        directory = NSCachesDirectory,
        appropriateForURL = null,
        create = false,
        inDomain = NSUserDomainMask,
        error = null,
    )!!

actual var files: Path? = documentsUrl.path?.let { Path(it) }
actual var cache: Path? = cachesUrl.path?.let { Path(it) }

actual fun currentEpochMs(): Long = (NSDate().timeIntervalSince1970 * 1_000).toLong()

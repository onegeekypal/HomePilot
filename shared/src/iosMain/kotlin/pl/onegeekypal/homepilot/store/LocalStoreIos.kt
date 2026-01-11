package pl.onegeekypal.homepilot.store

import kotlinx.io.files.Path
import platform.Foundation.NSCachesDirectory
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSURL
import platform.Foundation.NSUserDomainMask

val fileManager: NSFileManager = NSFileManager.defaultManager
val documentsUrl: NSURL = fileManager.URLForDirectory(
    directory = NSDocumentDirectory,
    appropriateForURL = null,
    create = false,
    inDomain = NSUserDomainMask,
    error = null
)!!

val cachesUrl: NSURL = fileManager.URLForDirectory(
    directory = NSCachesDirectory,
    appropriateForURL = null,
    create = false,
    inDomain = NSUserDomainMask,
    error = null
)!!

actual var files: Path? = documentsUrl.path?.let { Path(it) }
actual var cache: Path? = cachesUrl.path?.let { Path(it) }



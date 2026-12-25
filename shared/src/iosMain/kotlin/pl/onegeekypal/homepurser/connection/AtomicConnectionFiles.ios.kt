package pl.onegeekypal.homepurser.connection

import kotlinx.cinterop.BetaInteropApi
import platform.Foundation.NSFileManager
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.stringWithContentsOfFile
import platform.Foundation.writeToFile

internal actual class AtomicConnectionFiles actual constructor(
    private val root: String,
) : ConnectionFiles {
    private fun path(name: String): String = "$root/$name"

    actual override fun read(name: String): String? {
        val path = path(name)
        if (!NSFileManager.defaultManager.fileExistsAtPath(path)) return null
        return NSString.stringWithContentsOfFile(path, NSUTF8StringEncoding, null)
            ?: throw ConnectionStorageException("Cannot read connection file")
    }

    @OptIn(BetaInteropApi::class)
    actual override fun writeAtomic(
        name: String,
        value: String,
    ) {
        val target = path(name)
        val directory = target.substringBeforeLast('/')
        if (!NSFileManager.defaultManager.createDirectoryAtPath(directory, true, null, null)) {
            throw ConnectionStorageException("Cannot create storage directory")
        }
        if (!NSString.create(string = value).writeToFile(target, true, NSUTF8StringEncoding, null)) {
            throw ConnectionStorageException("Cannot write connection file")
        }
    }

    actual override fun delete(name: String) {
        val target = path(name)
        val manager = NSFileManager.defaultManager
        if (manager.fileExistsAtPath(target) && !manager.removeItemAtPath(target, null)) {
            throw ConnectionStorageException("Cannot delete connection file")
        }
    }
}

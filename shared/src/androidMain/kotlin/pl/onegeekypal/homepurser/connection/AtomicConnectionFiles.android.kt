package pl.onegeekypal.homepurser.connection

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

internal actual class AtomicConnectionFiles actual constructor(
    private val root: String,
) : ConnectionFiles {
    private fun file(name: String): File = File(root, name)

    actual override fun read(name: String): String? = file(name).let { if (it.exists()) it.readText() else null }

    actual override fun writeAtomic(
        name: String,
        value: String,
    ) {
        val target = file(name)
        val directory = target.parentFile ?: throw ConnectionStorageException("Missing parent directory")
        if (!directory.isDirectory &&
            !directory.mkdirs()
        ) {
            throw ConnectionStorageException("Cannot create storage directory")
        }
        val temporary = File.createTempFile("connection-", ".tmp", directory)
        try {
            temporary.outputStream().use { stream ->
                stream.write(value.toByteArray(Charsets.UTF_8))
                stream.fd.sync()
            }
            Files.move(
                temporary.toPath(),
                target.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING,
            )
        } finally {
            temporary.delete()
        }
    }

    actual override fun delete(name: String) {
        val target = file(name)
        if (target.exists() && !target.delete()) throw ConnectionStorageException("Cannot delete connection file")
    }
}

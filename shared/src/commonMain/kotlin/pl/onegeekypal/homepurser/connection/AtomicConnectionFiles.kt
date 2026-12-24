package pl.onegeekypal.homepurser.connection

internal expect class AtomicConnectionFiles(
    root: String,
) : ConnectionFiles {
    override fun read(name: String): String?

    override fun writeAtomic(
        name: String,
        value: String,
    )

    override fun delete(name: String)
}

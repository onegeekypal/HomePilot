package pl.onegeekypal.homepurser.store

expect object FastTextFileStore {
    fun readText(path: String): String?

    fun writeText(
        path: String,
        text: String,
    )

    /** Missing files are a no-op; failed deletion must throw, never imply success. */
    fun delete(path: String)
}

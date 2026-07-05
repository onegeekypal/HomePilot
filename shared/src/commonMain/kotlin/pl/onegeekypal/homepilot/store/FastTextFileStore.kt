package pl.onegeekypal.homepilot.store

expect object FastTextFileStore {
    fun readText(path: String): String?

    fun writeText(
        path: String,
        text: String,
    )

    fun delete(path: String)
}

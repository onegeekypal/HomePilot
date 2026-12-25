package pl.onegeekypal.homepurser

actual object Logger {
    actual fun e(
        tag: String,
        message: String,
    ) {
        android.util.Log.e("HomePurser", diagnosticLine("ERROR", tag, message))
    }

    actual fun w(
        tag: String,
        message: String,
    ) {
        android.util.Log.w("HomePurser", diagnosticLine("WARN", tag, message))
    }

    actual fun d(
        tag: String,
        message: String,
    ) {
        val debug =
            runCatching {
                AppContext.get().applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0
            }.getOrDefault(false)
        if (debug) android.util.Log.d("HomePurser", diagnosticLine("DEBUG", tag, message))
    }
}

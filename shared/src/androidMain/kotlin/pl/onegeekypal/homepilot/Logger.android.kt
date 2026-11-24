package pl.onegeekypal.homepilot

actual object Logger {
    actual fun e(
        tag: String,
        message: String,
    ) {
        android.util.Log.e("HomePilot", diagnosticLine("ERROR", tag, message))
    }

    actual fun w(
        tag: String,
        message: String,
    ) {
        android.util.Log.w("HomePilot", diagnosticLine("WARN", tag, message))
    }

    actual fun d(
        tag: String,
        message: String,
    ) {
        val debug =
            runCatching {
                AppContext.get().applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0
            }.getOrDefault(false)
        if (debug) android.util.Log.d("HomePilot", diagnosticLine("DEBUG", tag, message))
    }
}

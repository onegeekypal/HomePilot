package pl.onegeekypal.homepilot

actual object Logger {
    actual fun e(
        tag: String,
        message: String,
    ) {
        android.util.Log.e(tag, message)
    }

    actual fun w(
        tag: String,
        message: String,
    ) {
        android.util.Log.w(tag, message)
    }

    actual fun d(
        tag: String,
        message: String,
    ) {
        android.util.Log.d(tag, message)
    }
}

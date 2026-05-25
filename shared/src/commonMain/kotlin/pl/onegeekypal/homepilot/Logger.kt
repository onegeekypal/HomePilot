package pl.onegeekypal.homepilot

/**
 * Minimal platform logger. Platform-specific implementations route to
 * android.util.Log (Android) and NSLog (iOS/native).
 */
expect object Logger {
    fun e(
        tag: String,
        message: String,
    )

    fun w(
        tag: String,
        message: String,
    )

    fun d(
        tag: String,
        message: String,
    )
}

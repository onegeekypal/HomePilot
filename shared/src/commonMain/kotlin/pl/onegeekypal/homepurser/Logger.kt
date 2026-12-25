package pl.onegeekypal.homepurser

/**
 * Minimal platform logger. Platform-specific implementations route to
 * android.util.Log (Android) and NSLog (iOS/native). Only allowlisted event codes
 * and module names are emitted, never caller-provided payloads. Debug is disabled
 * in release binaries; payload redaction applies to debug builds as well.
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

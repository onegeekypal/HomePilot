package pl.onegeekypal.homepilot

import platform.Foundation.NSLog

actual object Logger {
    actual fun e(
        tag: String,
        message: String,
    ) {
        NSLog("[ERROR] %@: %@", tag, message)
    }

    actual fun w(
        tag: String,
        message: String,
    ) {
        NSLog("[WARN]  %@: %@", tag, message)
    }

    actual fun d(
        tag: String,
        message: String,
    ) {
        NSLog("[DEBUG] %@: %@", tag, message)
    }
}

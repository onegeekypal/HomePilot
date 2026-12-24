package pl.onegeekypal.homepurser

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.cstr
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import platform.Foundation.NSLog

@OptIn(ExperimentalForeignApi::class)
private fun logDiagnostic(
    level: String,
    tag: String,
    message: String,
) {
    memScoped {
        NSLog("%s", diagnosticLine(level, tag, message).cstr.ptr)
    }
}

actual object Logger {
    actual fun e(
        tag: String,
        message: String,
    ) {
        logDiagnostic("ERROR", tag, message)
    }

    actual fun w(
        tag: String,
        message: String,
    ) {
        logDiagnostic("WARN", tag, message)
    }

    actual fun d(
        tag: String,
        message: String,
    ) {
        @OptIn(kotlin.experimental.ExperimentalNativeApi::class)
        val debug = kotlin.native.Platform.isDebugBinary
        if (debug) logDiagnostic("DEBUG", tag, message)
    }
}

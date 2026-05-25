package pl.onegeekypal.homepilot.store

import android.content.Context
import kotlinx.io.files.Path


actual var cache: Path? = null
actual var files: Path? = null

fun setCacheAndFiles(context: Context) {
    files = Path(context.filesDir.path)
    cache = Path(context.cacheDir.path)
}

actual fun currentEpochMs(): Long = System.currentTimeMillis()


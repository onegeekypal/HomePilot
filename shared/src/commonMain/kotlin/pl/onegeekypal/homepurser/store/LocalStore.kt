package pl.onegeekypal.homepurser.store

import kotlinx.io.files.Path

expect var files: Path?
expect var cache: Path?

/** Returns the current wall-clock time in milliseconds since the Unix epoch. */
expect fun currentEpochMs(): Long

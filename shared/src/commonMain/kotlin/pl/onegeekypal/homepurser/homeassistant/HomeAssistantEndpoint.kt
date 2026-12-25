package pl.onegeekypal.homepurser.homeassistant

/** Formats the already selected server endpoint without dropping its transport scheme. */
internal fun homeAssistantBaseUrl(
    host: String,
    port: Int,
    isSecure: Boolean,
): String {
    val unwrapped = host.removeSurrounding("[", "]")
    val authority = if (unwrapped.contains(':')) "[${unwrapped.replace("%", "%25")}]" else unwrapped
    return "${if (isSecure) "https" else "http"}://$authority:$port"
}

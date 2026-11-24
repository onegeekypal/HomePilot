package pl.onegeekypal.homepilot

/** Payload-free diagnostic boundary. Never print server content, exception text or identifiers. */
internal fun diagnosticLine(
    level: String,
    tag: String,
    message: String,
): String {
    val module =
        tag.takeIf {
            it in
                setOf(
                    "HomeAssistantRepository",
                    "HomeAssistantRestApi",
                    "HomeAssistantWebSocketApi",
                    "AgendaViewModel",
                    "AgendaCacheStore",
                )
        } ?: "HomePilot"
    val event =
        when (message) {
            "Credential cleanup remains pending" -> "credential_cleanup_pending"
            "To-do response missing entity key" -> "todo_response_invalid"
            "To-do response missing items" -> "todo_response_invalid"
            else -> "operation_event"
        }
    val severity = level.takeIf { it in setOf("ERROR", "WARN", "DEBUG") } ?: "ERROR"
    return "$severity $module $event"
}

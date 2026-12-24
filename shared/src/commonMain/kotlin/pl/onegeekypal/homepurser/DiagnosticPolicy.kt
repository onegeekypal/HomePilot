package pl.onegeekypal.homepurser

/** Payload-free diagnostic boundary. Never print server content, exception text or identifiers. */
internal fun diagnosticLine(
    level: String,
    tag: String,
    message: String,
): String {
    val module = tag.takeIf { it in DIAGNOSTIC_MODULES } ?: "HomePurser"
    val event =
        EXACT_EVENTS[message]
            ?: PREFIX_EVENTS[module]?.firstOrNull { (prefix, _) -> message.startsWith(prefix) }?.second
            ?: "operation_event"
    val severity = level.takeIf { it in setOf("ERROR", "WARN", "DEBUG") } ?: "ERROR"
    return "$severity $module $event"
}

private val DIAGNOSTIC_MODULES =
    setOf(
        "HomeAssistantRepository",
        "HomeAssistantRestApi",
        "HomeAssistantWebSocketApi",
        "AgendaViewModel",
        "AgendaCacheStore",
    )

private val EXACT_EVENTS =
    mapOf(
        "Credential cleanup remains pending" to "credential_cleanup_pending",
        "To-do response missing entity key" to "todo_response_invalid",
        "To-do response missing items" to "todo_response_invalid",
        "To-do due date is invalid" to "todo_due_date_invalid",
    )

/**
 * Fixed event codes chosen by the start of a module's own message. Only the code is printed, never
 * the rest of the message, so interpolated payloads (ids, exception text) cannot leak. Order matters:
 * the first matching prefix wins.
 */
private val PREFIX_EVENTS: Map<String, List<Pair<String, String>>> =
    mapOf(
        "HomeAssistantWebSocketApi" to
            listOf(
                "Heartbeat unanswered" to "ws_heartbeat_timeout",
                "Failed to parse incoming frame" to "ws_frame_invalid",
                "Failed to parse Home Assistant event" to "ws_event_invalid",
                "Failed to handle incoming JSON event" to "ws_event_failed",
                "Failed to decode authentication" to "ws_auth_message_invalid",
                "Failed to decode current user" to "ws_current_user_invalid",
                "Error closing WebSocket connection" to "ws_close_failed",
                "Command " to "ws_command_failed",
                "One-shot " to "ws_one_shot_failed",
                "[TIMING] openWebSocketSession failed" to "ws_session_failed",
                "[TIMING] Failed to fetch initial entity states" to "ws_states_failed",
                "[TIMING] Failed to fetch " to "ws_registry_failed",
            ),
        "HomeAssistantRestApi" to
            listOf(
                "fetchTodoItems(" to "todo_fetch_failed",
            ),
        "HomeAssistantRepository" to
            listOf(
                "fetchTodoItems(" to "todo_fetch_failed",
                "createTodoItem(" to "todo_create_failed",
                "completeTodoItem(" to "todo_complete_failed",
                "createCalendarEvent(" to "calendar_create_failed",
            ),
        "AgendaViewModel" to
            listOf(
                "init: REST fallback failed" to "agenda_init_failed",
                "init: no calendar or todo entities" to "agenda_no_sources",
                "fetchForWindow partial failures" to "agenda_fetch_partial",
                "[TIMING] fetchForWindow failed" to "agenda_fetch_failed",
                "createTodo failed" to "agenda_todo_create_failed",
                "createEvent failed" to "agenda_event_create_failed",
                "completeTodo failed" to "agenda_todo_complete_failed",
            ),
    )

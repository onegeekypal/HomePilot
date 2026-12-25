package pl.onegeekypal.homepurser

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class DiagnosticPolicyTest {
    @Test
    fun untrustedPayloadAndModuleNeverReachAnySeverity() {
        val sensitive = "secret-refresh Bearer-token callback?code=private&state=private household todo"
        for (severity in listOf("ERROR", "WARN", "DEBUG", sensitive)) {
            val line = diagnosticLine(severity, sensitive, sensitive)
            assertFalse(line.contains("secret"))
            assertFalse(line.contains("private"))
            assertFalse(line.contains("todo"))
        }
        assertEquals(
            "ERROR HomeAssistantRestApi todo_response_invalid",
            diagnosticLine("ERROR", "HomeAssistantRestApi", "To-do response missing items"),
        )
    }

    @Test
    fun prefixEventsKeepOnlyTheFixedCodeAndDropTheInterpolatedPayload() {
        val line =
            diagnosticLine(
                "ERROR",
                "HomeAssistantWebSocketApi",
                "Command auth/current_user failed or timed out: secret-token for private household",
            )
        assertEquals("ERROR HomeAssistantWebSocketApi ws_command_failed", line)

        assertEquals(
            "ERROR HomeAssistantWebSocketApi ws_states_failed",
            diagnosticLine(
                "ERROR",
                "HomeAssistantWebSocketApi",
                "[TIMING] Failed to fetch initial entity states after 3ms",
            ),
        )
        assertEquals(
            "ERROR HomeAssistantWebSocketApi ws_registry_failed",
            diagnosticLine("ERROR", "HomeAssistantWebSocketApi", "[TIMING] Failed to fetch area registry after 3ms: x"),
        )
    }

    @Test
    fun prefixEventsOnlyApplyToTheirOwnModule() {
        assertEquals(
            "ERROR HomePurser operation_event",
            diagnosticLine("ERROR", "SomethingElse", "Command private failed"),
        )
        assertEquals(
            "ERROR AgendaViewModel operation_event",
            diagnosticLine("ERROR", "AgendaViewModel", "Command private failed"),
        )
    }
}

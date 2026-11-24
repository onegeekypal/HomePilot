package pl.onegeekypal.homepilot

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
}

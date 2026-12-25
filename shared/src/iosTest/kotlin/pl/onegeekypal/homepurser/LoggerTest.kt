package pl.onegeekypal.homepurser

import kotlin.test.Test

class LoggerTest {
    @Test
    fun allLogLevelsAcceptKotlinStrings() {
        Logger.d("HomeAssistantRepository", "[TIMING] init defer persisted session restore")
        Logger.w("HomeAssistantRepository", "Credential cleanup remains pending")
        Logger.e("unknown", "private data is not emitted")
    }
}

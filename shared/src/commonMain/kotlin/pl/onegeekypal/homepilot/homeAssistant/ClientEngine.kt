package pl.onegeekypal.homepilot.homeAssistant

import io.ktor.client.engine.HttpClientEngineConfig
import io.ktor.client.engine.HttpClientEngineFactory

expect fun provideHttpClientEngine(): HttpClientEngineFactory<HttpClientEngineConfig>
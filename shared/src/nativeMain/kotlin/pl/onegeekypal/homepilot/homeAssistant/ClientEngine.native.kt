package pl.onegeekypal.homepilot.homeAssistant

import io.ktor.client.engine.HttpClientEngineConfig
import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.engine.darwin.Darwin


actual fun provideHttpClientEngine(): HttpClientEngineFactory<HttpClientEngineConfig> = Darwin
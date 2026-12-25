package pl.onegeekypal.homepurser.homeassistant

import io.ktor.client.engine.HttpClientEngineConfig
import io.ktor.client.engine.HttpClientEngineFactory

expect fun provideHttpClientEngine(): HttpClientEngineFactory<HttpClientEngineConfig>

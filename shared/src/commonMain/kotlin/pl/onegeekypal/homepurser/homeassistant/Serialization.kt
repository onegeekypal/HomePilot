package pl.onegeekypal.homepurser.homeassistant

import kotlinx.serialization.json.Json
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import pl.onegeekypal.homepurser.homeassistant.dataModels.HAEventMessage

// Shared Json configuration for Home Assistant (used by both REST and WebSocket clients)
val HAJson: Json =
    Json {
        ignoreUnknownKeys = true
        classDiscriminator = "event_type"
        serializersModule =
            SerializersModule {
                polymorphic(HAEventMessage::class) {
                    subclass(
                        HAEventMessage.StateChanged::class,
                        HAEventMessage.StateChanged.serializer(),
                    )
                }
            }
    }

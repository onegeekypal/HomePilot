package pl.onegeekypal.homepurser.homeassistant

import kotlinx.serialization.decodeFromString
import pl.onegeekypal.homepurser.homeassistant.dataModels.HAEventMessage
import pl.onegeekypal.homepurser.homeassistant.dataModels.HAEventWrapper
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

/**
 * Serialization tests for Home Assistant WebSocket event messages.
 *
 * Covers both the happy-path (full state_changed event) and the
 * known edge-case where Home Assistant sends `"new_state": null`
 * when an entity transitions to an unavailable / unknown state.
 * That null value previously caused a StreamingJsonDecoder crash because
 * StateChangedData.newState was declared as non-nullable.
 */
class EventSerializationTest {
    // Use the shared HAJson instance (classDiscriminator = "event_type")
    private val json = HAJson

    @Test
    fun testStateChangedEvent_withFullNewState_decodesCorrectly() {
        val eventJson =
            """
            {
                "id": 18,
                "type": "event",
                "event": {
                    "event_type": "state_changed",
                    "data": {
                        "entity_id": "light.kitchen",
                        "old_state": {
                            "entity_id": "light.kitchen",
                            "state": "off",
                            "attributes": {}
                        },
                        "new_state": {
                            "entity_id": "light.kitchen",
                            "state": "on",
                            "attributes": {}
                        }
                    },
                    "origin": "LOCAL",
                    "time_fired": "2023-01-01T00:00:00.000000+00:00",
                    "context": {"id": "abc", "parent_id": null, "user_id": null}
                }
            }
            """.trimIndent()

        val wrapper = json.decodeFromString<HAEventWrapper>(eventJson)
        val event = wrapper.event
        assertIs<HAEventMessage.StateChanged>(event)
        assertEquals("light.kitchen", event.data.entityId)
        val newState = event.data.newState
        assertEquals("on", newState?.state)
        assertEquals("light.kitchen", newState?.entityId)
    }

    /**
     * Regression test: HA sends `"new_state": null` when an entity becomes unavailable.
     * Before the fix, this caused a StreamingJsonDecoder#decodeSerializableValue exception
     * because StateChangedData.newState was non-nullable.
     */
    @Test
    fun testStateChangedEvent_withNullNewState_decodesWithoutException() {
        val eventJson =
            """
            {
                "id": 19,
                "type": "event",
                "event": {
                    "event_type": "state_changed",
                    "data": {
                        "entity_id": "light.kitchen",
                        "old_state": {
                            "entity_id": "light.kitchen",
                            "state": "on",
                            "attributes": {}
                        },
                        "new_state": null
                    },
                    "origin": "LOCAL",
                    "time_fired": "2023-01-01T00:00:00.000000+00:00",
                    "context": {"id": "def", "parent_id": null, "user_id": null}
                }
            }
            """.trimIndent()

        val wrapper = json.decodeFromString<HAEventWrapper>(eventJson)
        val event = wrapper.event
        assertIs<HAEventMessage.StateChanged>(event)
        assertEquals("light.kitchen", event.data.entityId)
        assertNull(event.data.newState)
    }
}

# Home Assistant Registry Implementation

This document describes the implementation of Home Assistant's Area, Device, and Entity registries via WebSocket API.

## Overview

The implementation adds three registry types to the WebSocket API:
- **Area Registry**: Lists all areas/rooms in Home Assistant
- **Device Registry**: Lists all registered devices with their metadata
- **Entity Registry**: Lists all registered entities with their relationships

## Data Models

### AreaInfo
Already existed in the codebase. Located at `dataModels/AreaInfo.kt`.

### DeviceRegistryEntry
New data class representing a device in the Home Assistant device registry.

Key fields:
- `id`: Unique device identifier
- `areaId`: Associated area (nullable)
- `manufacturer`, `model`, `name`: Device metadata
- `configEntries`: List of config entry IDs
- `connections`, `identifiers`: Device identification tuples

### EntityRegistryEntry
New data class representing an entity in the Home Assistant entity registry.

Key fields:
- `entityId`: Entity ID (e.g., "light.living_room")
- `uniqueId`: Unique identifier for the entity
- `platform`: Platform/integration name (e.g., "mqtt", "zwave")
- `areaId`: Associated area (nullable)
- `deviceId`: Associated device (nullable)
- `name`: Entity name

## API Methods

The `HomeAssistantWebSocketApi` class now exposes three new suspend functions:

### fetchAreaRegistry()
```kotlin
suspend fun fetchAreaRegistry()
```
Fetches the area registry and updates the `areas` StateFlow.

WebSocket command: `config/area_registry/list`

### fetchDeviceRegistry()
```kotlin
suspend fun fetchDeviceRegistry()
```
Fetches the device registry and updates the `devices` StateFlow.

WebSocket command: `config/device_registry/list`

### fetchEntityRegistry()
```kotlin
suspend fun fetchEntityRegistry()
```
Fetches the entity registry and updates the `entities` StateFlow.

WebSocket command: `config/entity_registry/list`

## StateFlows

Three new StateFlows are exposed for observing registry data:

```kotlin
val areas: StateFlow<List<AreaInfo>>
val devices: StateFlow<List<DeviceRegistryEntry>>
val entities: StateFlow<List<EntityRegistryEntry>>
```

## Usage Example

```kotlin
// Initialize the Home Assistant client
val client = HomeAssistantClient(
    host = "homeassistant.local",
    port = 8123,
    token = "your_long_lived_token",
    scope = viewModelScope
)

// Connect to WebSocket
client.ws.connectAndSubscribe()

// Fetch registries
lifecycleScope.launch {
    // Fetch all three registries
    client.ws.fetchAreaRegistry()
    client.ws.fetchDeviceRegistry()
    client.ws.fetchEntityRegistry()
}

// Observe the data
lifecycleScope.launch {
    client.ws.areas.collect { areas ->
        println("Areas: ${areas.map { it.name }}")
    }
}

lifecycleScope.launch {
    client.ws.devices.collect { devices ->
        println("Devices: ${devices.size} devices")
    }
}

lifecycleScope.launch {
    client.ws.entities.collect { entities ->
        println("Entities: ${entities.size} entities")
    }
}
```

## Implementation Details

### WebSocket Commands

Each registry fetch method:
1. Opens a new WebSocket connection
2. Authenticates with Home Assistant
3. Sends the appropriate `config/*/list` command with a unique request ID
4. Waits for the response matching the request ID
5. Parses the result into the appropriate data class
6. Updates the corresponding StateFlow

### Message Format

Request example:
```json
{
  "id": 1,
  "type": "config/area_registry/list"
}
```

Response example:
```json
{
  "id": 1,
  "type": "result",
  "success": true,
  "result": [
    {
      "id": "living_room",
      "name": "Living Room",
      "icon": "mdi:sofa",
      "aliases": ["lounge"]
    }
  ]
}
```

## Testing

Serialization tests are provided in `RegistrySerializationTest.kt` to verify that:
- Data models can be correctly deserialized from JSON
- All required and optional fields are handled properly
- Minimal data cases work correctly

## References

- [Home Assistant WebSocket API Documentation](https://developers.home-assistant.io/docs/api/websocket/)
- [Home Assistant Area Registry Source](https://github.com/home-assistant/core/blob/dev/homeassistant/components/config/area_registry.py)
- [Home Assistant Device Registry Documentation](https://developers.home-assistant.io/docs/device_registry_index/)
- [Home Assistant Entity Registry Documentation](https://developers.home-assistant.io/docs/entity_registry_index/)

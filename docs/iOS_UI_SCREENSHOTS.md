# iOS UI Screenshots for Registry Implementation

## New Tab in Main Navigation

The registries are accessible via a new "Registries" tab in the main navigation, alongside Home, Notifications, Messages, and Profile tabs.

## Registries View

The Registries view contains three sub-tabs:
- **Areas**: Display all areas/rooms from Home Assistant
- **Devices**: Display all registered devices with search functionality
- **Entities**: Display all entities with search and detail view

### AreasListView Features:
- Empty state with "Load Areas" button
- List of areas with icons (mapped from Material Design Icons to SF Symbols)
- Area name, aliases, and ID
- Refresh button in toolbar
- Loading indicator

### DevicesListView Features:
- Empty state with "Load Devices" button
- Searchable list of devices
- Device name (with user-customized name support)
- Manufacturer and model information
- Area association (with area name lookup)
- Visual indicator for disabled devices
- Refresh button in toolbar
- Loading indicator

### EntitiesListView Features:
- Empty state with "Load Entities" button
- Searchable list of entities
- Entity name, platform, area, and device associations
- Visual indicators for disabled entities
- Tap to view detailed information
- Refresh button in toolbar
- Loading indicator

### EntityDetailView Features:
- Detailed entity information organized in sections:
  - Basic Information (Entity ID, Unique ID, Platform, Name)
  - Associations (Area, Device, Config Entry)
  - Status (Disabled status, Hidden status, Category)
  - Appearance (Icon information)

## Integration

The new functionality is integrated into the existing app:

1. **HomeAssistantViewModel** exposes three registry StateFlows:
   - `areas: StateFlow<List<AreaInfo>>`
   - `devices: StateFlow<List<DeviceRegistryEntry>>`
   - `entities: StateFlow<List<EntityRegistryEntry>>`

2. **fetchRegistries()** method fetches all three registries from Home Assistant

3. Views automatically update when data changes via StateFlow observation

4. All views follow the existing app design patterns with glass morphism effects and consistent styling

## User Flow

1. User navigates to "Registries" tab
2. Sees empty state for areas/devices/entities
3. Taps "Load Areas/Devices/Entities" button
4. Data is fetched from Home Assistant via WebSocket API
5. Lists populate with data
6. User can search devices and entities
7. User can tap on entities to see detailed information
8. User can refresh data using toolbar button

## Technical Details

- Uses KMP Observable ViewModel for state management
- Async operations with Swift Concurrency
- Native iOS SwiftUI components
- Identifiable protocol conformance via retroactive extensions
- Search functionality built-in
- Loading states and error handling

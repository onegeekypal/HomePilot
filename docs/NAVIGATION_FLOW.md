# Registry Navigation Flow

This document describes the hierarchical navigation flow implemented for the Home Assistant registries.

## Navigation Hierarchy

```
Registries Tab
├── Areas (List)
│   └── Area Detail → Shows devices in area
│       └── Device Detail → Shows entities for device
│           └── Entity Detail → Shows entity information
├── Devices (List with Search)
│   └── Device Detail → Shows entities for device
│       └── Entity Detail → Shows entity information
└── Entities (List with Search)
    └── Entity Detail → Shows entity information
```

## Navigation Paths

### Path 1: Area → Device → Entity
1. **Areas List**: Tap on an area (e.g., "Living Room")
2. **Area Detail View**: 
   - Shows area information (name, ID, icon, aliases)
   - Lists all devices assigned to this area
   - Shows device count in section header
3. **Device Detail View**: Tap on a device
   - Shows device information (name, manufacturer, model, area, versions)
   - Lists all entities for this device
   - Shows entity count in section header
4. **Entity Detail View**: Tap on an entity
   - Shows comprehensive entity information
   - Displays associations, status, and appearance details

### Path 2: Device → Entity
1. **Devices List**: Search or browse devices, tap on one
2. **Device Detail View**: Same as above
3. **Entity Detail View**: Same as above

### Path 3: Direct to Entity
1. **Entities List**: Search or browse entities, tap on one
2. **Entity Detail View**: Shows full entity details

## Features

### AreaDetailView
- **Information Section**: Area name, ID, icon, aliases
- **Devices Section**: 
  - Lists all devices in the area
  - Shows device name (user-customized or default)
  - Displays manufacturer and model
  - Indicates disabled status with warning icon
  - Device count in header
  - Empty state for areas with no devices
  - Tap to navigate to Device Detail

### DeviceDetailView
- **Device Information**: Name, manufacturer, model, area association, ID
- **Software Section**: Software version (if available)
- **Hardware Section**: Hardware version (if available)
- **Status Section**: Disabled status and disabled-by information
- **Entities Section**:
  - Lists all entities for the device
  - Shows entity name and platform
  - Indicates disabled status with warning icon
  - Entity count in header
  - Empty state for devices with no entities
  - Tap to navigate to Entity Detail

### EntityDetailView (already existed)
- **Basic Information**: Entity ID, unique ID, platform, name
- **Associations**: Area and device relationships
- **Status**: Disabled, hidden, and category information
- **Appearance**: Icon information

## Empty States

Each detail view includes appropriate empty states:
- **Area with no devices**: Shows message "No devices in this area"
- **Device with no entities**: Shows message "No entities for this device"

## UI Consistency

- All detail views use SwiftUI's `List` with sections
- Navigation uses `NavigationLink` for smooth transitions
- Consistent typography and spacing
- Visual indicators for disabled items (orange warning icon)
- Device/Entity counts shown in section headers
- Inline navigation bar titles for better space usage

## Usage Example

```swift
// User flow:
1. Navigate to Registries tab
2. Select "Areas" sub-tab
3. Tap "Living Room" area
   → See AreaDetailView with all living room devices
4. Tap "Smart Light" device
   → See DeviceDetailView with device info and its entities
5. Tap "Living Room Light" entity
   → See EntityDetailView with complete entity information
```

## Technical Implementation

- Uses KMP Observable ViewModel for state management
- Filters data at the view level based on area/device IDs
- Maintains the shared HomeAssistantViewModel reference through the navigation stack
- Device/Entity lookups by ID for associations
- Native SwiftUI navigation with back button support

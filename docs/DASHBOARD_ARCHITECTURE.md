# Navigation-Integrated Block Dashboard Architecture

> Historical note: this document describes the schema-4 dashboard generation. The current
> block and card contracts live in [`../Dashboard-Block-System.md`](../Dashboard-Block-System.md),
> with picker research in [`DASHBOARD_CARD_RESEARCH.md`](DASHBOARD_CARD_RESEARCH.md).
> Its migration behavior is no longer implemented. Current-only schema 20 and
> connection ownership are specified in [`CURRENT_FORMAT_POLICY.md`](CURRENT_FORMAT_POLICY.md).

## Goals

The Dashboard tab hosts multiple locally persisted Home Assistant dashboards. Each dashboard is an ordered vertical sequence of editable card-container blocks. Containers—not individual cards—own layout and responsive behavior.

This produces predictable Android/iOS parity, removes masonry gaps and card-size choices, and keeps every template editable.

## Shared model

`dashboard_definitions.json` uses schema version 4 and stores data per Home Assistant instance ID:

```kotlin
DashboardStoreDocument(
    schemaVersion = 4,
    instances = Map<String, InstanceDashboards>,
)

DashboardDefinition(
    id,
    name,
    scope, // legacy persistence compatibility only
    rank,
    containers = List<DashboardContainerDefinition>,
)

DashboardContainerDefinition(
    id,
    title,
    rank,
    layoutPreset,
    items = List<DashboardItem>,
)
```

Dashboards may contain zero blocks. Containers may be empty while editing and are hidden during normal viewing. Containers cannot nest. An entity may occur once per dashboard and may occur on other dashboards.

Every dashboard can use every entity. Old `All` / `Area(areaId)` values remain decode-compatible only; they no longer filter candidates or appear in management UI.

## Dashboard creation and responsive containers

New dashboards—including the initial Home dashboard—start completely empty. Users add, remove, duplicate, and reorder blocks in Dashboard Studio.

Container presets are `AdaptiveGrid`, `ControlRow`, `HorizontalStrip`, `StatusList`, `FeaturePanel`, and `AutoFit`. `DashboardResponsiveResolver` maps each preset to shared `Narrow`, `Regular`, and `Wide` specifications: column count, flow, density, width policy, and equal/intrinsic height behavior.

Cards retain semantic variants such as Toggle, Brightness, Thermostat, and Security. `CardSize` and item-level resizing are not part of schema version 4.

## Persistence and migration

KStore remains the atomic persistence boundary. The custom serializer reads schema version before decoding:

- Version 4 decodes normally.
- Versions 1 and 2 convert legacy card layouts into responsive containers and discard their title metadata.
- Version 3 discards the former intro block and normalizes container ranks.
- Successful migrations are atomically rewritten as version 4.
- Unknown future or corrupt documents produce a recoverable read-only error and remain untouched.

Migration preserves dashboard IDs, item IDs, order, variants, options, legacy scope data, and instance isolation. V1 Compact/Standard runs become Adaptive Grid containers, Wide runs become Control Row containers, and Hero runs become Feature Panel containers.

## Ownership and edit sessions

`HomeAssistantViewModel` exposes app/session/registry UI state. `DashboardViewModel` independently consumes `HomeAssistantRepository` and `DashboardRepository`; ViewModels do not depend on each other.

`DashboardRepository` owns persisted dashboard mutations and compare-and-swap draft commits. `DashboardViewModel` resolves live HA entities, projects ordered block UI state, validates variants, dispatches typed HA actions, and owns the active edit session.

`DashboardEditSession` captures the instance ID, dashboard ID, original definition, current draft, a bounded 50-state undo stack, dirty state, saving state, and recoverable errors. Block, container, and card changes mutate only the draft. Dashboard switching is disabled during editing. Cancel discards the draft; leaving the tab retains it in memory; process termination discards it.

Done performs one atomic commit only when the persisted definition still equals the session original. Conflicts and write failures keep the draft open for Retry or Reload. Deleting a nonempty container deletes all contained cards after platform confirmation.

## Platform UI

Both platforms put Dashboard selection and editor controls in the navigation bar. Normal mode shows Dashboard, the active-dashboard menu, Edit, and profile. Editing shows Cancel, Undo, and Done and disables dashboard selection. No picker or Edit action appears inside scrolling content.

The page renders ordered visible container blocks, or an empty-dashboard call to action when no blocks exist. Add Block is available while editing.

Dashboard cards use the same rounded frosted Liquid Glass surface in both the live dashboard and Dashboard Studio, with active cards receiving a blue tint. Studio keeps every block's real preview inside the larger matching glass surface. The selected block receives a subtle accent tint and exposes Settings, Cards, Duplicate Layout, and Remove actions as applicable. Home Assistant controls are disabled in Studio.

Dashboard Studio keeps native iOS list editing active, so system reorder handles remain available on the real block previews throughout the edit session. Move Up/Down accessibility actions use the same draft mutation. Android retains its handle-driven row reorder. Changes update the dashboard draft immediately; Studio Undo reverses them, Studio Done commits the draft, and Studio Cancel discards all changes.

## Verification

Shared tests cover migrations, blank dashboard creation, instance isolation, repository invariants, draft save/cancel, undo, save serialization and locking, conflict recovery, instance invalidation, block/container CRUD, card moves, rank normalization, serialization, and responsive presets. iOS UI coverage verifies dashboard navigation, visible creation entry, edit entry/exit, always-available direct preview reorder, Undo, Cancel restoration, card edit access, and disabled Home Assistant controls. VoiceOver reorder actions, layout-width behavior, and Android gestures still require focused platform verification.

# Dashboard architecture

The Dashboard tab shows the home as **pages of widgets**: Home, one page per room, one
page per category, and any custom dashboards the user makes. Pages are generated from
Home Assistant areas and devices; the user only stores what they changed. Editing happens
in place, like the iPhone home screen. Visual rules are in [`../DESIGN.md`](../DESIGN.md).

Code lives in `shared/src/commonMain/kotlin/pl/onegeekypal/homepurser/dashboard/`.

## Pages

| Page | Route | Content |
| --- | --- | --- |
| Home | `DashboardRoute.home` | Status chips, attention banner, scenes row, Favourites, customisable room cards, custom dashboard links |
| Room | `DashboardRoute.room(areaId)` | Every primary device in that area, as widgets |
| Category | `DashboardRoute.category(c)` | Matching devices from every room in one grid, each labelled with its room, plus a bulk action (Lights: turn off all) |
| Custom | `DashboardRoute.custom(id)` | User-made titled sections of widgets |

The page title is a menu that reaches every page (`DashboardPageUiState.navigation`).
Status chips double as the way into Category pages.

**Categories** (`DashboardCategory.includes`):
- Lights: `light`
- Climate: `climate`, plus temperature and humidity sensors
- Blinds: `cover`
- Security: `lock`, plus door, window and garage-door contact sensors
- Switches: `switch`, `input_boolean`, `fan`

A chip is shown only when its category has devices. The Climate chip shows the average
indoor temperature; sensors without an area (usually outdoor) are left out of it.

**What appears on generated pages.** Discoverable, non-diagnostic entities that the card
factory can render and that `DashboardEntityRelevancePolicy` classifies as Primary, plus
sensors with useful readings. Disabled and hidden registry entries never appear.

**What the user places.** Pins, custom sections, devices added to a Room or Category page
(`PageOverrides.added`) and room-card buttons resolve against every discoverable,
renderable entity, so anything the Add sheet offers can be shown.

**Home details.**
- **Favourites:** until the user arranges them, Home suggests the first thermostat, the
  first light in each room (rooms alphabetical) and the first lock, at most 8. The
  suggestion is deterministic: no usage tracking.
- **Attention:** active smoke, gas, moisture or safety sensors, then batteries below 20%.
- **Scenes:** by default the first 6 scenes alphabetically. A saved `scenes` choice can
  also include scripts; those are shown but disabled, because they can need inputs the
  row cannot ask for.
- **Room cards:** see [Room cards](#room-cards). Rooms without devices are hidden.

## Widgets

Every widget has a fixed size on one shared grid (`DashboardWidgets.kt`):

| Size | Grid units | Used for |
| --- | --- | --- |
| Mini | 1×1 | Icon and short value |
| Small | 2×1 | Icon, name and state (the default) |
| Wide | 4×1 | Identity plus one inline control |
| Large | 2×2 | One large control (thermostat, brightness, lock) |
| Hero | 4×2 | Large content |

- **`DashboardGridEngine`:**
  - picks columns from the available width: units of about 84 pt with 10 pt gaps; at
    least 4 columns, always an even number, up to 12
  - packs widgets first-fit in reading order, so small widgets fill holes beside large
    ones
  - both platforms place views from its output, so iOS and Android lay out identically
- **`WidgetSpecs`:** per device kind, the supported sizes, the default size and the
  icon's quick action. `fit` maps an unsupported saved size to the nearest supported one.
  `generatedPageDefault` makes numeric sensors Wide on Room and Category pages.
- **`WidgetContent`:** `WidgetSpecs.content(card, size)` says what a widget shows
  (`LevelBar`, `Dial`, `Sparkline`, `Timeline` and so on), so both platforms render the
  same layouts. Every size maps to something, including sizes reached only through larger
  text. `needsHistory` marks the ones that draw 24 hours.
- **Large text:** at accessibility text sizes, `accessible` grows a widget one size
  (Mini→Small, Small→Wide, Large→Hero) instead of clipping it. Grid rows also scale with
  the font size.

`DashboardCard` is the runtime state of one entity widget, built by
`DashboardEntityCardFactory` and cached by `DashboardCardProjector` while neither the
entity nor its command state changes. Its `changedAtEpochSeconds` (from `last_changed`)
backs "On · 2 h"; platforms re-render that line once a minute.

## History

`EntityHistoryRepository` (a Koin singleton) loads 24 hours of
`/api/history/period` for the graphs.
- The ViewModel asks only for the entities of visible widgets whose content needs history.
  Thermostats are requested with attributes (their reading is `current_temperature`);
  everything else uses the minimal response.
- Results are cached per connection owner for 5 minutes. An owner change drops the cache.
- `HistoryShaping` turns samples into 48 evenly spaced points (each value held until the
  next change), the low and high, and on/open spans, all as window fractions in
  `WidgetHistory`.
- A failed request keeps the previous data and retries after the TTL. Nothing from the
  response is logged.

## Room cards

`DashboardPagesComposer` builds one `DashboardRoomUiState` per area with devices: icon,
temperature, humidity, lights on, open doors and windows, any safety alert, size, accent
and up to four buttons. A button is either the room's lights
(`ROOM_LIGHTS_BUTTON`) or a device widget whose quick action it performs.

`RoomCardOptions` (in `HomeLayout.roomCards`) holds size, icon (`mdi:` name), accent,
temperature and humidity sensors, and buttons. Null means automatic: the Home Assistant
area icon, the first matching sensor then the thermostat, and the room-lights button.
Missing devices are skipped.

## Persistence

`HomeLayoutRepository` stores `HomeLayoutDocument` in `home_layout.json`:
- current format only, schema 1
- keyed by connection ID, so accounts never share a layout

`HomeLayout` holds:
- `favourites`: pinned Home widgets in order. `null` means "not customised yet": Home
  shows suggestions. The first change saves the visible suggestions as real pins.
- `rooms` / `categories`: `PageOverrides` on top of generated pages, made of `order`,
  `sizes` and `hidden`. Devices that aren't listed keep their generated place, so devices
  added in Home Assistant later still appear.
- `dashboards`: custom dashboards, each with sections of `PinnedWidget`s.
- `roomOrder`, `hiddenRooms`, `roomCards`: room order, hidden rooms and each card's choices.
  Hidden rooms stay reachable from the title menu.
- `scenes`: stored but not yet editable in the UI.

**Device references.** Devices are referenced by registry identity (`dynamicIdentity()`),
with the entity ID as a fallback, so renaming an entity in Home Assistant keeps its
place.

**Unreadable files.** A file that can't be read, or has another schema version, is left
untouched. Writes are then blocked with an error, and `resetPageLayouts()` is the
explicit way out. See [`CURRENT_FORMAT_POLICY.md`](CURRENT_FORMAT_POLICY.md).

## ViewModel

`DashboardViewModel` exposes one `pageState: StateFlow<DashboardPageUiState>`. It
recomposes when any of these change:
- the live Home Assistant snapshot
- command states
- the route
- the edit draft
- the saved layout

The page state also carries `isConnected` and any layout save `error`.

**Navigation and editing.**
- **Navigation:** `navigate(route)`. Ignored while editing.
- **Editing:**
  - `beginPageEditing` copies the saved layout into a draft. `moveWidget`,
    `setWidgetSize`, `removeWidget`, `addWidgets` and the custom-section intents change
    only the draft, with up to 50 undo steps (`undoPageEditing`).
  - `finishPageEditing` saves; it returns `false` and stays editing when the save fails.
    `cancelPageEditing` discards the draft.
  - Outside editing, the same intents save at once. The context menu and detail sheet
    use this, including `setOnHome`.
  - On Room and Category pages, removing a widget hides it. Adding brings hidden devices
    back.
- **Add sheet:** `addCandidates()` returns what the current page can offer: everything
  on Home and custom dashboards, the room's devices on a Room page, matching kinds on a
  Category page.
- **Custom dashboards:** `createCustomDashboard(name, icon, startFrom)` can copy a Room
  or Category page's devices as its first section.
- **Room cards:** `moveRoom`, `setRoomHidden`, `setRoomCardSize`, `setRoomCardIcon`,
  `setRoomCardAccent`, `setRoomSensor`, `setRoomButtons`, `resetRoomCard` and
  `roomCustomisation(areaId)` (what the Customise Room sheet offers). They share the
  draft, undo and save path.
- **Connection change:** when the active connection changes, pending commands, the edit
  draft and the route are reset.

**Device commands.**
- **Intents:** `primaryAction`, `setPower`, `setPercentage`, `setTargetTemperature`,
  `setHvacMode`, cover open/close/stop, light colour and white temperature, plus
  `setRoomLights` for a room's lights.
- **When nothing is sent:** while editing, while offline, when a command is already
  pending for that device, or when the device already matches.
- **Lifecycle:** Sending → AwaitingDevice → done when Home Assistant reports the new
  state.
  - No confirmation within 10 s, or the connection drops meanwhile: the widget shows
    "Outcome unknown". It is never shown as done, and no retry is offered, because the
    action may have happened.
  - Rejected by Home Assistant: Failed, with Retry. Locks are never offered a retry, so
    every unlock is confirmed again.
- **Scenes:** `activateScene` uses the repository's overview routine path.
- **Testing seams:** the connection state, entity states and service execution are
  constructor parameters, so `DashboardCommandTest` drives the command path without a
  server.

`MockDashboardViewModel` renders `DashboardSampleHome` through the production composer
for previews, UI tests and screenshots. It never sends commands.

## Platform UI

| | iOS (`HomePurseriOS/HomePurseriOS/Dashboard/`) | Android (`HomePurserAndroid/.../android/`) |
| --- | --- | --- |
| Pages and header | `Pages/DashboardPagesScreen.swift`, `PageHeaderViews.swift`, `RoomCardsView.swift` | `DashboardPages.kt` |
| Widgets and grid | `Widgets/WidgetGrid.swift` (`WidgetGridPlacement` Layout), `WidgetView.swift`, `WidgetContentViews.swift`, `WidgetControls.swift`, `WidgetCharts.swift` (Swift Charts) | `DashboardWidgets.kt` (`WidgetGrid` Layout), `DashboardWidgetContent.kt` (graphs drawn on Canvas) |
| Room cards | `Pages/RoomCardsView.swift`, `Editing/RoomCustomiseSheet.swift` | `DashboardRoomCards.kt` |
| Detail sheet | `Pages/DeviceDetailSheet.swift` with `Canvas/` controls | `DeviceDetailSheet` in `DashboardPages.kt` |
| Editing | `Editing/EditableWidget.swift`, `AddWidgetSheet.swift`, `NewDashboardSheet.swift` | `DashboardPageEditing.kt` |
| Sample home | `-pages-ui-test` launch argument; widget gallery `--widget-gallery` (`-dark-cards`, `-accessible-cards`) | debug `DashboardPagesPreviewActivity` (`--ez gallery true`) |

Accessibility identifiers (iOS) and test tags (Android) share names such as
`statusChip_Lights`, `pageBackHome`, `pageEditDone` and `editRemove_<id>`.

## Verification

- **Shared tests** (`shared/src/commonTest/.../dashboard/`):
  - `DashboardWidgetsTest`: grid packing, widget specs and content per size
  - `DashboardHistoryTest`: history parsing, shaping and caching
  - `DashboardPagesComposerTest`: page composition, room cards, page editing and added
    devices
  - `DashboardCommandTest`: the command lifecycle
  - `DashboardDomainTest`: entity resolution, the card factory, quick actions and
    capability checks
  - `DashboardSnapshotReadinessTest`
- **iOS UI tests** (`DashboardUITests`): offline banner, navigation, editing with
  Undo/Add, custom dashboard creation, and hiding, showing and resizing rooms.
- **Android instrumented tests** (`DashboardNavigationTest`): category navigation, edit
  mode, room cards and the offline banner.
- **Not automated:** live Home Assistant behaviour (including history responses) and
  VoiceOver/TalkBack walkthroughs.

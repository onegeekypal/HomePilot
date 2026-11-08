# Dynamic dashboard blocks

## Architecture

Dynamic blocks extend `DashboardContainerDefinition` with an optional
`dynamicDefinition`. They remain ordinary Card Collection blocks in the dashboard
tree, so moving, sizing, duplication, deletion, undo, and dashboard Done/Cancel
continue to use the existing editor and repository.

`DashboardDynamicSource` identifies one HA area, all areas, or an HA domain.
The initial category is `light`. Area membership uses the existing resolver:
entity registry area first, then device registry area. Names are display values,
not source identities.

`DashboardDynamicComposer` creates a structural index from resolved registry
metadata, relevance, titles, areas, and card capabilities. It caches generated
groups and `DashboardItem` descriptors by block ID, structural configuration, and index revision.
Ordinary state changes reproject card values and summaries, without rebuilding
the cached group hierarchy. Registry refreshes wait for a complete registry
snapshot before changing the structural index.

Room arrangement and device arrangement use independent `DashboardResponsiveLayout`
values. Expanded Rooms materializes a runtime section hierarchy: room sections
contain existing production card collections. Room sections have content-driven
height; they are not fitted into fixed-height device cells. Layout and collapse
settings reuse the structural hierarchy rather than rediscovering entities.

Generated descriptors enter the existing `DashboardCardProjector`,
`DashboardEntityCardFactory`, native card faces, responsive container layouts, and
device command lifecycle. The ViewModel retains descriptors for command lookup;
generated children never become editable persisted dashboard items.

### Relevance and overrides

`DashboardEntityRelevancePolicy` is the shared extension point for relevance:

- HA-disabled or HA-hidden entities/devices are excluded.
- HA `diagnostic` and `config` entities are diagnostic.
- Everyday control domains and safety binary sensors are primary.
- Other readings and status entities are secondary.

The composer removes user-hidden entities before generating cards, summaries, or
aggregate action targets. Favorites sort first, then explicit order, relevance,
and name. Compact rooms select up to three important cards. Standard includes
eligible primary entities without an arbitrary count limit. Detailed also includes
secondary entities. Categories groups important entities by domain. Diagnostics
remain available through Room Details, not through a separate Show All mode.
Favorites can promote a diagnostic entity, but never override a hidden choice.

Card presentation precedence is per-entity override, block card style,
capability-based recommendation, then a compatible fallback. Invalid variants
fall back at projection time; the saved choice remains available if capabilities
return. These blocks inherit the production card system's supported domains;
they do not introduce new media, camera, or vacuum controls.

## Persistence and identity

Schema 16 reads schema 15, schema 14 dynamic blocks, and older ordinary dashboards.
Only source, block/room presentation, room/device layouts, grouping, room collapse availability,
aggregate action availability, room design, favorites, hidden entities/rooms, ordering, and
entity and per-room presentation overrides are saved. Generated groups, members, values, and counts
are runtime state.

Overrides use an integration-scoped identity composed of entity domain, registry
platform, config entry ID, and registry unique ID. Length-prefixed components
avoid separator collisions. Entities without registry identity use their HA
entity ID. This fallback survives reload/reconnect but cannot promise to follow
an HA rename when no registry identity exists.

Dashboard storage already scopes configuration by HA instance. Runtime caches
are cleared on instance changes. Duplication copies configuration and assigns a
new block ID. Changing source resets source-specific choices in the editor; the
ViewModel also reconciles submitted overrides against the new membership.

Schema 14 migration interprets the old `layout` according to actual previous
behavior: Room Summary layout becomes room arrangement; Expanded Rooms remains
vertically arranged and uses the old layout for devices. Standalone Room and
Category layouts become device layouts. The legacy `showAll` field is discarded.
New writes omit both legacy fields and preserve all favorites, hidden choices,
ordering, and compatible presentation overrides.

Schema 15 and older definitions without a room design retain **Panels**. New room
blocks use **Ledger**. Design is independent of room/device layout, saved card
variants, Summary/Expanded controls, and collapse. Per-room design overrides are
keyed by HA area ID and inherit the block design when absent. Changing only design
reuses cached membership and generated descriptors.

## Native UI

- **Room:** Compact, Standard, Detailed, and Categories presentations. Favorites,
  hidden/restored entities, compatible card variants, and a separate Room Details
  sheet. Its existing outer block can remain collapsible.
- **Rooms:** Automatically discovers HA areas, including empty areas that may gain
  devices later. Room Summary cards or Expanded Rooms, with hide/restore and
  explicit room ordering. New areas append after explicitly ordered areas.
  Room layout independently supports List, Horizontal Scroll, and Grid. Expanded
  Rooms can make each room collapsible independently of the whole block.
- **Category / Lights:** All matching lights, flat or grouped by room, favorites,
  hidden/restored lights, semantic aggregate state, and All Off.
- **Child layout:** Grid, horizontal scroll, or list using existing native
  dashboard layout primitives and shared card sizes. Grid columns are adjustable.
   Per-room device layout, content presentation, card style, design, and collapse overrides
  inherit global defaults until changed; Reset to defaults removes that override.
- **Editing:** Local configuration and actual production previews, then Add or
  Apply into the dashboard draft. Outer Done commits; Cancel discards the draft.
  Generated device membership is customized through overrides rather than
  manually editing the generated hierarchy.

All Off targets visible matching lights only. It uses existing per-device power
commands, pending states, confirmation, and error/retry feedback. No bulk unlock
or other security-sensitive aggregate action is introduced.

Room Details uses the same production containers with all non-hidden devices,
including diagnostic groups. Room collapse only reveals/hides configured content;
it does not change membership. Headers offer a distinct Room Details action.

Generated room collapse keys combine the owning block ID and stable HA area ID;
the existing collapse store additionally scopes them by instance and dashboard.
Room renames and new entities do not reset collapse. Duplicate blocks have
independent preferences. Preview/editor collapse is local and does not write the
collapse store. New rooms initially expand; no configurable initial-collapse
policy or second preference store is introduced.

Horizontal rooms with horizontal device strips are rejected at conflicting
breakpoints, including per-room overrides. Shared draft/repository validation also
rejects dynamic horizontal content inside a horizontal ancestor section.

## Room composition

The inspector exposes **Summary** and **Expanded controls** as room presentations.
Both preserve the configured List, Grid, or Horizontal Scroll room arrangement.
Expanded room headers place Details beside room identity, with a separate collapse
affordance. Content uses restrained boundaries, compact padding, and quieter
domain labels; a single visible domain does not repeat a redundant heading.
Generated device collections cap each configured column at approximately 400
native layout units. The subsequent dashboard/card redesign applies flat surfaces
to ordinary cards as well as dynamic room content; other app navigation is unchanged.

Room design offers three visual compositions without replacing the layout engine:

- **Ledger:** unframed room sections, quiet dividers, and compact device controls.
- **Panels:** one grouped room surface, with integrated device content rather than
  nested decorative cards.
- **Device grid:** flat individual card surfaces with clear state and explicit
  actions; the user's selected layout still determines their arrangement.

Room summaries label inventory as entities rather than an ambiguous total.
"All lights off" is shown only when all matching lights are available and off.
Unavailable entities remain explicit. Empty rooms distinguish no assigned devices
from no selected dashboard controls. No saved layout or presentation preference
is rewritten by this composition update.

## Offline behavior

The ViewModel preserves the last complete HA snapshot during a temporary
disconnect and labels generated state as stale. Existing command gates reject
actions while disconnected or editing. No separate disk cache is introduced:
a cold start without HA metadata cannot discover membership until HA data arrives.
Persisted sources and overrides remain available throughout.

## Adding Low Batteries later

Add a typed `LowBatteries` source with a threshold configuration. Extend the
shared source matcher to select battery-capable entities, and add a structural
input representing threshold membership (below/above), rather than rebuilding
on every battery value change. Reuse relevance, hidden/favorite/order overrides,
generated descriptors, card projection, layouts, and editor transactions.
Add a source picker entry and threshold control. No new card renderer, persistence
of generated children, or generic query language is required.

## Verification

Final Android build passed:

```bash
GRADLE_USER_HOME=/private/tmp/homepilot-gradle \
JAVA_HOME="$(/usr/libexec/java_home -v 27)" \
./gradlew :HomePilotAndroid:assembleDebug --no-daemon
```

Shared native compilation passed with these tasks. The metadata task is skipped
by this project's Gradle configuration; Android compilation also compiles common
sources:

```bash
DEVELOPER_DIR=/Applications/Xcode.app/Contents/Developer \
GRADLE_USER_HOME=/private/tmp/homepilot-gradle \
JAVA_HOME="$(/usr/libexec/java_home -v 27)" \
./gradlew :shared:compileKotlinMetadata :shared:compileKotlinIosSimulatorArm64 \
  :shared:linkDebugFrameworkIosSimulatorArm64 :HomePilotAndroid:assembleDebug --no-daemon
```

The combined invocation passed. Earlier Android integration errors were corrected;
the final standalone Android command above also passed after collapse fixes.

Final iOS simulator build passed:

```bash
DEVELOPER_DIR=/Applications/Xcode.app/Contents/Developer \
GRADLE_USER_HOME=/private/tmp/homepilot-gradle \
JAVA_HOME="$(/usr/libexec/java_home -v 27)" \
xcodebuild -quiet -project HomePilotiOS/HomePilotiOS.xcodeproj \
  -scheme HomePilotiOS -configuration Debug \
  -destination 'platform=iOS Simulator,id=EBB2EA15-9287-4C5E-83E3-D5B2AFB46A05' \
  -derivedDataPath /private/tmp/homepilot-adjustable-rooms \
  build CODE_SIGNING_ALLOWED=NO
```

`git diff --check` passed. Initial native framework linking needed the explicit
`DEVELOPER_DIR` above; no toolchain blocker remains. Initial Kotlin/Swift
integration errors were corrected before the final builds.

Focused shared tests were added for regeneration, state-only cache reuse,
registry identity across renames, persistent hidden/favorite overrides,
diagnostics, area assignment, empty rooms, registry loading, source changes,
schema 13 compatibility, schema 14 layout migration, inherited room overrides,
stable room identities, layout/cache reuse, curation limits, and horizontal layout
validation. Tests and lint were not run because they were not
requested. Live Home Assistant interaction and visual simulator inspection were
not performed; successful builds do not establish those acceptance checks.

### Composition redesign verification

The composition update passed the following build commands:

```bash
DEVELOPER_DIR=/Applications/Xcode.app/Contents/Developer \
GRADLE_USER_HOME=/private/tmp/homepilot-gradle \
JAVA_HOME="$(/usr/libexec/java_home -v 27)" \
./gradlew :shared:compileKotlinIosSimulatorArm64 :shared:linkDebugFrameworkIosSimulatorArm64 --no-daemon

GRADLE_USER_HOME=/private/tmp/homepilot-gradle \
JAVA_HOME="$(/usr/libexec/java_home -v 27)" \
./gradlew :HomePilotAndroid:assembleDebug --no-daemon

DEVELOPER_DIR=/Applications/Xcode.app/Contents/Developer \
GRADLE_USER_HOME=/private/tmp/homepilot-gradle \
JAVA_HOME="$(/usr/libexec/java_home -v 27)" \
xcodebuild -quiet -project HomePilotiOS/HomePilotiOS.xcodeproj \
  -scheme HomePilotiOS -configuration Debug \
  -destination 'platform=iOS Simulator,id=EBB2EA15-9287-4C5E-83E3-D5B2AFB46A05' \
  -derivedDataPath /private/tmp/homepilot-room-composition \
  build CODE_SIGNING_ALLOWED=NO
```

The initial Android assemble timed out during packaging; rerunning completed.
`git diff --check` passed. Summary regression tests were added but not run.
Tests and lint remain unrequested. An iPad simulator launch and screenshot showed
"Home Assistant not configured", so populated room composition and live device
interactions could not be visually verified. No HA configuration or credentials
were changed. The simulator started for this inspection was shut down afterward.

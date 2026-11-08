# HomePilot Dashboard Block System

## Composition

Dashboard owns ordered blocks. Sections contain blocks; Card Grid, Card Collection,
and Feature Card contain ordered `DashboardItem`s. Heading contains neither.
A card occupies one slot regardless of its number of bound entities.

Block geometry remains independent from card content: Small/Medium/Large heights
are 112/236/360 points or dp, with 12-point gaps. Card Grid capacity remains fixed
across breakpoints. Phone supplies base layout; Small Tablet inherits Phone;
Large Tablet inherits Small Tablet. Existing nested section and collapse behavior
is unchanged. Overflow in composite cards opens details rather than nested scrolling.

## Card families (schema 13)

`DashboardItem` retains stable `id`, `rank`, and typed `content`. Exactly one payload
must match `DashboardCardContentType`:

- Entity: existing single-entity controls and display variants.
- Device Overview: physical device ID, explicit primary entity ID, ordered related entities.
- Entities List: ordered readings/controls within a single card surface.
- Group Control: explicit All on / All off with member state and command outcomes.
- Gauge: numeric entity state, finite minimum/maximum, optional warning/critical thresholds.

Display options provide title override and name/state visibility. A single entity
may appear in multiple cards. Selection members are deduplicated during resolution.
No synthetic entity IDs represent composite cards.

Schema 12 migrates to 13 without changing existing content, IDs, ranks, layouts,
headers, or options. Earlier supported migrations remain in place. Newer documents
retain existing no-overwrite protection. Existing entity collections are not converted.

## Sources and catalog

The product research and adopted interaction rationale are recorded in
[`docs/DASHBOARD_CARD_RESEARCH.md`](docs/DASHBOARD_CARD_RESEARCH.md).

The transient composer separates five concepts instead of treating every catalog row as
the same kind of "card type":

1. `DashboardCardSource` identifies an entity, device, Home Assistant group, explicit
   selection, or live query.
2. `DashboardCardCapabilityProfile` normalizes whether that source is numeric,
   controllable, secure, range-aware, available, and readable.
3. `DashboardCardArchetype` describes the job: Control, Metric, Summary, or Collection.
4. `DashboardCardRecipe` combines an archetype, compatible source kinds, a presentation,
   and a builder for the existing typed persisted definition.
5. `DashboardCardDraft` remains the immutable configuration that both native editors save.

`DashboardCardComposer` owns compatibility, deterministic ranked recommendations, reasons,
and recipe-to-draft conversion. Discovery still starts from either Your Home (source first)
or Card Gallery (presentation first), but both are views over the same recipes. The gallery
is grouped by semantic archetype. The destination block determines preview size. Preview
controls cannot dispatch.

Your Home groups entities by room, retains an Unassigned section, marks entities already
used on the dashboard without preventing duplicates, explains the top recommendation, and
supports atomic multi-add using recommended recipes. Control Tile, Status Tile, Value, Gauge,
Entity List, Device Overview, and Group Control map to the existing typed payloads, so the
composer migration requires no persisted schema change. Presentation is explicit: choosing a
Status Tile for a numeric sensor no longer silently produces the same Value card.

Membership modes for lists/groups:

- Fixed (default): persisted entity IDs, preserving chosen order and missing members.
- Home Assistant group: reference to group entity; group IDs need not use `group.` domain.
- Live: area/type criteria with explicit exclusions; includes future matching entities.

HomePilot selections are card-local. They never create Home Assistant helpers.
Live selections exclude diagnostic/configuration, hidden, disabled, and group entities.
An advanced discovery toggle exposes diagnostics; hidden/disabled entities remain excluded.
Device grouping uses registry relationships, never naming heuristics. Primary entity
is automatically suggested only when unambiguous, then persisted explicitly.

## State, capabilities, and commands

Shared resolver combines entity state and entity/device/area registries. Card projection
fingerprints all dependencies plus resolved membership. Unrelated updates reuse cached
cards. Registry refresh occurs on connect and registry update events; failures preserve
last successful registry snapshots and expose retry feedback.

Entity controls use domain, supported features, and relevant attributes. Unsupported
variants are not offered; dispatch validates capabilities and availability again.
Existing lock-unlock confirmation remains native on both platforms.

Group Control v1 supports lights, switches/input_booleans, and fans. Other domains
remain available as individual controls or Entities List members. Existing HA groups
use server state and target their group entity. Local group operations snapshot member
IDs, dispatch explicit on/off sequentially, and track each result:

- Accepted: service request accepted; actual state continues from HA updates.
- Failed: request failed; eligible for explicit retry.
- Uncertain: timeout; not automatically retried.
- Skipped: unavailable/unsupported, or edit/session context changed.

Partial outcomes remain in card details. Empty groups disable controls. Missing members
remain visible. Invalid or unavailable gauge state never becomes zero; only visual fill
is clamped, retaining the actual out-of-range reading.

## Editing and validation

Add/Save Card performs one draft mutation and one undo entry. Configuration Back retains
pending values; Cancel discards configuration. Deleted/full destinations show errors and
retain configuration. Existing card editor adds Configure Card while keeping Move/Remove.

Dashboard save/cancel/reload, stale-original rejection, 50-state undo, Arrange Blocks,
capacity checks, responsive inheritance, and collapse persistence remain unchanged.

Validation covers typed payloads, device membership, group domain support, numeric gauge
ranges/thresholds, and configuration source eligibility. Tests cover schema round trips,
member ordering/missing state, live selection/exclusions, dependency invalidation, primary
selection ambiguity, unsupported capabilities, partial command outcomes, and draft undo.

## Deferred families

Richer media/vacuum/light/climate controls, room summaries, attention lists, history,
statistics, energy, weather, camera, calendar/to-do, and content/navigation cards remain
future extensions. No HACS JavaScript embedding or general template runtime is introduced.

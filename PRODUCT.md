# HomePurser

<!-- impeccable:product-schema 1 -->

## Platform

adaptive

## Users

People controlling their Home Assistant home through HomePurser. The current user
uses phone and tablet equally. Household members also read the Agenda: several
people in the home share the same calendars and to-do lists. Broader audience
research is not established.

## Product Purpose

Make Home Assistant device state understandable at a glance and supported device
controls easy to reach, through a native dashboard that works well before it is
customised. Alongside it, the Agenda is the household's planner: Home Assistant
calendars and to-do lists, next to the user's own Apple calendars, used daily.
Dashboard and Agenda are peer tabs; neither is a secondary utility.

## Operating Context

Phone and tablet use are equally important. Android uses Jetpack Compose; iOS
uses SwiftUI. Shared Kotlin owns Home Assistant access, state, and persistence.

## Capabilities and Constraints

- The Dashboard tab is generated from Home Assistant areas and devices: Home
  (status chips, attention, scenes, favourites, rooms), a page per room, a page per
  category (Lights, Climate, Blinds, Security, Switches), and custom dashboards.
- Devices are widgets in fixed sizes on one grid. Users reorder, resize, add, remove
  and pin them to Home in place, with Undo, and build custom dashboards from titled
  sections. Generated pages keep only the user's changes, so new devices still appear.
- Each size shows more: level controls, a thermostat dial, blind position, and 24-hour
  graphs for readings and doors.
- Room cards on Home come in three sizes with a chosen colour, icon, sensors and one-tap
  buttons, and can be reordered or hidden.
- The Agenda tab shows Day, Week, Month, Year and List views of Home Assistant
  calendars and to-do lists, merged with Apple calendars on iOS.
- To-dos live on the calendar: HA to-do items with due dates appear on the timeline,
  can be completed there, and overdue ones are surfaced. This must be preserved.
- The Agenda works offline from cache: the last synced agenda is shown when Home
  Assistant is unreachable, with an honest sync status. This must be preserved.
- Current behaviour, not yet confirmed as fixed: Apple calendars are shown read-only,
  and new events and to-dos are created in Home Assistant calendar and to-do entities.
- Registries browses Home Assistant areas, devices and entities. Messages is a
  placeholder tab with no defined function yet.
- Supported commands, offline safety, editing/preview safety, and unlock
  confirmation must survive visual changes.
- Do not invent device capabilities or rewrite saved layout choices merely to
  make a visual demonstration attractive.

## Brand Commitments

The product name is HomePurser. Blue is the primary colour on both platforms. Colour is
otherwise reserved for lights, heating and security, where it carries meaning. Device kind
is shown by icon and label. Agenda keeps its calendar and to-do source colours.
The look is **native-first** (each platform keeps its own system
styles, materials and type) on one shared set of neutral surfaces, so Android does not follow
the wallpaper's dynamic colour. Values are in [`DESIGN.md`](DESIGN.md#design-system). No custom
typeface and no external visual reference have been confirmed.

## Evidence on Hand

`docs/PROJECT_KNOWLEDGE.md`, `docs/DASHBOARD_ARCHITECTURE.md` and `DESIGN.md`
describe existing behavior; `docs/DASHBOARD_CARD_RESEARCH.md` records the research
behind the interaction model. Native preview
fixtures provide synthetic device states; they are not live Home Assistant data.

## Product Principles

- Show device state honestly, including unavailable and pending states.
- Keep primary commands explicit and distinguish them from Details.
- A good default first; deep customization without engineering vocabulary.
- Treat phone and tablet as equally important usage contexts.
- The household shares one picture of time: calendars and to-dos are a peer to
  device control, readable by anyone in the home.

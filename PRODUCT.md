# HomePilot

<!-- impeccable:product-schema 1 -->

## Platform

adaptive

## Users

People controlling their Home Assistant home through HomePilot. The current user
uses phone and tablet equally. Broader audience research is not established.

## Product Purpose

Make Home Assistant device state understandable at a glance and supported device
controls easy to reach, through a native dashboard that works well before it is
customised.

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
- Supported commands, offline safety, editing/preview safety, and unlock
  confirmation must survive visual changes.
- Do not invent device capabilities or rewrite saved layout choices merely to
  make a visual demonstration attractive.

## Brand Commitments

The product name is HomePilot. No independent brand palette, typography, or
external visual reference has been confirmed.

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

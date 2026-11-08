# HomePilot

<!-- impeccable:product-schema 1 -->

## Platform

adaptive

## Users

People controlling their Home Assistant home through HomePilot. The current user
uses phone and tablet equally. Broader audience research is not established.

## Product Purpose

Make Home Assistant device state understandable and supported device controls
accessible through a customizable native dashboard.

## Operating Context

Phone and tablet use are equally important. Android uses Jetpack Compose; iOS
uses SwiftUI. Shared Kotlin owns Home Assistant access, state, and persistence.

## Capabilities and Constraints

- Manual dashboard collections and dynamically discovered Room, Rooms, and
  Lights blocks share production device cards.
- Users choose layouts, card sizes and variants, favorites, hidden entities,
  ordering, and optional room collapse.
- Supported commands, offline safety, editing/preview safety, and unlock
  confirmation must survive visual changes.
- Do not invent device capabilities or rewrite saved layout choices merely to
  make a visual demonstration attractive.

## Brand Commitments

The product name is HomePilot. No independent brand palette, typography, or
external visual reference has been confirmed.

## Evidence on Hand

`docs/PROJECT_KNOWLEDGE.md`, `docs/DYNAMIC_DASHBOARD_BLOCKS.md`, and
`docs/DASHBOARD_CARD_DESIGN.md` describe existing behavior. Native preview
fixtures provide synthetic device states; they are not live Home Assistant data.

## Product Principles

- Show device state honestly, including unavailable and pending states.
- Keep primary commands explicit and distinguish them from Details.
- Preserve customization and existing supported device behavior.
- Treat phone and tablet as equally important usage contexts.

# HomePilot dashboard design

## Scope and authority

This visual language covers dashboard cards and dynamic room sections on Android
and iOS. Navigation, unrelated screens, and device capabilities are outside this
redesign. The user approved all three sketches in
`.impeccable/mocks/decision/`: Ledger, Panels, and Device grid. These are selectable
room compositions, not competing app themes.

## Visual language

- Use native typography, system color roles, and light/dark appearance.
- Keep room identity prominent; device identity and state remain readable beside
  explicit controls. Domain labels are secondary.
- Prefer flat surfaces and quiet separators. Do not use decorative gradients,
  colored halos, oversized icon badges, or repeated nested card frames.
- Reserve color for interaction and honest device state. Do not make every domain
  a different pastel color.
- Use restrained corner radii on individual tiles and grouped room surfaces.
- Preserve native interaction sizes and accessibility scaling. Long device names
  must not displace the primary control or hide Details.

## Room compositions

**Ledger** uses unframed room sections and compact device content. Separators and
alignment carry the hierarchy rather than individual decorative tile backgrounds.

**Panels** gives each room one grouped surface. Device content is integrated within
that surface; avoid a card inside another card for every device.

**Device grid** gives individual device cards flat surfaces and clear state/action
hierarchy. Its name describes the visual composition, not a forced layout setting.

## Independent preferences

Design, room arrangement, device arrangement, Summary/Expanded controls, collapse,
and saved card choices remain independent. Switching design never silently resets
membership, order, favorites, hidden entities, card variants, or saved size.

New room blocks start with Ledger. Existing definitions without an explicit design
retain Panels. Per-room overrides inherit the block choice until changed.

## Native and responsive behavior

Phone and tablet are equally important. Share visual roles across device classes,
but use the existing responsive layout primitives rather than stretching phone
cards to fill tablet width. Respect configured List, Grid, and Horizontal Scroll
arrangements. Preserve native safe areas, platform controls, and navigation.

## Interaction contract

Primary commands use explicit controls; background taps never issue commands.
Details remains independent. Offline, pending, editing, preview, retry, and unlock
confirmation behavior follow the existing shared command lifecycle. Fixture state
must be identified as sample data and must not issue live Home Assistant commands.

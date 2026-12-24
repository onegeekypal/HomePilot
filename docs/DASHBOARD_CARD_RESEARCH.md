# Dashboard Card Research

> Research record. The dashboard it fed into is described in
> [`DASHBOARD_ARCHITECTURE.md`](DASHBOARD_ARCHITECTURE.md) and [`../DESIGN.md`](../DESIGN.md).

Research refreshed on 2026-09-15. This document records the product evidence behind HomePurser's card picker and interaction model. It is intentionally a design record, not a list of features to copy.

## Sources and observations

### Home Assistant

- [Dashboard cards](https://www.home-assistant.io/dashboards/cards) offers two creation paths: choose entities first or browse by card type. The entity path supports selecting multiple entities and previewing the result. Unassigned entities remain discoverable in their own section.
- [Tile card](https://www.home-assistant.io/dashboards/tile/) treats a tile as a compact overview with configurable tap actions and capability-dependent features. Its entity can open more information while features provide direct controls.
- [Card features](https://www.home-assistant.io/dashboards/features) makes controls modular and exposes only features supported by the chosen card and entity.
- [Sections](https://www.home-assistant.io/dashboards/sections/) uses predictable section grids and keeps grouping separate from card content.

### Apple Home

- [Intro to Home on iPhone](https://support.apple.com/guide/iphone/intro-to-home-iph22d98bbca/26/ios/26) organizes the home through Favorites, categories, and rooms, and lets people rearrange and resize tiles.
- [Control accessories with Home on iPhone](https://support.apple.com/en-au/guide/iphone/iph0a717a8fd/ios) separates the icon's quick action from the name's detailed controls. Available controls depend on the accessory type.

### Google Home

- [Organize your devices](https://support.google.com/googlehome/answer/17075254) makes Favorites the at-a-glance surface and groups All devices by room, with additional purpose-specific categories such as Lighting and Climate.

### Homey

- [Create and manage Homey Dashboards](https://support.homey.app/hc/en-us/articles/16732145289116-Create-and-manage-Homey-Dashboards) uses configurable widgets, supports multiple dashboards for different contexts, and adapts the number of visible columns to the device.

## Synthesis

| Finding | HomePurser decision |
| --- | --- |
| People think in both home objects and visual outcomes. | Offer exactly two top-level routes: **Your Home** and **Card Gallery**. |
| Rooms are the strongest browsing hierarchy. | Group entity candidates by room and keep **Unassigned** visible. |
| Fast defaults reduce configuration work. | Rank recipes from normalized capabilities: Control for actionable sources, Value for numeric readings, and Status for read-only state. |
| Advanced controls depend on capabilities. | Filter presentations and controls from shared entity capabilities, then validate again before saving or dispatching. |
| A tile can support both immediate action and details. | The icon performs the primary quick action; the card body opens controls/details. |
| Dashboards are curated, and duplicates can be intentional. | Mark entities already present without preventing reuse. |
| Layout belongs to the dashboard structure. | Retain block-owned Small/Medium/Large geometry; card content adapts inside it. |

## Critique and boundaries

- Home Assistant's breadth is powerful but its long card catalog exposes implementation vocabulary. HomePurser groups a deliberately small recipe set under four user-facing jobs: Control, Metric, Summary, and Collection.
- Apple Home's split tile target is clear and efficient, so HomePurser adopts it. Security-sensitive actions retain confirmation rather than becoming one-tap shortcuts.
- Google Home's Favorites model validates a curated dashboard, but HomePurser does not add usage tracking or automatic promotion. Recommendations remain deterministic.
- Homey's extensible widgets validate presentation-first discovery, but HomePurser does not add a plugin runtime or third-party card SDK.
- HomePurser previews use real resolved state and the production native card renderer, but are inert so configuration cannot accidentally control the home.

## Resulting architecture

Shared Kotlin owns source normalization, capability profiles, recipes, deterministic ranked recommendations with reasons, validation, schema-13 conversion, and atomic draft mutations. SwiftUI and Jetpack Compose own native navigation, layout, controls, typography, and accessibility. Existing typed card payloads remain the persistence boundary; the composer is transient and requires no schema migration.

The implemented flow is `DashboardCardSource → DashboardCardCapabilityProfile → DashboardCardRecipe → DashboardCardDraft → DashboardCardContentDefinition`. Source-first and presentation-first discovery both call `DashboardCardComposer`; neither platform independently decides which card is compatible or recommended.

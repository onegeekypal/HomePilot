# HomePilot design

## Scope

This covers HomePilot's design system on Android and iOS: the [design system](#design-system)
(tokens, colour, type, shape, components, backgrounds), then the Dashboard tab in detail:
pages, widgets, the detail sheet and in-place editing. Dashboard structure, persistence and
code ownership are in [`docs/DASHBOARD_ARCHITECTURE.md`](docs/DASHBOARD_ARCHITECTURE.md).

> **Status: design plan approved (HP-32).** The design system section is decided and is what
> HP-33 to HP-40 build. None of it is implemented yet.

## Design system

Native first: each platform keeps its own look (iOS system styles and glass materials,
Android Material 3), joined by one set of tokens, one palette and one set of component
names. Tokens are defined natively on each platform (Compose theme, SwiftUI theme
namespace over the asset catalog); this file is the canonical table, and HP-36 adds a
check that both platforms match it. Everything but the Agenda's source calendar colours
comes from a token. No raw colours in screens.

### Decisions

| Area | Decision |
| --- | --- |
| Direction | Native-first |
| Primary colour | Blue, on both platforms |
| State colour model | Blue for everything active, plus domain colours only for lights, heating and security |
| Values | The tables below, light and dark |
| Dark-mode active tiles | Deep fills with light text |
| Surfaces | The fixed neutrals below on both platforms; Android does not use Material You dynamic colour |
| Warnings | No warning colour: quiet card, icon and text. Red is for safety alerts |
| Type | System fonts, named roles |
| Shape | Shared radius scale, native materials |
| Agenda | Source calendar colours kept, readable text computed per event |
| Backgrounds | Redesigned ground-up, ambient and state-aware (HP-40); principles below |

### Colour

Blue is the app. It drives interaction and selection, and it fills any active device that
has no domain of its own (switches, fans, covers, sensors, cooling). Three domains keep a
colour because it carries meaning:

- **Lights:** amber.
- **Heating:** orange.
- **Security:** green when locked; red when unlocked or jammed. Any other lock state is not
  shown as secure.

There is no per-kind rainbow: kind is told by icon and label. Room cards keep their
user-chosen colour as personalisation; an automatic one uses the lights amber.

| Role | Light: fill / glyph / ink | Dark: fill / glyph / ink |
| --- | --- | --- |
| Primary (blue) | `#DCEBFF` / `#0062D6` / `#0B1F3A` | `#17345F` / `#2F7FE6` / `#FFFFFF` |
| Lights (amber) | `#FFEDB8` / `#A86E00` / `#2E2100` | `#4A3A0C` / `#B98200` / `#FFFFFF` |
| Heating (orange) | `#FFE0CE` / `#C74E16` / `#3A1404` | `#552813` / `#D95F24` / `#FFFFFF` |
| Secure (green) | `#D3EFDD` / `#1B7F45` / `#06301A` | `#17402A` / `#279A58` / `#FFFFFF` |
| Attention (red) | `#FFD8D6` / `#C62828` / `#3E0808` | `#5C1D20` / `#D93D42` / `#FFFFFF` |

| Surface | Light | Dark |
| --- | --- | --- |
| Canvas / card | `#F2F4F7` / `#FFFFFF` | `#0F1115` / `#1B1E24` |
| Text / secondary text | `#14171C` / `#5B6472` | `#ECEEF2` / `#9AA3B2` |
| Accent / on accent | `#0062D6` / `#FFFFFF` | `#6FB1FF` / `#00315C` |

Measured (WCAG 2.x): ink on fill at least 11:1 in both modes; white on the glyph disc at
least 4.2:1 light and 3.3:1 dark (icons need 3:1, so dark discs must not carry small text);
secondary text on a card at least 5.9:1.

| State | Treatment | Not colour alone |
| --- | --- | --- |
| Active | Domain or primary fill, glyph on a solid disc | Filled tile |
| Off | Quiet card, domain-coloured glyph | Quiet tile, "Off" text |
| Unlocked | Attention fill | Open-lock icon and "Unlocked" |
| Jammed | Quiet card, red glyph | "Jammed" text |
| Pending, failed, unavailable | As in the [interaction contract](#interaction-contract) | State text |

Warnings such as a low battery have no colour of their own: a quiet card with an icon and
text. Safety alerts (smoke, gas, leak) use attention red. *(The shipping build still shows
low battery in orange.)* **Agenda** events keep the colour their calendar
supplies; the app computes a readable text colour for each event.

### Type

System fonts with named roles, mapped to each platform's text styles so they follow Dynamic
Type and font scale: **largeTitle, title, headline, body, callout, label, caption** and a
**numeric** role with tabular figures for readings (thermostat, sensors). iOS keeps its
text styles; Android defines the full Material 3 type scale (today it sets only one
style). No custom typeface.

### Shape and spacing

Shared radius scale (today's code uses 4 to 22): **sm 8, md 12, lg 18, xl 24**
and **pill**. Tiles and room cards use lg; sheets use xl; chips and buttons use pill.
iOS keeps glass materials and Android uses Material 3 containers in the fixed neutrals, both
on these radii.
Spacing keeps the dashboard grid (about 84 pt units, 10 pt gaps) and adds a 4-based scale
(4, 8, 12, 16, 24) for everything else.

### Components

The inventory the component story (HP-35) unifies, with the same names and variants on
both platforms: widget tile (Mini to Hero), room card (Small, Wide, Large), status chip,
attention banner, scenes pill, section header, sheet and detail sheet, list row, form
field and button (primary, secondary, glass/tonal, destructive), toggle and slider, empty
and error state, avatar. Variants and states are documented here as each is unified.

### Backgrounds

Redesigned from the ground up on both platforms (HP-40): an **ambient, state-aware**
background (for example time of day or lit rooms) plus a static option. Principles: the
background never lowers widget or text contrast (contrast is guaranteed through surface
tokens); it respects reduced motion and battery; it uses the same concepts and names on
both platforms. Persistence is current-format only; old iOS preset choices are not
migrated.

### Rollout

One story and PR each: Android tokens (HP-33) and iOS tokens (HP-34) first, then shared
components (HP-35), the restyles of Dashboard (HP-37), Agenda (HP-38) and Registries,
Profile and Connections (HP-39), backgrounds (HP-40), and the parity and contrast check
(HP-36) last.

## Mental model

**Home → Rooms → Categories**, with devices as widgets: the model Apple Home, Google Home
and Home Assistant's own sections already teach. Home answers "what's going on?" at a
glance. A Room or Category page answers "control this part of the house". Custom
dashboards are for anything else. Users never deal with blocks, containers or layout
settings.

## Pages

- **Title menu:** the page title opens a menu of every page. There is no separate picker.
- **Status chips:** each chip under the Home title shows one category's state ("3 on",
  "21°", "All locked") and opens its Category page. A chip appears only for categories
  the home has.
- **Attention banner:** appears only when something needs action: an active safety
  sensor or a low battery.
- **Scenes row:** a short row of pill buttons.
- **Room cards:** each room in Small, Wide or Large, with its readings, what's going on
  and one-tap buttons. The card opens its Room page. See [Room cards](#room-cards).
- **Room names on other pages:** outside its room page, a widget puts the room in front
  of its state ("Kitchen · Off") instead of adding a line, and the room prefix is removed
  from the device name.

## Widgets

- **Fixed sizes on one grid:**
  - Mini 1×1, Small 2×1, Wide 4×1, Large 2×2, Hero 4×2
  - units of about 84 pt with 10 pt gaps; phones get 4 columns, tablets more
  - every page reads as one tidy grid, never as ragged or masonry cards
- **Every size earns its footprint.** A bigger size adds information or control, never
  just empty space. A size that would add nothing for a device isn't offered.
- **Fixed slots, never stacked fallbacks:**
  - Mini is an icon and a value.
  - Small is an icon and two lines (name, state). Sensors and thermostats show the reading
    large instead.
  - Wide puts one control or graph on the right.
  - Large is a header over one hero visual.
  - Hero adds a graph or secondary controls.

| Device | Mini | Small | Wide | Large | Hero |
| --- | --- | --- | --- | --- | --- |
| Dimmable light | % | state | brightness bar, colour dot | tall brightness slab, colour swatch | — |
| On/off light | state | state | switch, "On · 2 h" | — | — |
| Switch | state | state | switch, "On · 2 h" | — | — |
| Fan | % | speed | speed bar | speed slab | — |
| Cover | — | position | position, open/stop/close | blind showing position, open/stop/close | — |
| Thermostat | — | room reading | target − / + | dial with target and room reading | dial, 24-hour graph, modes |
| Lock | state | state | Lock/Unlock button | large lock button | — |
| Numeric sensor | value | reading | reading, 24-hour line | reading, line, low and high | chart with axis labels |
| Door, window, motion | state | state | 24-hour on/off strip | — | — |
| Unavailable | state | state | — | — | — |

- **State is shown by fill:** an active device is a filled tile, blue unless it is a light
  (amber), heating (orange) or a lock needing attention (red); an inactive one is a quiet
  surface. Each state label appears once; a visible level control carries the percentage,
  so the state line drops it. *(The shipping build still uses eight kind colours.)*
- **Graphs** are quiet and axis-free except at Hero. While history loads, or when there is
  nothing to draw, they show a plain baseline, never invented data.
- **Colour is for state and interaction:** the palette is not decoration. Light mode
  mixes fills toward white, dark mode keeps them deeper, and text keeps its contrast.
- **Depth lives in the detail sheet:** large controls, light colour, Show on Home, and
  command errors with Retry. Widgets stay glanceable.

## Room cards

- **Three sizes on the same grid:**
  - Small: icon, name, readings.
  - Wide: identity and readings, with up to four buttons.
  - Large (default): icon, temperature and humidity, name, a summary, and up to three
    buttons.
- **A lit room is washed in its colour.** With no colour chosen it uses the amber of its
  lights. A safety alert replaces the summary in red.
- **Buttons** are the room's lights as a group by default, or chosen devices, each doing
  that device's quick action. Unlocking still asks first.
- **Customise Room** covers size, colour (Amber, Sage, Blue, Terracotta, Teal, Plum,
  Graphite or automatic), icon, which sensors give the readings, and the buttons, with a
  reset to automatic.

## Interaction contract

- **The icon is the quick action;** the body opens details. Inline controls are their own
  targets. A widget's background never sends a command.
- **Readings and thermostats** have no one-tap action, so the icon opens details too.
- **Unlocking** always asks for confirmation. A failed lock command is never retried
  automatically.
- **Honest states:**
  - Pending shows "Sending" and then "Waiting for device".
  - No confirmation means "Outcome unknown", never "done".
  - Offline disables controls and says so.
  - Sample data never sends commands.

## Editing

- **Long-press a widget:** size (only the supported ones), Show on Home, Remove, Edit
  Page.
- **Long-press a room card:** Customise Room, Size, Hide Room, Edit Page.
- **Edit mode:**
  - widgets jiggle; drag to reorder, and the grid reflows live
  - tap ⊖ to remove; the size badge changes size
  - "＋ Add" ends each section
  - on Home, room cards jiggle too: drag to reorder, ⊖ hides, the badge resizes, a tap
    customises, and "Show Rooms" brings hidden rooms back
  - on custom dashboards, sections can be added, renamed and removed
- **Undo and Done:** the bar offers Undo and Done. Done saves; there is no separate
  Save/Cancel screen.
- **Add Devices sheet:** searchable, grouped by room, and limited to what fits the page.
- **Reduced motion:** when it's on, widgets don't jiggle. Reordering also offers
  Move earlier/later accessibility actions.

## Native and responsive behaviour

- **Phone and tablet are equally important;** tablets get more columns, not stretched
  phone widgets.
- **Large text:** at accessibility text sizes, widgets grow one size and rows grow with
  the text instead of clipping.
- **Native look:** typography, materials, sheets and menus follow each platform.

# HomePurser design

## Scope

This covers HomePurser's design system on Android and iOS: the [design system](#design-system)
(tokens, colour, type, shape, components, backgrounds), then the Dashboard tab in detail:
pages, widgets, the detail sheet and in-place editing. Dashboard structure, persistence and
code ownership are in [`docs/DASHBOARD_ARCHITECTURE.md`](docs/DASHBOARD_ARCHITECTURE.md).

> **Status: design plan approved (HP-32).** The design system section is decided and is what
> HP-33 to HP-40 build. iOS tokens are in `HomePurseriOS/HomePurseriOS/Theme/` and
> `Colors.xcassets` (HP-34); Android tokens are in `MyApplicationTheme.kt`, `ThemeColors.kt`
> and `ThemeMetrics.kt` (HP-33).

## Design system

Native first: each platform keeps its own look (iOS system styles and glass materials,
Android Material 3), joined by one set of tokens, one palette and one set of component
names. Tokens are defined natively on each platform (Compose theme, SwiftUI theme
namespace over the asset catalog); this file is the canonical table.
`scripts/check-theme-tokens.py` (HP-36) reads the colour tables below, checks every
contrast minimum they state in all four appearances, compares iOS's `Colors.xcassets`
with them and exports `docs/design-tokens.json`, which Android's parity test reads. Keep
the tables' layout: the script parses them. Everything but the Agenda's source calendar colours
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
| Warnings | No warning colour: quiet card, icon and text. See [Red](#red) |
| Type | System fonts, named roles |
| Shape | Shared radius scale, native materials |
| Agenda | Source calendar colours kept, readable text computed per event |
| Backgrounds | Plain, Sky light (time of day, weather, season) or four abstract moving styles (HP-40); below |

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
| Attention text (red text on canvas or card) | `#C62828` | `#FF8A85` |

A level bar's fill on a filled surface is white at 90% in light mode and 28% in dark.

On a filled surface all text uses the role ink; secondary text is only for canvas and card.

#### Room colours

Room cards use the user's colour. Amber and automatic are the Lights row, Blue is Primary.

| Room colour | Light: fill / glyph / ink | Dark: fill / glyph / ink |
| --- | --- | --- |
| Sage | `#DDEBDD` / `#4F7A58` / `#14260F` | `#25382A` / `#5E9169` / `#FFFFFF` |
| Terracotta | `#F8DDD4` / `#A8503A` / `#33110A` | `#4D271E` / `#C2664E` / `#FFFFFF` |
| Teal | `#D2ECEA` / `#22756F` / `#06292A` | `#13403E` / `#2E948D` / `#FFFFFF` |
| Plum | `#EEDFF0` / `#8C608F` / `#2A1230` | `#3F2742` / `#A474A8` / `#FFFFFF` |
| Graphite | `#E2E4E8` / `#5F6672` / `#14171C` | `#2F333B` / `#7D8593` / `#FFFFFF` |

#### Increased contrast

Values used when the system asks for more contrast. Anything not listed is unchanged: light
fills stay as above and ink is white in dark mode.

| Role | Light: glyph / ink | Dark: fill / glyph |
| --- | --- | --- |
| Primary | `#0054B8` / `#06101D` | `#112747` / `#2B75D4` |
| Lights | `#7B5000` / `#171000` | `#382C09` / `#9D6E00` |
| Heating | `#973B11` / `#1D0A02` | `#401E0E` / `#C15520` |
| Secure | `#166637` / `#03180D` | `#113020` / `#22864D` |
| Attention | `#AA2222` / `#1F0404` | `#451618` / `#D73C41` |
| Sage | `#3E6046` / `#0A1308` | `#1C2A20` / `#53805C` |
| Terracotta | `#8D4331` / `#1A0805` | `#3A1D16` / `#B25E48` |
| Teal | `#1D635E` / `#031415` | `#0E302E` / `#28827C` |
| Plum | `#704D72` / `#150918` | `#2F1D32` / `#926796` |
| Graphite | `#535963` / `#0A0C0E` | `#23262C` / `#6F7683` |

| Surface | Light | Dark |
| --- | --- | --- |
| Secondary text | `#4D5561` | `#B3BAC5` |
| Accent / on accent | `#004A9F` / `#FFFFFF` | `#9FCBFF` / `#001D38` |
| Attention text | `#AA2222` | `#FFB3AF` |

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

Warnings such as a low battery, an offline connection or presence have no colour of their
own: a quiet card with an icon and text. **Agenda** events keep the colour their calendar
supplies; the app computes a readable text colour for each event (at least 4.5:1), for any
source colour: shared `AgendaHuePalette` tints the ink with the calendar's hue and, only when
that falls short, moves it toward black or white until it reads. Outlined to-dos on the bare
card get their own ink checked against the card. The now line, today's marker and overdue
to-dos use attention red. The Year view's busy days use the primary blue in three strengths.
A light's reported colour (swatch and colour picker) is device data and shown as reported,
never used behind text.

#### Red

Attention red means something is wrong or about to be destroyed: safety alerts (smoke, gas,
leak), unlocked and jammed locks, errors and failed commands, destructive actions, overdue
to-dos, and the Agenda's now line.

### Type

System fonts with named roles, mapped to each platform's text styles so they follow Dynamic
Type and font scale: **largeTitle, title, headline, body, callout, label, footnote, caption, caption2** and a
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

The Dashboard uses the same component names and variants on both platforms (HP-35).
SwiftUI components live in `Shared/Components/` and `Shared/States/` and use the iOS
theme. Compose components live in the `android.components` package and use
`HomePurserTheme.colors`, `HomePurserType`, `Radius`, `Space` and Material theme roles.
Buttons, chips and scene pills have a minimum touch target of 44 pt on iOS or 48 dp on
Android. Labels can grow with the text size.

| Component | iOS | Android | Variants | States |
| --- | --- | --- | --- | --- |
| Button | `HPButton`, `.buttonStyle(.hp(_:))` | `HPButton` | primary (accent fill), secondary (outline, accent text), tonal (glass on iOS, tonal fill on Android), destructive (attention fill and ink); optional icon and full width | enabled, pressed, disabled (45% on iOS, Material disabled on Android) |
| Status chip | `StatusChip` | `StatusChip` | — | quiet (tinted disc), filled (solid disc: the category is active) |
| Scene pill | `ScenePill` | `ScenePill` | — | idle, pending (spinner, "Starting"), failed (attention icon and accessible reason), disabled |
| Attention banner | `AttentionBanner` + `AttentionItem` | `AttentionBanner` + `AttentionItem` | item severity: safety (red disc, banner turns attention fill), notice (quiet card, no colour) | shown only while it has items |
| Section header | `SectionHeader` | `SectionHeader` | optional trailing action (usually a secondary `HPButton` or a menu) | — |
| List row | `ListRow` | `ListRow` | optional icon, subtitle and trailing content (value, toggle, chevron) | static, navigable when hosted in a button or clickable row |
| Empty and error state | `EmptyStateView` | `EmptyStateView` | screen or section; optional action (an `HPButton`) | empty; error (`errorText` in attention text) |
| Widget tile | `WidgetView` | `WidgetView` | Mini, Small, Wide, Large, Hero | active, off, pending, failed, unavailable ([Widgets](#widgets)) |
| Room card | `RoomCard` | `RoomCard` | Small, Wide, Large | lit (room colour wash), safety alert, editing ([Room cards](#room-cards)) |
| Detail sheet | `DeviceDetailSheet` | `DeviceDetailSheet` | — | live device state, command error with Retry |
| Toggle and slider | `WidgetSwitch`, `WidgetLevelBar`, `WidgetLevelSlab`; system `Toggle`, `Slider` elsewhere | `WidgetSwitch`, `WidgetLevelBar`, `WidgetLevelSlab`; Material `Switch`, `Slider` elsewhere | — | enabled, disabled when offline |
| Avatar | `UserAvatarView` | `UserAvatarView` | picture, initials, icon | — |
| Form field | `FormTextField` | Material `OutlinedTextField` | — | — |

Sheets and menus stay native (`.sheet` and `Menu` on iOS, `ModalBottomSheet` and
`DropdownMenu` on Android), on the xl radius. Confirmation dialogs keep their system buttons.

Android’s shared form field is planned for the Profile restyle (HP-39).

### Backgrounds

One background for the whole app (HP-40). Its job is to set a mood and otherwise stay out
of the way: tiles, cards and the agenda are the content. Same names and behaviour on both
platforms; the logic lives in shared `background/`.

| Style | What it is |
| --- | --- |
| **Plain** (default) | The canvas, with one faint neutral pool of light wandering across the top (80-second loop). |
| **Sky light** | A soft wash of the sky's colour, solid to about 8% of the height and gone into the canvas by about 42%, so it sits behind the title and status chips and fades before the tiles. Its lower edge breathes slowly (50-second loop). |
| **Drift** | Three soft colour fields wandering slowly over a light wash of the palette (60-second loop). |
| **Aurora** | Three soft ribbons undulating across the top, each a chain of overlapping soft dots so it has no hard edge (45-second loop). |
| **Horizon** | Colour rising softly from the bottom edge, its fields swelling and sliding (55-second loop). |
| **Tilt light** | A pool of light that shifts as the device tilts, with a slow idle sway (30-second loop). |

Sky light has three signals. Each one is a setting, off by default except time of day:

- **Time of day:** dawn, day, dusk or night, from Home Assistant's `sun.sun` elevation
  (above 6° day; −6° to 6° dawn while rising, dusk while setting; below −6° night). Without
  `sun.sun` it uses the device clock (05–07 dawn, 07–18 day, 18–20 dusk). Off: always day.
- **Weather:** a `weather.*` entity the user picks (the first one by default). Clear and
  partly cloudy leave the sky as it is; cloudy, fog and snow make it **overcast**; rain,
  pouring, hail and lightning make it **rain**. No entity or no connection counts as clear.
- **Season:** from the date, flipped for the southern hemisphere using `zone.home`'s
  latitude. Summer warms the hue slightly, winter cools and greys it.

Top colour of the wash, in OKLCH (lightness, chroma, hue):

| Phase | Light | Dark |
| --- | --- | --- |
| Dawn (dusty rose) | 0.935, 0.040, 12 | 0.310, 0.055, 12 |
| Day (pale blue) | 0.935, 0.042, 238 | 0.320, 0.080, 238 |
| Dusk (muted violet) | 0.925, 0.040, 305 | 0.310, 0.080, 305 |
| Night (deep indigo) | 0.928, 0.030, 272 | 0.280, 0.070, 272 |

| Modifier | Chroma × | Lightness | Hue |
| --- | --- | --- | --- |
| Overcast | 0.35 | −0.008 (dark −0.011) | — |
| Rain | 0.55 | −0.018 (dark −0.025) | −12 |
| Summer | 1.1 | — | +6 |
| Winter | 0.85 | — | −6 |

Rules:

- Light-mode lightness never drops below 0.925. With Increase Contrast, lightness and
  chroma move 40% back toward the canvas.
- Hues stay clear of amber, orange, green and red, which mean lights, heating and security.
- System light/dark always wins: night in light mode is only a cooler, deeper tint.
- Secondary text stays at 4.5:1 or more on every combination (lowest: 4.7:1 light, 4.9:1
  dark). A shared test sweeps them all.
- Every style moves slowly. A change of colour (a new sky, another palette, light/dark)
  crossfades over 3 seconds; instant with Reduce Motion.

#### Abstract styles

Drift, Aurora, Horizon and Tilt light are not tied to any entity. The shapes and motion of
every style come from shared `background/AbstractScene.kt`, so both platforms move alike.
The abstract styles use one of
eight palettes of three colours, all at OKLCH lightness 0.93 (light) or 0.31 (dark), so
secondary text keeps 4.78:1 or more wherever a shape lands (a shared test checks every
colour). Shapes use soft radial or vertical gradients, blended over the canvas with normal
alpha only. The canvas covers them from 28% to 55% of the height, except Horizon, where it
covers the top and clears from 45% to 78%. Plain's pool is `#FAFBFC` light and `#1A1D23`
dark (`#161920` with Increase Contrast), between the canvas and the card.

| Palette | Hues | Chroma light / dark |
| --- | --- | --- |
| Lagoon | 200, 222, 248 | 0.045 / 0.075 |
| Mist | 225, 250, 272 | 0.025 / 0.045 |
| Heather | 282, 302, 322 | 0.045 / 0.080 |
| Rosewood | 322, 338, 354 | 0.040 / 0.060 |
| Glacier | 195, 212, 285 | 0.040 / 0.070 |
| Twilight | 262, 290, 330 | 0.045 / 0.080 |
| Ocean | 232, 246, 262 | 0.050 / 0.090 |
| Sea Glass | 192, 205, 218 | 0.040 / 0.065 |

Motion: at most 30 frames a second, only while visible. Reduce Motion (Android: animations
off) or Low Power Mode (battery saver) holds one still frame. Tilt light reads the gravity
sensor only while it is on screen and moving is allowed.

#### Appearance

Profile → Appearance: **System** (default), Light or Dark, applied to the whole app on both
platforms.

Settings live in Profile → Background on both platforms: the style with a preview, then
the palette grid for the abstract styles, or the three signal switches and the weather
entity picker for Sky light. Stored on
the device; current format only, old iOS preset choices are not migrated. A **Material**
style (quiet textures) was tried and deferred: a texture visible enough to notice lowered
light-mode contrast below 4.5:1.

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
  so the state line drops it.
- **Graphs** are quiet and axis-free except at Hero. While history loads, or when there is
  nothing to draw, they show a plain baseline, never invented data.
- **Colour is for state and interaction:** the palette is not decoration. Light mode
  mixes fills toward white, dark mode keeps them deeper, and text keeps its contrast.
- **Depth lives in the detail sheet:** large controls, light colour, Show on Home, and
  command errors with Retry. Widgets stay glanceable.

## Dashboard styling

How the Dashboard applies the [design system](#design-system) (HP-37). Behaviour, sizes and
saved layouts are unchanged by it.

| Element | Surface and radius | Type roles |
| --- | --- | --- |
| Page title | Canvas, title menu chevron in secondary text | largeTitle |
| Status chip | Card, pill, hairline outline; active chips use the role fill | label (value), caption (name) |
| Attention banner | Card, lg; a safety alert uses the attention fill and ink | label (title), footnote (kind) |
| Scenes pill | Card, pill | label |
| Section header | Canvas | title |
| Widget tile | Role fill when active, card when not; lg | headline or label (name), footnote (state), numeric (readings) |
| Room card | Room colour fill when lit, card when not; lg | headline or label (name), footnote (readings, summary) |
| Detail sheet | System sheet; controls on md and lg | title (name), numeric (target), callout (errors) |
| Connection banner | Glass, pill | label |

- **Widget states:** active is the role fill with a solid glyph disc and role ink; inactive
  is the card with the role glyph; unavailable is the card with secondary text and no
  quick action; pending and failed keep their tile and show the state text from the
  [interaction contract](#interaction-contract) in secondary or attention text. The same
  rules hold in light, dark and increased contrast.
- **Level bars** on a filled tile use the level fill token; on a card they use the role glyph
  over a faint track.
- **Spacing:** the grid keeps its 84 pt units and 10 pt gaps; inside tiles, cards and sheets
  spacing comes from the 4-based scale.
- **Platforms:** iOS uses the `Theme/` type roles, `Theme.Space` and `Colors.xcassets`;
  Android uses `HomePurserType`, `Space`, `Radius` and `HomePurserTheme.colors`. A few
  tight offsets inside widget tiles (2 to 6 pt) and the large reading sizes stay fixed so
  every size keeps its footprint.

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

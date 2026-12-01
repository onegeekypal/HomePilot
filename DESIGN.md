# HomePilot dashboard design

## Scope

This covers the Dashboard tab on Android and iOS: pages, widgets, the detail sheet and
in-place editing. Structure, persistence and code ownership are in
[`docs/DASHBOARD_ARCHITECTURE.md`](docs/DASHBOARD_ARCHITECTURE.md).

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

- **State is shown by fill:** an active device is a filled tile in its kind's colour
  (amber light, sage switch, blue fan and blind, terracotta heating, teal reading), and an
  inactive one is a quiet surface. Each state label appears once; a visible level control
  carries the percentage, so the state line drops it.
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

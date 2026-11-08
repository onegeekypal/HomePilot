# Dashboard inspector UX plan

Status: discussion draft. This document specifies a proposed inspector, not shipped behavior.
Scope: iOS Dashboard Studio, explored in `prototypes/dashboard-studio-inspector.html`.
No app implementation changes are authorized by this plan.

## How to use this document

Each block has an ordered inspector outline. Each control records:

- **Question:** the decision the user is making.
- **Control:** its label, options, and interaction.
- **Visibility:** when it appears and what it affects.
- **Status:** existing capability, approved UX direction, or open proposal.
- **Default and reset:** where the initial value comes from and what resetting restores.

For detailed controls, use this contract rather than adding disconnected setting lists:

| Control | User question | Default | Visible when | Affects | Reset target | Status |
|---|---|---|---|---|---|---|
| Example | What result do I want? | Named source or verified value | Capability condition | Exact scope | Named source | Existing / approved / open |

Keep implementation facts separate from proposed labels. Update this document when a decision is approved; do not treat an open proposal as permission to change persistence or capabilities.

## Decisions already approved

- Keep dashboard structure and inspector as two panes. No live canvas.
- Use one user-facing **Section** type. Arrangement belongs in its settings.
- Responsive controls sit directly in screen-size rows as dropdowns.
- **Follow Phone** and **Follow Small Tablet** are dropdown options, not separate actions.
- Changes update the draft immediately. No separate arrangement card or “Done arranging” button.
- Show effective arrangement diagrams and explain the scope of a change.
- Keep header controls beside title/subtitle in Content. Reserve More for preview and supported block actions.
- Distinguish **Collapse this block** from **Allow individual rooms to collapse**.

## Capability matrix

| Block | Content ownership | Main layout decision | Limits / special behavior |
|---|---|---|---|
| Heading | Text | Heading size | No cards, child blocks, or collapse |
| Card Grid | Manually selected cards | Cards per row by screen size | Capacity 1–9; Small card height; wrapping only |
| Card Collection | Manually selected cards | Wrap or scroll; cards per row | Card height; visible rows 1–3 |
| Feature Card | One manually selected card | Card height | Capacity one; no responsive arrangement control |
| Section | Manually selected child blocks | Stack, wrap, or horizontal scroll | No direct cards; optional collapse |
| Room | Generated devices from one room | Device presentation and arrangement | Requires a room; entity overrides |
| Rooms | Generated rooms | Summary vs Expanded; room arrangement | Expanded adds device arrangement and per-room overrides |
| Lights | Generated light entities | Device arrangement; grouping by room | Lights only; optional All Off |

All types currently support header status/action items, up to five. Dynamic block settings live in their dedicated editor; generated content is not a manually editable card list.

## Shared inspector structure — proposed

**Header:** selected block name, type, and a one-sentence capability explanation.

**Content:** what belongs in the block, plus a Header group containing title/subtitle and optional header controls. Dynamic blocks show source and generated-content customization instead of Add Card.

**Layout:** only supported arrangement/presentation controls. Use different labels for cards, child blocks, devices, and rooms.

**More:** preview and supported block actions only. Header controls are not hidden here. **Collapse this block** belongs under Layout → Behavior; disable it with a nearby required-title explanation if the title is blank.

Open: confirm Content / Layout / More as the permanent grouping. These are prototype navigation labels, not the current app's section structure.

### Capability gates

- Hide controls that never apply to the selected type. Do not show a disabled Add Card on a Heading or Section.
- Disable temporarily unavailable actions and explain how to enable them: full capacity, missing source, missing title, or saving.
- Feature Card with content: show Edit / Move / Remove, not Add another or Reorder.
- Generated content: Hide means a dashboard display preference, not deletion from Home Assistant. Source discovery owns membership.
- Dynamic blocks use their dedicated configuration route. Do not present generic outer collection layout controls as generated-device settings.
- Duplicate/remove visibility follows supported selection actions; nesting alone must not be assumed to grant an action.

## Responsive row contract

Existing manual-block capability: Phone settings are the base; Small Tablet inherits Phone, and Large Tablet inherits the resolved Small Tablet settings. Overrides can exist separately for flow and items-across.

Proposed UI:

| Row | Dropdown options | Helper |
|---|---|---|
| Phone | Supported explicit arrangements | Starting layout |
| Small Tablet | Follow Phone + supported arrangements | Show effective arrangement when following |
| Large Tablet | Follow Small Tablet + supported arrangements | Show effective arrangement when following |

- Card Grid: “1 card per row,” “2 cards per row,” etc.
- Card Collection: wrapping counts, horizontally visible counts, or “Scroll vertically.”
- Section: “One block per row,” wrapping counts, or horizontally visible counts.
- Show counts only for arrangements that use them.
- Limits: Phone 2 across; Small Tablet 4; Large Tablet 6 for manual responsive settings.
- A diagram illustrates arrangement, not real device state or a live dashboard.
- Explain which downstream sizes follow the changed setting. Do not claim an edit affects only the selected size if larger sizes follow it.
- Card membership and order remain shared across sizes.
- Invalid nested horizontal scrolling must be prevented with a specific reason.
- Window width—not device model—selects the size class. Explain rotation and split-screen; exact thresholds need implementation evidence before inclusion.

### Follow, explicit choices, and mixed overrides

These interactions are the proposed contract; the current HTML prototype does not yet implement mixed overrides.

| Choice / state | Meaning | Required feedback |
|---|---|---|
| Follow Phone / Follow Small Tablet | Clear both arrangement and count overrides at this size; follow future changes from that source | Show the resolved arrangement and source |
| Explicit arrangement, e.g. 2 cards per row | Set both arrangement and applicable count at this size | “Separate settings for this size,” even if the result matches the source |
| Existing mixed override | Preserve independently inherited and explicit properties on opening | E.g. “Arrangement follows Phone; column count is set here” |
| No selection made | Inspect only | Never canonicalize or replace partial overrides merely by opening the inspector |

For mixed overrides, show a selected “Current settings” dropdown option with the effective result. Its helper names each property's source. Choosing an explicit combined option intentionally replaces the mixed state; explain “This sets arrangement and count here” before the choice. Choosing Follow clears both overrides, not just the count.

Changing Phone can affect following tablets. Changing Small Tablet can affect a following Large Tablet. Partial followers require property-specific scope feedback; do not claim an entire larger layout changes when only one property follows.

Open: exact wording and presentation of “Current settings” need a prototype pass. Do not change saved override semantics to simplify the UI.

## Heading

Capability explanation: “A text heading. It does not contain cards or blocks.”

1. **Content → Heading text:** title and subtitle. Both exist today; preserve subtitle.
2. **Layout → Heading size:** Small / Medium / Large. Existing capability.
3. **Content → Header controls:** optional statuses/buttons placed beside the heading text. Explain that two stay inline and additional items appear in More on the dashboard header.
4. **More → Preview and block actions:** only actions supported for the selection.

Do not show card management, screen arrangements, or collapse.

## Card Grid

Capability explanation: “A fixed-capacity group of cards, arranged in rows.”

1. **Content → Cards:** add, edit, reorder, move, remove.
2. **Content → Capacity:** 1–9 cards. Existing setting; placement here is proposed because it limits membership.
3. **Content → Header:** title and subtitle.
4. **Layout → Cards per row:** inline screen-size dropdowns; wrapping only.
5. **Layout → Card height:** read-only “Small.” Do not imply it is editable.
6. **Layout → Behavior:** optional collapse; requires a title.
7. **Content → Header controls; More → Preview / block actions.**

States: empty, capacity reached, and existing cards exceeding capacity. Never remove overflowing cards silently; explain how to move/remove cards or increase capacity before saving.

## Card Collection

Capability explanation: “A flexible collection of cards that can wrap or scroll.”

1. **Content → Cards:** add, edit, reorder, move, remove.
2. **Content → Header:** title and subtitle.
3. **Layout → Arrangement by screen size:** inline dropdowns for wrap, horizontal scroll, or vertical scroll.
4. **Layout → Card height:** Small / Medium / Large; explain effect on card space, not internal height-lattice terminology.
5. **Layout → Visible rows:** 1–3. Existing setting. Explain its actual runtime effect before deciding whether to hide it for some flows.
6. **Layout → Behavior:** optional collapse; requires a title.
7. **Content → Header controls; More → Preview / block actions.**

Do not offer Section's Stack flow; it is not an allowed collection flow in the current responsive inspector.

## Feature Card

Capability explanation: “One card with more space for its content.”

1. **Content → Card:** add when empty; edit/move/remove when present. Do not offer adding a second card.
2. **Content → Header:** title and subtitle.
3. **Layout → Card height:** Small / Medium / Large.
4. **Layout → Behavior:** optional collapse; requires a title.
5. **Content → Header controls; More → Preview / block actions.**

No card reorder or breakpoint arrangement controls.

## Section

Capability explanation: “A group of child blocks. Add cards inside those blocks.”

1. **Content → Child blocks:** list children, select a child, add child block, and arrange order using supported actions.
2. **Content → Header:** title and subtitle.
3. **Layout → Child block arrangement:** inline screen-size dropdowns for one below another, wrapping side by side, or horizontal scroll.
4. **Layout → Behavior:** optional collapse; requires a title.
5. **Content → Header controls; More → Preview / block actions.**

Approved UX direction: one Section label. Existing stored Vertical/Horizontal/Collapsible/legacy types must not be rewritten solely for this naming change.

States: empty section, child capacity reached where applicable, invalid nesting/scroll combinations. Add Child Block belongs here, not Add Card.

## Room — generated content

Capability explanation: “Devices discovered from one Home Assistant room.”

Keep the Room type name, but repeat “Devices from one selected room” at creation and selection. Do not rely on the singular/plural distinction alone.

1. **Content → Room source:** required room selector.
2. **Content → Devices:** favorite, hide, order, and individual card-variant overrides through existing generated-content customization.
3. **Layout → Device arrangement:** Grid / Horizontal Scroll / List. Existing dynamic layout settings, not the manual collection breakpoint settings.
4. **Layout → Device detail:** proposed label for presentation; Compact / Standard / Detailed / Categories remain existing values pending outcome-label review.
5. **Layout → Advanced device appearance:** proposed secondary disclosure for Automatic / Compact / Control / Detailed card-style defaults. Do not place this at equal prominence with Device detail.
6. **Content → Header controls; More → Preview / supported block actions.**

Do not expose room-level collapse or editable generated child blocks. Generic outer Appearance/Screen Layouts should not stand in for generated-content layout.

## Rooms — generated content

Capability explanation: “Discovered rooms, shown as summaries or expanded controls.”

At creation and selection, add “A collection of discovered rooms.” Avoid calling it All Rooms, since hidden rooms may be excluded from display.

1. **Content → Rooms:** hide/reorder rooms; show that membership is discovered.
2. **Layout → Show rooms as:** Summary / Expanded. This is the first decision because it determines the remaining options.
3. **Layout → Room arrangement:** Grid / Horizontal Scroll / List.
4. **When supported → Room composition:** Ledger / Panels / Device grid. Explain the composition, not membership or device detail.
5. **When Expanded → Devices inside rooms:** device arrangement, Device detail (Compact / Standard / Detailed / Categories), and Allow individual rooms to collapse.
6. **Advanced device appearance:** secondary disclosure for existing card-style defaults. Verify which rendered items it affects in Summary versus Expanded before finalizing its helper.
7. **Customize individual rooms:** secondary disclosure for room-specific composition, device arrangement, device detail, card appearance, and supported collapse overrides. Reset label: “Use this block's defaults.”
8. **Content → Header controls; More → Preview / supported block actions.**

Keep **room arrangement** separate from **device arrangement inside each room**. Do not permit horizontal-scrolling devices nested inside horizontal-scrolling rooms.

Design choices Ledger / Panels / Device grid belong to composition, not membership, size, or scrolling behavior. Offer them only in presentations where they affect rendering; that applicability needs verification before implementation.

### Defaults and override scope

- “Defaults for this Rooms block” means this definition, not the whole dashboard or app.
- Per-room overrides apply only to the named room inside this block. Identify the room and block in the editor context.
- “Use this block's defaults” clears the room-specific overrides covered by that action; show the affected settings before reset.
- Individual-device variant overrides remain a separate scope. Do not clear them when resetting only room composition or arrangement.
- Existing persisted precedence must be verified for presentation, card style, and per-device variants before writing a final precedence rule. Do not invent one from their UI order.

| Control | Default | Visible when | Affects | Reset target | Status |
|---|---|---|---|---|---|
| Show rooms as | Saved block presentation | Rooms | This block | No implicit reset | Existing; labels proposed |
| Room composition | Saved block design | Rendering supports composition | Rooms following this block's design | Block default for per-room edits | Existing capability; applicability open |
| Devices inside rooms | Saved block settings | Expanded controls | Rooms without corresponding overrides | This block's defaults for per-room edits | Existing capability |
| Allow individual rooms to collapse | Saved block setting | Expanded controls | Following rooms in this block | This block's default for per-room edits | Existing; label approved |
| Collapse this block | Saved outer-block setting | Non-heading, with title | Entire outer block | Separate from room collapse | Existing; label approved |

## Lights — generated content

Capability explanation: “Light controls discovered from Home Assistant.”

1. **Content → Lights:** favorite, hide, order, individual card-variant overrides.
2. **Content → Group lights by room:** existing option; explain that grouping changes organization, not membership.
3. **Layout → Device arrangement:** Grid / Horizontal Scroll / List.
4. **Layout → Device detail:** Compact / Standard / Detailed / Categories.
5. **Layout → Advanced device appearance:** Automatic / Compact / Control / Detailed.
6. **Behavior → Allow All Off:** existing option; distinguish a live device command from an editor action.
7. **Content → Header controls; More → Preview / supported block actions.**

Current category source supports lights only. Do not offer other device domains or room-collapse controls.

## Appearance vocabulary and disclosure

| Proposed label | Existing concept | User question | Placement |
|---|---|---|---|
| Device detail | Device / room-content presentation | How much device information should this show? | Main Layout settings |
| Device arrangement | Device layout | How are devices arranged or scrolled? | Main Layout settings |
| Room composition | Room design | How is each room visually grouped? | Supported room presentations |
| Advanced device appearance | Card presentation / variant default | Which card face should devices use by default? | Secondary disclosure |

Labels do not establish new rendering behavior. Before implementing helper examples, compare supported combinations and confirm what each changes. In particular, Categories is an organizational choice, not simply a higher level of detail: explain it as grouping by device category or split it from the detail selector if the existing contract permits that without changing saved meaning.

Never reset membership, order, favorites, hidden entities, saved card variants, or card size when switching composition. Per-room and per-device customization remain exceptions to the named block default, not separate unexplained systems.

## Shared states and safeguards

- No source selected: explain the required room choice.
- Discovery/loading/error/empty results: separate states; use actual source and recovery actions.
- Inherited setting: show effective value and where it comes from.
- Custom setting: reset through Follow option; explain downstream effects.
- Capacity reached: disable Add with explanation, not a dead button.
- Collapsible without title: show required title near the control.
- Generated content: never imply that membership is manually added/deleted.
- Saving: prevent conflicting edits; keep current draft and show failures.
- Preview/editing: never issue live device commands.
- Destructive actions: explain descendants affected and retain existing confirmation/undo behavior.

### Preservation and reset contract

| Action | Preserve | Change / clear | Safeguard |
|---|---|---|---|
| Open inspector | All saved settings, including partial overrides | Nothing | No write merely from inspection |
| Choose Follow | Content, ordering, unrelated sizes | Both responsive overrides at selected size | Explain source and downstream effect |
| Choose explicit responsive layout | Content and unrelated settings | Selected size's arrangement and count | Explain transition from mixed overrides |
| Change room composition | Membership, order, favorites, hidden devices, size, variants | Composition only | No coupled resets |
| Reset per-room defaults | Unrelated rooms and independent device overrides | Clearly enumerated room overrides | Show target block and affected settings |
| Change generated source | Do not assume old overrides still apply | Existing source-switch behavior may clear overrides | Verify exact behavior and explain losses before switching |
| Remove block | Unrelated blocks | Block and affected descendants | Existing confirmation and undo behavior |

### Accessibility acceptance criteria

- Native dropdowns, or equivalent accessible controls, support keyboard selection and visible focus.
- Accessible name includes scope: “Small Tablet card arrangement,” not only “Layout.”
- Follow state, effective result, and mixed inheritance are available as text, not diagram/color alone.
- Keep focus on the changed control after draft updates. Do not rebuild a focused text field on every keystroke.
- Announce save/discovery failures and relevant state changes without moving focus unexpectedly.
- Inline errors name the unsupported combination and an available correction.
- Hide irrelevant controls from both visual and accessibility navigation.
- Preserve reading order, text scaling, and usable touch targets in compact-width inspector sheets.
- Advanced disclosures identify expanded state and retain sensible focus when closed.

## Next decisions

1. Prototype mixed responsive states using the preservation/reset contract above; confirm wording before app implementation.
2. Verify appearance combinations and write concrete outcome examples for Device detail, Room composition, and Advanced device appearance.
3. Confirm room/rooms/lights grouping and the route into their dedicated editor.
4. Verify per-room/per-device precedence and source-switch reset behavior; document existing semantics explicitly.
5. Verify Visible Rows behavior, room-design applicability, and exact size-class thresholds before writing definitive help text.

## Evidence

- `HomePilotiOS/HomePilotiOS/Dashboard/Studio/Inspector/DashboardStudioInspectorView.swift`
- `HomePilotiOS/HomePilotiOS/Dashboard/Studio/Inspector/DashboardResponsiveLayoutInspector.swift`
- `HomePilotiOS/HomePilotiOS/Dashboard/Studio/Inspector/DashboardDynamicBlockEditorSheet.swift`
- `HomePilotiOS/HomePilotiOS/Dashboard/Studio/Inspector/DashboardDynamicLayoutControls.swift`
- `HomePilotiOS/HomePilotiOS/Dashboard/Studio/Inspector/CreateDashboardBlockSheet.swift`
- `shared/src/commonMain/kotlin/pl/onegeekypal/homepilot/dashboard/DashboardModels.kt`
- `shared/src/commonMain/kotlin/pl/onegeekypal/homepilot/dashboard/DashboardDynamicBlocks.kt`
- `shared/src/commonMain/kotlin/pl/onegeekypal/homepilot/dashboard/DashboardRepository.kt`

Source-based planning only. No runtime, visual, test, or build verification accompanies this draft.

## Implementation handoff

Production inspector changes now exist in iOS SwiftUI and Android Compose. The HTML prototype remains a separate exploration artifact; it is not the source of truth for native capabilities.

- Manual responsive settings use inline screen-size menus with Follow choices, effective outcomes, mixed-override descriptions, and failure feedback.
- Block-type explanations and gates distinguish headings, manual card containers, sections, and generated Room/Rooms/Lights content.
- Header controls sit with title/subtitle configuration. Dynamic appearance controls use the vocabulary and disclosure rules above.
- Inspector changes retain internal section enums and shared mutation signatures. Room display modes extend the persisted contract as described below.
- Shared header mutation signatures remain unchanged, but rejected draft updates now propagate errors to the editors instead of returning as apparent success.
- iOS generated-source changes confirm the loss of existing overrides, including a change between two individual rooms.
- Existing iOS Room/Rooms/Lights blocks now expose their full generated-content configuration inside the inspector, without a Customize sheet. Creation still uses the dedicated Add/Cancel sheet and shares the extracted controls.
- Inline iOS updates remain dashboard-draft mutations. Studio retains pending edits across inspector selection changes, blocks Done/Undo while updates are pending, and offers retry after rejection. Outer Done remains the persistence boundary.

Historical verification limit: initial native checks were blocked because only JDK 27 was installed while the repository required JDK 23. After upgrading the wrapper to Gradle 9.8.1, Android debug assembly and the iOS simulator compiler build passed on JDK 27. Android source/target compatibility and `JvmTarget` remain JVM 23.

Pre-merge follow-up: shared host tests ran with configuration caching disabled after cache errors; 119 of 120 passed, including the new room-display tests. `DashboardCardCompositionTest.composerSeparatesSourcesCapabilitiesArchetypesAndPresentations` still fails. Shared ktlint and Android `lintDebug` passed; Android ktlint reports formatting violations in `DashboardRoomGalleryActivity.kt`. Android unit-test sources were absent. The root test suite was not run because it includes simulator execution. App launches, simulator/emulator interaction, screenshots, and visual verification remain unperformed.

## Room display modes

Following comparison of Home Assistant area cards, Apple Home room sections, Google Home favorites, Homey dashboards, and Bubble Card detail panels, room collections offer three displays:

- **Summary:** room identity and available temperature, active-light count, and one important alert. Opening the room provides full device details.
- **Controls:** the summary plus up to four actionable device cards. Eligible favorites appear first, followed by stable device order. Rooms with fewer controls show fewer; status-only card variants are not replaced or silently operated.
- **Expanded:** curated devices grouped in fixed Lights, Climate, Covers, and Other sections. Existing device-detail choices, per-room overrides, hidden devices, and card variants still determine content.

New room collections default to one column below 600 points, two below 840, and three at wider window sizes. Existing stored arrangements are preserved. Choosing a different arrangement remains a user override.

Unknown or unavailable light states never become zero lights on. Temperature is omitted when unavailable; safety alerts come only from available, active smoke, gas, moisture, or safety sensors. Room navigation and device commands have separate targets. Editing and previews never issue device commands.

The new `RoomControls` enum value is stored under schema 17. Schema-16 documents continue through the existing migration path without overwriting their layout choices. Photos and floor plans are not part of this implementation.

Research references:

- https://www.home-assistant.io/dashboards/area/
- https://www.apple.com/home-app/
- https://support.google.com/googlehome/answer/7071794?hl=en
- https://homey.app/en-us/news/introducing-homey-dashboards/
- https://github.com/Clooos/Bubble-Card#pop-up

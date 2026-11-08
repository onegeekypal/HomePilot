# Dashboard room designs

## Delivered behavior

Android and iOS expose **Ledger**, **Panels**, and **Device grid** when creating a
Room or Rooms block and when customizing an existing block. Category blocks do not
expose the room design picker.

- Base Ledger composition uses unframed room content and device separators.
- Base Panels composition uses one grouped surface per room, with transparent device surfaces.
- Device grid uses flat, individually framed device surfaces. The selected layout,
  not the design name, controls whether devices appear in a list, grid, or strip.

Summary and Expanded controls remain independent of design. Per-room overrides
inherit the block design until changed; reset restores inheritance. Room Details
respects the resolved design, including per-room overrides.

Schema 16 stores design intent without persisting generated children. Older blocks
without a design retain Panels; newly created blocks start with Ledger. Changing
design preserves room/device layouts, card sizes and variants, favorites, hidden
choices, ordering, and collapse preferences. Membership discovery and command
dispatch remain shared production behavior.

The finishing pass uses readable Android secondary text roles, removes duplicated
sensor readings, replaces repeated empty-room labels with guidance, reduces the
iOS empty-room footprint, and removes decorative iOS identity icon badges.
Navigation and unrelated app screens are unchanged.

## iOS room geometry

- Generated device collections fill the room's available content width. Their
  configured columns divide that width with the dashboard's 12-point card gap;
  there is no separate 400-point-per-column or 812-point collection cap.
- Summary cards use content-sized rows rather than the 112-point device-card
  lattice. Grid and horizontal-strip items align at the top. Summary buttons keep
  a minimum 44-point hit height and grow for accessibility text sizes.
- Dashboard gutters remain 16 points horizontally. Panels retain their deliberate
  16-point internal inset; Ledger and Device grid do not add a room-level inset.
  Device groups remain 16 points apart, with 8 points between group titles and cards.
- The device-card height lattice, configured arrangements, room overrides,
  membership, and command behavior remain unchanged.
- Generated layout menus edit Phone, Small Tablet, and Large Tablet independently.
  Follow actions can restore an entire breakpoint or only its arrangement or
  column inheritance, preserving other responsive choices. Per-room device layouts
  can follow block defaults without resetting composition or card overrides.
  List arrangements use one column, including breakpoints inheriting a List flow.
- Dynamic blocks do not expose the unused outer Card Collection Screen Layouts.
  Manual collections expose "Rows visible before scrolling" only when a resolved
  breakpoint uses vertical scrolling; it controls viewport height, not card width.

### iOS generated room entity cards

Generated room entities and Room Details render individual filled, outlined cards rather than
Ledger's entity dividers or Panels' transparent entity rows. Room-level grouping and
header separators still follow the saved composition; no stored design is rewritten.

Card heights use logical rows with the existing 12-point gap:

- Small: 112 points, one row.
- Medium: 236 points, two rows including the intervening gap.
- Large: 360 points, three rows including both intervening gaps.

Compact, Control, and Detailed appearances select Small, Medium, and Large respectively.
Automatic uses the shared presentation policy for the selected entity variant:
supporting controls select Large; variant controls select Medium; otherwise Small.
Mixed-height room grids pack these row spans without overlap and preserve source order.
Manual containers retain their saved size and existing uniform-grid behavior.
Android rendering is unchanged by this iOS-specific override.

The iOS entity-card pass compiled successfully with the `xcodebuild` command below;
`git diff --check` passed. Tests, lint, and runtime visual checks were not run for
this pass. The reported `StateViewModel` diagnostic did not reproduce in compilation.

## Room-alignment verification commands

Both native builds passed on 2026-10-11, as did `git diff --check`.
`:shared:compileKotlinMetadata` was skipped; that task did not independently verify
metadata compilation. Native builds verify their platform compilation paths.

```bash
GRADLE_USER_HOME=/private/tmp/homepilot-gradle \
JAVA_HOME="$(/usr/libexec/java_home -v 27)" \
./gradlew :shared:compileKotlinMetadata :HomePilotAndroid:assembleDebug --no-daemon

DEVELOPER_DIR=/Applications/Xcode.app/Contents/Developer \
GRADLE_USER_HOME=/private/tmp/homepilot-gradle \
JAVA_HOME="$(/usr/libexec/java_home -v 27)" \
xcodebuild -quiet -project HomePilotiOS/HomePilotiOS.xcodeproj \
  -scheme HomePilotiOS -configuration Debug \
  -destination 'platform=iOS Simulator,id=EBB2EA15-9287-4C5E-83E3-D5B2AFB46A05' \
  -derivedDataPath /private/tmp/homepilot-room-alignment \
  build CODE_SIGNING_ALLOWED=NO

git diff --check
```

`DashboardDynamicResponsiveLayoutTest.kt` adds regression coverage for breakpoint
edits, partial inheritance, List column validity, per-room reset scopes, and
serialization. These tests have not been executed during this alignment pass.
No app launches, screenshots, or runtime visual checks were performed.

## Verification for the earlier room-design pass (2026-10-10)

Both commands below passed on 2026-10-10. They compile/build only; they do not run
tests or launch devices.

```bash
GRADLE_USER_HOME=/private/tmp/homepilot-gradle \
JAVA_HOME="$(/usr/libexec/java_home -v 27)" \
./gradlew :HomePilotAndroid:assembleDebug --no-daemon

DEVELOPER_DIR=/Applications/Xcode.app/Contents/Developer \
GRADLE_USER_HOME=/private/tmp/homepilot-gradle \
JAVA_HOME="$(/usr/libexec/java_home -v 27)" \
xcodebuild -quiet -project HomePilotiOS/HomePilotiOS.xcodeproj \
  -scheme HomePilotiOS -configuration Debug \
  -destination 'platform=iOS Simulator,id=EBB2EA15-9287-4C5E-83E3-D5B2AFB46A05' \
  -derivedDataPath /private/tmp/homepilot-room-design \
  build CODE_SIGNING_ALLOWED=NO

git diff --check
git check-ignore .impeccable/mocks/decision/dashboard-options.json
```

`git diff --check` passed; `git check-ignore` confirmed the concept directory is
ignored. Shared native compilation and framework linking also passed earlier in
the implementation. The initial framework link needed an explicit `DEVELOPER_DIR`.
Fixture build errors involving a breakpoint parameter and an Android theme import
were corrected before the successful final builds.

Earlier runtime inspection covered populated phone fixtures, not complete tablet,
accessibility, or live Home Assistant behavior. The final finishing changes have
not received a new runtime visual check. Tests and code lint were not run.
Runtime launches, screenshots, device resizing, and visual automation require the
user's explicit permission; none were performed during the final finishing pass.

## Optional fixtures

Read-only production-composer fixtures remain available for a future explicitly
requested visual check. Android's launcher is included only in the debug source
set. iOS's fixture entry point is guarded by `DEBUG`. Neither fixture restores a
Home Assistant session or enables live device commands. `.impeccable/` contains
local concept artifacts only and is excluded from Git.

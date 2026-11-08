# Dashboard card composition

## Scope

Dashboard card faces use one interaction language across manual collections and
dynamic room blocks on Android and iOS. Existing card sizes, selected variants,
room layouts, entity discovery, persistence, and device capabilities remain intact.

## Composition and interaction

- Small cards place device identity, current state, and a supported primary action
  together. Read-only cards show meaningful values instead of a fake power button.
- Medium cards expose the selected supported control below the identity area.
- Large cards prioritize useful values and existing richer controls or composite
  content rather than magnifying the Small composition.
- Power, cover, and lock commands have explicit controls. Card background taps do
  not issue device commands. Details remains separate from the primary action.
- The shared presentation policy places Small primary actions inline. Medium and
  Large cover cards retain their existing dedicated cover controls.
- Unlock confirmation, pending-command gates, editing/preview gates, and offline
  safety remain required. The displayed state represents the confirmed device
  state, not an invented success response.

## Review criteria

Inspect light Off/On, brightness, sensors, climate, locks, unavailable, pending,
failed, and composite cards in the production renderers. Verify narrow and tablet
widths, dark/light appearance, and accessible text sizes. States must remain
readable, supported controls discoverable, and interactive targets at least 44
native layout units. No device service calls or HA configuration changes are
needed for populated visual fixtures.

## Tests

Shared policy regression tests cover inline primary actions and preserved unlock
confirmation, plus capability-gated cover actions. Tests are not run unless
explicitly requested by the user.

## Populated visual fixtures

In an iOS Debug build, launch with `--dashboard-card-gallery` to show production
card renderers backed by local fixtures. Optional arguments:

- `-small-cards` or `-large-cards` (Medium is the default).
- `-dark-cards` for dark appearance.
- `-accessible-cards` for accessibility text size.
- `-waiting-cards` or `-failed-cards` for command feedback.
- `-secondary-cards` to start later in the fixture collection.

The mock ViewModel skips HA session restoration; fixtures do not connect to HA
or issue live device commands. Android includes a read-only Compose card gallery
preview. Release builds do not expose the iOS gallery launch override.

## Build commands

Run Gradle builds with JDK 27 and the temporary Gradle home. Android output remains targeted to JVM 23:

```bash
DEVELOPER_DIR=/Applications/Xcode.app/Contents/Developer \
GRADLE_USER_HOME=/private/tmp/homepilot-gradle \
JAVA_HOME="$(/usr/libexec/java_home -v 27)" \
./gradlew :shared:compileKotlinIosSimulatorArm64 :shared:linkDebugFrameworkIosSimulatorArm64 --no-daemon

GRADLE_USER_HOME=/private/tmp/homepilot-gradle \
JAVA_HOME="$(/usr/libexec/java_home -v 27)" \
./gradlew :HomePilotAndroid:assembleDebug --no-daemon

DEVELOPER_DIR=/Applications/Xcode.app/Contents/Developer \
GRADLE_USER_HOME=/private/tmp/homepilot-gradle \
JAVA_HOME="$(/usr/libexec/java_home -v 27)" \
xcodebuild -quiet -project HomePilotiOS/HomePilotiOS.xcodeproj \
  -scheme HomePilotiOS -configuration Debug \
  -destination 'platform=iOS Simulator,id=EBB2EA15-9287-4C5E-83E3-D5B2AFB46A05' \
  -derivedDataPath /private/tmp/homepilot-card-redesign \
  build CODE_SIGNING_ALLOWED=NO
```

## Verification results

Shared native compilation/framework linking, Android debug assemble, and the
iOS simulator build passed. The initial Swift build failed because Kotlin exports
`Inline` as `inline_`; the call site was corrected. A subsequent build timed out
and completed when rerun with a longer timeout. No environment blocker remains.

Production iOS fixture screenshots were inspected in one initial batch and one
confirmation batch: phone Small cards in light appearance, tablet Medium cards in
dark appearance, and tablet Large cards with accessibility text and pending
feedback. Small name truncation was addressed with two-line identity text and a
separate compact primary action. These captures do not verify every family or
state, and no Android emulator visual pass or live HA interaction was performed.

`git diff --check` passed. Tests and lint were not run. Simulators started for this
inspection were shut down afterward. HA settings and credentials were unchanged.

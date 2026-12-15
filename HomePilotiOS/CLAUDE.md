# iOS (SwiftUI)

- Deployment target iOS 27.0. Swift language mode **5** is intentional for the KMP bridge; don't migrate to Swift 6 unless asked.
- Features are grouped by folder: `Agenda/`, `Dashboard/` (`Pages/`, `Widgets/`, `Editing/`, `Canvas/` controls), `Discovery/`, `Profile/`, `Registries/`, `Shared/`, `Previews/`.
- Shared ViewModels are observed through `Extensions/KMPObservableViewModel.swift`. Previews use the shared `Mock*ViewModel` classes.
- The signing team comes from the git-ignored `Signing.local.xcconfig`; never commit a `DEVELOPMENT_TEAM`.
- Apple-only services (`Agenda/AppleCalendarService.swift`, `Discovery/HomeAssistantBonjourBrowser.swift`, `Discovery/NativeAuthorizationSession.swift`) stay here.
- Colours, type, radii and spacing come from the theme tokens in `DESIGN.md` (design system), not raw `Color(red:)` or `.rgb(0x…)` values: colours are the `hp…` sets in `Colors.xcassets`, roles, type, spacing and radii are in `Theme/`, and `scripts/check-ios-colors.sh` guards this. System text styles stay for type (Dynamic Type).
- OAuth values (`HP_OAUTH_*`) and Personal Team signing come from the git-ignored `PersonalTeam.local.xcconfig`. Don't read or edit it, and don't hard-code those values (`OAUTH_DEPLOYMENT.md`).

## New Swift files must be registered in `project.pbxproj`

The project uses explicit groups, so a file on disk is **not** compiled until it is added to `HomePilotiOS/HomePilotiOS.xcodeproj/project.pbxproj`. For each new file:

1. Add a `PBXFileReference` (`path = Name.swift; sourceTree = "<group>";`).
2. Add a `PBXBuildFile` pointing at that file reference.
3. Add the file reference to the right `PBXGroup`'s `children` (create and attach a folder group if needed).
4. Add the build file to the target's `PBXSourcesBuildPhase` (the app target, or `HomePilotiOSUITests` for UI tests).

Pick unused 24-character hex IDs, copy the formatting of a neighbouring entry, and check all four links. Renames and deletes need the same edits.

## Building (only when the user asks)

```bash
DEVELOPER_DIR=/Applications/Xcode.app/Contents/Developer \
xcodebuild -quiet -project HomePilotiOS/HomePilotiOS.xcodeproj -scheme HomePilotiOS \
  -configuration Debug -sdk iphonesimulator -destination 'generic/platform=iOS Simulator' \
  ARCHS=arm64 -derivedDataPath build/ios-derived build CODE_SIGNING_ALLOWED=NO
```

This is the same compile check as CI's "Xcode Lint". It builds the `shared` framework through the scheme's Gradle step first, so it also catches shared API breaks. To run the app, use `/ios-run`.

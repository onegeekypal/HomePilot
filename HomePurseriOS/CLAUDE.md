# iOS (SwiftUI)

- Deployment target iOS 27.0. Swift language mode **5** is intentional for the KMP bridge; don't migrate to Swift 6 unless asked.
- Features are grouped by folder: `Agenda/`, `Dashboard/` (`Pages/`, `Widgets/`, `Editing/`, `Canvas/` controls), `Discovery/`, `Profile/`, `Registries/`, `Shared/`, `Previews/`.
- Shared ViewModels are observed through `Extensions/KMPObservableViewModel.swift`. Previews use the shared `Mock*ViewModel` classes.
- Apple-only services (`Agenda/AppleCalendarService.swift`, `Discovery/HomeAssistantBonjourBrowser.swift`, `Discovery/NativeAuthorizationSession.swift`) stay here.
- Colours, type, radii and spacing come from the theme tokens in `DESIGN.md` (design system), not raw `Color(red:)` or `.rgb(0x…)` values: colours are the `hp…` sets in `Colors.xcassets`, roles, type, spacing and radii are in `Theme/`, and `scripts/check-ios-colors.sh` guards this. System text styles stay for type (Dynamic Type). `scripts/check-theme-tokens.py` checks the asset catalogue against all four appearances in `DESIGN.md`.
- The signing team, bundle IDs and OAuth values (`HOMEPURSER_OAUTH_*`) come from the git-ignored `Local.xcconfig`; the repo only holds placeholders. Don't read or edit that file, and never commit a real team, bundle ID or domain (`OAUTH_DEPLOYMENT.md`).
- Schemes: `HomePurser Debug` (no Associated Domains, any Apple team), `HomePurser Release` (the full setup, needs a paid team and a domain) and `HomePurser Tests` (UI tests, Debug).

## New Swift files must be registered in `project.pbxproj`

The project uses explicit groups, so a file on disk is **not** compiled until it is added to `HomePurseriOS/HomePurseriOS.xcodeproj/project.pbxproj`. For each new file:

1. Add a `PBXFileReference` (`path = Name.swift; sourceTree = "<group>";`).
2. Add a `PBXBuildFile` pointing at that file reference.
3. Add the file reference to the right `PBXGroup`'s `children` (create and attach a folder group if needed).
4. Add the build file to the target's `PBXSourcesBuildPhase` (the app target, or `HomePurseriOSUITests` for UI tests).

Pick unused 24-character hex IDs, copy the formatting of a neighbouring entry, and check all four links. Renames and deletes need the same edits.

## Building (only when the user asks)

```bash
DEVELOPER_DIR=/Applications/Xcode.app/Contents/Developer \
xcodebuild -quiet -project HomePurseriOS/HomePurseriOS.xcodeproj -scheme "HomePurser Debug" \
  -configuration Debug -sdk iphonesimulator -destination 'generic/platform=iOS Simulator' \
  ARCHS=arm64 -derivedDataPath build/ios-derived build CODE_SIGNING_ALLOWED=NO
```

This is the same compile check as CI's "Xcode Lint". It builds the `shared` framework through the scheme's Gradle step first, so it also catches shared API breaks. To run the app, use `/ios-run`.

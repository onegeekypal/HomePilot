# iOS guidance

Root `AGENTS.md` applies here too. Keep SwiftUI and Apple-only APIs in this module. iOS deployment target is 27.0; Swift language mode 5.0 is intentional for the current KMP bridge. Do not migrate to Swift 6 unless requested.

## Build

Open `HomePilotiOS/HomePilotiOS.xcodeproj` in Xcode to run the app. For a build check, choose an installed arm64 simulator UUID and run from repository root:

```bash
DEVELOPER_DIR=/Applications/Xcode.app/Contents/Developer \
xcodebuild -project HomePilotiOS/HomePilotiOS.xcodeproj \
  -scheme HomePilotiOS -configuration Debug \
  -destination 'platform=iOS Simulator,id=<ARM64_SIMULATOR_UUID>' \
  -derivedDataPath /private/tmp/homepilot-<task> \
   build CODE_SIGNING_ALLOWED=NO
```

Set `DEVELOPER_DIR` for Gradle native tasks too, including `:shared:check` and `:shared:iosSimulatorArm64Test`; otherwise `xcrun` may not find Xcode. The CI compiler-lint build uses `-sdk iphonesimulator -destination 'generic/platform=iOS Simulator' ARCHS=arm64`. Follow `docs/AGENT_CI_VALIDATION.md` for final CI parity; do not duplicate equivalent compiler builds or initiate validation before implementation/source review is complete.

## New Swift files

This Xcode project uses explicit groups, not automatic filesystem synchronization. For each new Swift source, update `HomePilotiOS/HomePilotiOS.xcodeproj/project.pbxproj`:

1. Add a `PBXBuildFile` pointing to a `PBXFileReference`.
2. Add that `PBXFileReference` with its source path.
3. Add the file reference to its `PBXGroup`; create and attach a folder group when needed.
4. Add the build-file ID to the app target's `PBXSourcesBuildPhase`.

Inspect existing entries and choose unused IDs (the project mixes short `AA00XX` and full-length IDs). Verify all four links and the file's path; do not assume copying a file into the folder adds it to the target.

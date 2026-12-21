# Running tests and checks locally

No Home Assistant token or other secret is needed. `local.properties` only needs `sdk.dir` for the Android SDK.
Gradle provisions its own daemon JDK (25) from `gradle/gradle-daemon-jvm.properties`. Set `DEVELOPER_DIR`
(for example `/Applications/Xcode.app/Contents/Developer`) for iOS/native tasks so `xcrun` finds Xcode.

## Commands

| What | Command |
|---|---|
| Shared tests: JVM host + iOS simulator | `./gradlew :shared:check` |
| Shared JVM host tests only (fastest) | `./gradlew :shared:testAndroidHostTest` |
| Shared iOS simulator tests only | `./gradlew :shared:iosSimulatorArm64Test` |
| A single test class | `./gradlew :shared:testAndroidHostTest --tests "pl.onegeekypal.homepilot.discovery.DiscoveryViewModelTest"` |
| Android unit tests | `./gradlew :HomePilotAndroid:testDebugUnitTest` |
| Kotlin style | `./gradlew :shared:ktlintCheck :HomePilotAndroid:ktlintCheck` (auto-fix: `ktlintFormat`) |
| Android Lint | `./gradlew :HomePilotAndroid:lintDebug` |
| iOS compile check | `xcodebuild` command in `HomePilotiOS/CLAUDE.md` |

Android instrumented tests (`HomePilotAndroid/src/androidTest`, needs an emulator:
`./gradlew :HomePilotAndroid:connectedDebugAndroidTest`) and iOS UI tests (`HomePilotiOS/HomePilotiOSUITests`, run from
Xcode) don't run on pull requests. CI runs them weekly and on request.

## CI

Both workflows run on pushes to `main`, on pull requests to `main` (opened, synchronized, reopened) and on
manual dispatch, in a single macOS job each:

- **`lint.yml`**: iOS raw colour check, third-party licence check, ktlint (shared, Android), Android Lint, and the Xcode
  simulator compiler build.
- **`test.yml`**: `:shared:check`, `:HomePilotAndroid:testDebugUnitTest` and `:shared:iosSimulatorArm64Test`, then
  publishes JUnit results. It also runs weekly, and then only runs the Android instrumented and iOS UI tests.

Manual runs have boolean inputs to choose individual stages.

In Claude Code, `/verify` runs the stages that match your changes, and `/verify full` runs everything CI runs.

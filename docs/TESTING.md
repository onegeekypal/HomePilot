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

Pushes and pull requests to `main` run two checks on GitHub-hosted macOS runners.

- **Lint (ktlint + Android + Xcode)** checks iOS raw colours, third-party licences, Kotlin style,
  Android Lint and the Xcode simulator build.
- **validate-and-test** runs `:shared:check`, `:HomePilotAndroid:testDebugUnitTest` and
  `:shared:iosSimulatorArm64Test`.

Both workflows also support manual runs with inputs to choose individual stages. The weekly Tests run
executes only the Android emulator and iOS UI simulator jobs. These jobs can also be selected for a
manual run and are skipped on PRs.

Open the workflow run's **Artifacts** to download any generated reports, including from failed jobs.
`lint-reports` contains ktlint and Android Lint reports. `test-reports` contains Gradle HTML reports
and JUnit XML. The device jobs upload `android-instrumented-test-reports` (HTML and JUnit XML)
and `ios-ui-test-results` (Xcode result bundle). Artifacts are retained for seven days.

In Claude Code, `/verify` runs the stages that match your changes, and `/verify full` runs everything CI runs.

# Backward compatibility removal: validation

Validated 2026-11-11 after implementation/source review and configured formatting.
Local JDK: 27.0.1. Local Xcode: 27.2 (CI selects 27.1). Gradle wrapper: 9.8.1;
wrapper files were not changed by this task.

## Commands and results

Each Gradle command used this environment (no credentials or local.properties needed):

```bash
HOMEPURSER_JAVA_HOME="$(/usr/libexec/java_home -v 27)"
GRADLE_USER_HOME=/private/tmp/homepurser-gradle \
JAVA_HOME="$HOMEPURSER_JAVA_HOME" \
ANDROID_HOME="$HOME/Library/Android/sdk" \
DEVELOPER_DIR=/Applications/Xcode.app/Contents/Developer \
./gradlew <tasks> --no-daemon
```

- Formatter tasks: `:shared:ktlintFormat :HomePurserAndroid:ktlintFormat` — exit 0
  after fixing residual non-autocorrectable test-fixture line lengths. The first
  attempt lacked ANDROID_HOME; setting the installed SDK path resolved setup.
- Lint tasks: `:shared:ktlintCheck :HomePurserAndroid:ktlintCheck :HomePurserAndroid:lintDebug --continue`
  — exit 0. Android report: `HomePurserAndroid/build/reports/lint-results-debug.html`.
- Build tasks: `:shared:compileKotlinMetadata :HomePurserAndroid:assembleDebug --continue`
  — exit 0. Android assembly completed. **The metadata task was SKIPPED by Gradle**;
  this is not evidence of a separate metadata compiler pass. Platform shared
  compilation was exercised by Android/iOS build and test dependencies.
- Test tasks: `:shared:check :HomePurserAndroid:testDebugUnitTest :shared:iosSimulatorArm64Test --continue`
  — exit 0. Android app unit task was **NO-SOURCE**, not a test pass.

Workflow-equivalent iOS compiler/build command, exit 0:

```bash
DEVELOPER_DIR=/Applications/Xcode.app/Contents/Developer \
xcodebuild -quiet \
  -project HomePurseriOS/HomePurseriOS.xcodeproj \
  -scheme HomePurseriOS -configuration Debug -sdk iphonesimulator \
  -destination 'generic/platform=iOS Simulator' \
  -derivedDataPath /private/tmp/homepurser-compat-removal \
  ARCHS=arm64 build CODE_SIGNING_ALLOWED=NO
```

`git diff --check` — exit 0 on the final tree.

## Actual test artifacts

- `shared/build/test-results/testAndroidHostTest/TEST-*.xml`: 32 suites,
  **178 tests, 0 failures, 0 errors, 0 skipped**.
- `shared/build/test-results/iosSimulatorArm64Test/TEST-*.xml`: 32 suites,
  **178 tests, 0 failures, 0 errors, 0 skipped**.
- XML timestamps: 2026-11-11, approximately 13:05 UTC; counts independently checked
  from XML after the validator's run. These are 178 shared cases on each platform,
  not 356 different cases. The smaller suite removes obsolete successful-migration
  tests and adds current-format rejection/preservation, PKCE and isolation checks.

## Limitations

GitHub wrapper-validation, test-result publication, and artifact uploads are CI-only;
they were not reproduced or externally published locally. No CI-green claim is made.
SwiftUI UI tests, signed physical-device callback checks, domain deployment, and live
Home Assistant interoperability were not run. Existing compiler/cache warnings did
not fail builds. The separate pre-merge workflow was not requested or run.

# Explicit pre-merge workflow

Only follow this workflow when the user explicitly invokes `$pre-merge-check` or requests the pre-merge check. This does not prohibit the normal final lint/build/test gate or CI-failure reproduction in `AGENTS.md` and `docs/AGENT_CI_VALIDATION.md`.

Terra owns integration, formatter/autofix, source review and the final report. Delegate non-mutating checks to configured `local-validator` under the global role policy; do not substitute other runners/models or run validation directly if that role is unavailable. Keep one stage checklist and do not duplicate equivalent checks. Never claim success without command evidence or hide a precise environment blocker.

## Tests

Run the root test task; it depends on `:shared:allTests` and `:HomePilotAndroid:test`:

```bash
HOMEPILOT_JAVA_HOME="$(/usr/libexec/java_home -v 27)"
GRADLE_USER_HOME=/private/tmp/homepilot-gradle \
JAVA_HOME="$HOMEPILOT_JAVA_HOME" \
DEVELOPER_DIR=/Applications/Xcode.app/Contents/Developer \
./gradlew test --no-daemon
```

## Lint and compiler checks

Terra applies configured formatter/autofix before handing over reviewed source. The validator runs checks without formatter/autofix modes:

```bash
HOMEPILOT_JAVA_HOME="$(/usr/libexec/java_home -v 27)"
GRADLE_USER_HOME=/private/tmp/homepilot-gradle \
JAVA_HOME="$HOMEPILOT_JAVA_HOME" \
./gradlew :shared:ktlintCheck :HomePilotAndroid:ktlintCheck :HomePilotAndroid:lintDebug --no-daemon
```

Run the iOS compiler build separately (it is not SwiftLint):

```bash
HOMEPILOT_JAVA_HOME="$(/usr/libexec/java_home -v 27)"
GRADLE_USER_HOME=/private/tmp/homepilot-gradle \
JAVA_HOME="$HOMEPILOT_JAVA_HOME" \
DEVELOPER_DIR=/Applications/Xcode.app/Contents/Developer \
xcodebuild -quiet \
  -project HomePilotiOS/HomePilotiOS.xcodeproj \
  -scheme HomePilotiOS -configuration Debug \
  -destination 'generic/platform=iOS Simulator' \
  -derivedDataPath /private/tmp/homepilot-lint \
  ARCHS=arm64 CODE_SIGNING_ALLOWED=NO build
```

SwiftLint and detekt are not configured; do not invent checks for them. Use JDK 27 for the Gradle runtime (wrapper 9.8.1); Android source/target compatibility and `JvmTarget` remain JVM 23. If `/usr/libexec/java_home -v 27` fails, select an installed JDK 27 manually and verify its `bin/java -version` reports version 27. If no JDK 27 is available, report a Java setup blocker before running Gradle. Report wrapper, dependency-download, cache, sandbox, and toolchain failures as environment blockers, not test or lint failures. Do not fall back to `~/.gradle` after lock/permission errors; request network access if downloads are blocked.

Report each command attempted, its exit status, test and lint outcomes separately (pass, fail, or not run), and the shortest decisive failure excerpt for each blocker. Say whether the test task started.

---
name: verify
description: Run lint, builds and tests for the current changes (scoped by changed paths) or the full CI set. Only when the user asks.
disable-model-invocation: true
argument-hint: "[full] [extra notes]"
---

Run validation for HomePurser. The user asked for this explicitly; don't run anything beyond the selected stages.

## 1. Pick the stages

If `$ARGUMENTS` starts with `full`, select every stage below. Otherwise list the changed paths with
`git status --porcelain` plus `git diff --name-only main...HEAD`, and select:

| Changed paths | Stages |
| --- | --- |
| `shared/**` | ktlint-shared, shared-tests, android-build, ios-build |
| `HomePurserAndroid/**` | ktlint-android, android-lint, android-tests |
| `HomePurseriOS/**` | ios-build |
| `gradle/**`, `*.gradle.kts`, `gradle.properties` | every Gradle stage |
| only docs / `.claude/**` / `.github/**` | none: say so and stop |

`shared/**` selects android-build and ios-build because both apps compile against the shared API.

## 2. Commands (run from the repo root)

| Stage | Command |
| --- | --- |
| ktlint-shared | `./gradlew :shared:ktlintCheck` |
| ktlint-android | `./gradlew :HomePurserAndroid:ktlintCheck` |
| android-lint | `./gradlew :HomePurserAndroid:lintDebug` |
| android-build | `./gradlew :HomePurserAndroid:assembleDebug` |
| shared-tests | `./gradlew :shared:check` (JVM host tests + iOS simulator tests) |
| android-tests | `./gradlew :HomePurserAndroid:testDebugUnitTest` |
| ios-build | the `xcodebuild` command in `HomePurseriOS/CLAUDE.md` |

Combine the selected Gradle stages into one `./gradlew <tasks…> --continue` invocation, ordered lint → build → tests. Run `ios-build` after it, unless the Gradle run already shows a shared compile failure. `full` mode equals CI (`.github/workflows/lint.yml` + `test.yml`).

## 3. Delegate

Hand the exact command list to the `validator` subagent so build logs stay out of this conversation. Tell it which stages were selected and why.

## 4. Report

Relay the validator's table: each stage passed, failed (with the first relevant errors and file:line) or not run. Include test counts from `build/test-results/**/*.xml`. Don't fix anything unless the user asks. If something fails because of the environment (missing SDK, simulator, network, corrupted Gradle cache), label it an environment problem, not a code failure.

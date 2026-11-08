# Final CI validation gate

Finish implementation and integrated source/diff review first. Terra owns source changes and formatter/autofix; `local-validator` owns non-mutating validation. No full validation loop per helper or repeated architecture review for formatting fixes.

## Read the workflow, not just the error

The source of truth is `.github/workflows/lint.yml` and `.github/workflows/test.yml`. Re-read them when fixing CI. Inventory every stage and maintain one concise status checklist. A CI lint error requires checking all applicable lint, compiler, build and test stages—not just the reported file. Current stages:

- Shared Kotlin lint: `:shared:ktlintCheck` (all configured source sets).
- Android Kotlin lint: `:HomePilotAndroid:ktlintCheck`.
- Android Lint: `:HomePilotAndroid:lintDebug`.
- Xcode compiler lint: the Debug, generic iOS simulator, arm64 build in `lint.yml` (not SwiftLint).
- Shared tests/checks: `:shared:check` as specified in `test.yml`.
- Android unit tests: `:HomePilotAndroid:testDebugUnitTest`.
- Shared iOS tests: `:shared:iosSimulatorArm64Test`.
- Wrapper validation and JDK/Xcode/cache setup: verify prerequisites and wrapper changes; the GitHub wrapper-validation action itself is CI-only. Do not claim a Gradle build reproduces that action.
- Publishing test results and uploading reports: CI-only reporting, not local quality checks. Do not invoke external publication to reproduce them.

The root guide's metadata compile and Android debug assembly remain required build checks. Focused host tests aid diagnosis but do not replace CI test tasks in a CI-parity report. Do not launch the separate pre-merge workflow unless requested.

## Formatter-first repair (Terra)

Use the configured fixer before hand-editing mechanical violations. With the root guide's JDK 27/temporary Gradle-home environment:

```bash
./gradlew :shared:ktlintFormat :HomePilotAndroid:ktlintFormat --no-daemon
```

For a localized change, source-set-specific format tasks may be used instead. Inspect formatter output even on nonzero exit: it may have fixed most violations. Manually fix only residual non-autocorrectable issues (for example long JSON fixtures or ambiguous boolean grouping), then review the diff. Preserve unrelated work; do not change rules, suppress violations or upgrade tooling to avoid repairs. Android Lint/compiler diagnostics without a safe configured autofix require source fixes; do not invent a fixer.

## One final validation handoff

Supply exact commands, test authorization and the stage checklist to `local-validator`. Use the root guide's separate `HOMEPILOT_JAVA_HOME` assignment and `GRADLE_USER_HOME=/private/tmp/homepilot-gradle` for every Gradle invocation. Set `DEVELOPER_DIR` for **both** Xcode and Gradle native tests/checks. CI currently selects Xcode 27.1; use the available local developer directory and report version differences. Do not change system-wide `xcode-select` with sudo.

1. Lint: `./gradlew :shared:ktlintCheck :HomePilotAndroid:ktlintCheck :HomePilotAndroid:lintDebug --continue --no-daemon`.
2. Builds: root metadata compile/Android assembly and the workflow-equivalent iOS build. Use an isolated derived-data path. One equivalent iOS compiler build can satisfy both the build and compiler-lint entries; do not build it twice just for labels.
3. Authorized tests: `./gradlew :shared:check :HomePilotAndroid:testDebugUnitTest :shared:iosSimulatorArm64Test --continue --no-daemon`. Gradle handles overlapping dependencies; do not rerun the same test task separately just because CI lists it twice.

Independent failures should be collected together; dependent stages may be blocked. Report each omission. After corrections, rerun failed/affected stages, retaining successful results only where changes do not invalidate them. A cross-cutting behavior change may require the full gate; isolated formatting does not automatically require every platform rebuild.

Verify check-task exit status, actual report paths, test counts and the final diff. A runner completing, formatter succeeding or compilation passing is not proof that lint/tests passed. Final replies distinguish passed, failed, not run and CI-only stages; do not claim CI is green without a CI run.

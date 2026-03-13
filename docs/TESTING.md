# Running tests locally

## Prerequisites

`BuildKonfig` can read `homeAssistantToken` from `local.properties` at the repository root.
Create or update that file if you want to run the app against a real Home Assistant instance:

```
homeAssistantToken=your_token_here
```

If `local.properties` is absent, you can still compile and run unit tests using a safe
placeholder token by passing `-PallowPlaceholderHomeAssistantToken=true` to your Gradle
command. You only need a real token for app runs or integration-style validation.

---

## Test commands

| What to run | Command |
|---|---|
| All shared & Android unit tests | `./gradlew :shared:check :HomePilotAndroid:testDebugUnitTest` |
| Shared (common + Android) tests only | `./gradlew :shared:check` |
| Android unit tests only | `./gradlew :HomePilotAndroid:testDebugUnitTest` |
| iOS simulator tests (macOS only) | `./gradlew :shared:iosSimulatorArm64Test` |
| A single test class | `./gradlew :shared:check --tests "pl.onegeekypal.homepilot.discovery.DiscoveryViewModelTest"` |

---

## CI notes

The `.github/workflows/test.yml` workflow runs automatically only for pull requests targeting `main`
when the PR is first opened. It does not currently run on `push`, and it does not automatically
re-run for later PR updates unless you trigger it manually.

* **`validate-and-test`** (ubuntu-latest) – validates the Gradle wrapper, warms the Gradle cache,
  runs `:shared:compileKotlinMetadata`, `:shared:check`, and `:HomePilotAndroid:testDebugUnitTest`,
  then uploads test reports.
* **`ios-tests`** (macos-latest) – runs `:shared:iosSimulatorArm64Test` after the Linux job
  passes.

You can also run the workflow manually with **Run workflow** in GitHub Actions using
`workflow_dispatch`. Manual runs support boolean toggles so you can choose which parts to execute:

* **`run_shared_tests`** – runs `:shared:compileKotlinMetadata` and `:shared:check`
* **`run_android_tests`** – runs `:HomePilotAndroid:testDebugUnitTest`
* **`run_ios_tests`** – runs `:shared:iosSimulatorArm64Test`

The workflow writes `local.properties` automatically using the `HOME_ASSISTANT_TOKEN` repository
secret. Add that secret in **Settings → Secrets and variables → Actions** if you want CI to use a
real token. If the secret is absent a placeholder value is used, which is sufficient for the
current unit-test suite because the workflow passes
`-PallowPlaceholderHomeAssistantToken=true` to the dedicated test tasks.

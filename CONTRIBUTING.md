# Contributing to HomePilot

Thanks for your interest. Bug reports, ideas and pull requests are welcome, but please read what to expect first. By taking part you agree to the [Code of Conduct](CODE_OF_CONDUCT.md).

Found a security problem? Don't open an issue. Follow [SECURITY.md](SECURITY.md).

## What to expect

HomePilot is first and foremost a personal project. [onegeekypal](https://github.com/onegeekypal) maintains it in their spare time and decides where it goes.

- There is no promise to review, answer or merge anything, and no response time.
- An issue or pull request may be declined, closed or left unanswered, even if it is good work. It may simply not fit the project.
- If you need a change, you don't have to wait for it. Forks are encouraged: the [licence](LICENSE) allows them, as long as they use [their own name and icon](docs/LICENSING.md#names-logo-and-app-icon).

## Before you start

- **Bugs and ideas:** search the [issues](https://github.com/onegeekypal/HomePilot/issues) first, then use a template.
- **Larger changes:** open an issue before writing code, so you don't spend time on something that won't be merged. This includes new features, new dependencies and changes to the architecture or design.
- **Small fixes:** go straight to a pull request.

## Set up

Follow [Build from source](README.md#build-from-source). You can build and test without a Home Assistant server. [Try it without a server](README.md#try-it-without-a-server) shows the dashboard on sample data, and [Configure sign-in](README.md#configure-sign-in) lists the values you supply yourself to use a real one.

Read [Project knowledge](docs/PROJECT_KNOWLEDGE.md) before changing code. In short:

- Logic, networking, storage and ViewModels go in `shared/`. The Android and iOS folders hold interface code and platform-only features.
- When a shared API changes, update both apps in the same pull request.
- A new Swift file must be registered in `project.pbxproj`, or it isn't compiled. See [HomePilotiOS/CLAUDE.md](HomePilotiOS/CLAUDE.md).

The detailed coding rules are in these files:

- the [Where code goes](CLAUDE.md#where-code-goes) and [Ground rules](CLAUDE.md#ground-rules) sections of the root `CLAUDE.md`
- [shared/CLAUDE.md](shared/CLAUDE.md) and [HomePilotiOS/CLAUDE.md](HomePilotiOS/CLAUDE.md), for the module you change

These files are written for the maintainer's coding agents. The rest of the root file, such as its commit identity and project board, doesn't apply to you. Neither do instructions to run builds or tests only when asked: please do run them.

## Workflow

1. Fork the repository and create a branch from `main`, named `<type>/<short-description>`, for example `fix/calendar-reconnect`.
2. Make one focused change. Add or update tests for changed logic.
3. Run the [checks](#build-and-test) that cover your change.
4. Open a pull request to `main` and fill in the template. Say what you tested and what you didn't.

Pull requests are **squash merged only**: the title becomes the commit subject on `main`.

### Titles and commits

Pull request titles and commit subjects follow Conventional Commits with a story key:

```text
<type>(<scope>): HP-NN <outcome>
```

For example, `fix(android): HP-30 prevent duplicate calendar events`.

- **Type:** `feat`, `fix`, `refactor`, `docs`, `test`, `ci` or `chore`.
- **Scope:** the part of the project that changes, such as `shared`, `android`, `ios` or `licence`. Any short, sensible scope is fine. Leave it out when the change is broader than one part.
- **`HP-NN`:** a key from the maintainer's private board. If you don't have one, leave it out and link the GitHub issue in the description. The maintainer adds the key to the title before merging.

## Build and test

| What | Command |
| --- | --- |
| Android build | `./gradlew :HomePilotAndroid:assembleDebug` |
| iOS build | the `xcodebuild` command in the [README](README.md#ios) |
| Shared tests on the JVM (fastest) | `./gradlew :shared:testAndroidHostTest` |
| All shared tests, with the iOS simulator (Mac only) | `./gradlew :shared:check` |
| Android unit tests | `./gradlew :HomePilotAndroid:testDebugUnitTest` |
| Kotlin style | `./gradlew :shared:ktlintCheck :HomePilotAndroid:ktlintCheck` |
| Fix Kotlin style | `./gradlew :shared:ktlintFormat :HomePilotAndroid:ktlintFormat` |
| Android Lint | `./gradlew :HomePilotAndroid:lintDebug` |
| iOS colour tokens | `./scripts/check-ios-colors.sh` |
| Third-party licences | `./scripts/check-licences.sh` |

[Tests and checks](docs/TESTING.md) has more detail, including how to run a single test and what CI runs.

## Design tokens

Colours, type, spacing and corner radii come from the tokens defined in [DESIGN.md](DESIGN.md#design-system). In screens:

- Don't use raw colours or one-off sizes. Use the Compose theme (`MyApplicationTheme.kt`) on Android, and `Theme/` with the `hp…` colours in `Colors.xcassets` on iOS.
- Don't rely on colour alone to show a state. Add an icon or text.
- If a token is missing, propose it in `DESIGN.md` and add it on both platforms.

Colours that come from calendars or from a light itself are data, so they are the exception.

## Dependencies

Add a dependency only when the change needs it. After adding, removing or upgrading one (Gradle or Swift package), run:

```bash
./scripts/check-licences.sh
```

Fix what it reports, as described in [Third-party licences](docs/THIRD_PARTY_LICENSES.md#updating-after-a-dependency-change), and commit the result. CI runs the same check.

## Keep private data out

Everything in this repository is public and stays in its history. Before you commit, or post a log or screenshot, check that it has no:

- tokens, passwords, API keys, signing keys or service config files
- real names, personal email addresses, home addresses or calendar content
- addresses or hostnames of a real Home Assistant server
- local paths that contain your user name, or your Apple team ID

Use made-up data instead: `homeassistant.local`, `example.com` and the documentation addresses `192.0.2.0/24`. To keep your email address out of commits, use [GitHub's noreply address](https://docs.github.com/en/account-and-profile/how-tos/email-preferences/setting-your-commit-email-address).

## Licence of contributions

Contributions are accepted under the [Apache License 2.0](LICENSE), the same licence as the project. There is no separate agreement to sign. Only submit work you have the right to license this way. [Licensing](docs/LICENSING.md#contributions) has the details.

## Continuous integration

Every pull request into `main` starts three jobs in parallel.

- **Lint & policy** runs Kotlin style, Android Lint, licence and colour checks on Ubuntu.
- **Android build & tests** runs the Android Debug build, shared metadata compilation, Android unit tests and shared Android-host tests on Ubuntu.
- **iOS build & tests** runs the unsigned iOS Debug build and shared Kotlin simulator tests on one Xcode 27 runner.

During the ruleset transition, GitHub requires `Lint (ktlint + Android + Xcode)`
and `validate-and-test`. Each requires success from its Ubuntu job and
the iOS job. Open the corresponding build, test or lint job for logs and reports.

Relevant pushes to `main` run Android and unsigned iOS Debug smoke builds.
To run Android instrumented or native iOS UI tests, open **Actions → CI -
Device Tests → Run workflow**, pick the ref, and enable either suite or both.
Download available lint and test reports from the workflow run's artifacts.

If an Actions job has zero executed steps and a check annotation says the
hosted runner was “not acquired”, rerun that specific job after the run
finishes. In the workflow run, use the job's rerun control, or use the CLI.
Look up the job's `databaseId` and pass it as `JOB_ID`.

```sh
gh run view RUN_ID --repo onegeekypal/unofficial-ha-client --json jobs --jq '.jobs[] | {name, databaseId}'
gh run rerun RUN_ID --repo onegeekypal/unofficial-ha-client --job JOB_ID
```

GitHub reruns downstream jobs too, so the required checks evaluate
the new result. For a build, lint or test failure after execution starts,
inspect the logs and reports and fix the underlying failure.

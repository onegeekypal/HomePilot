# HomePilot

HomePilot is a Home Assistant client. Business logic, networking, persistence and ViewModels live in Kotlin Multiplatform (`shared/`); Android UI is Jetpack Compose (`HomePilotAndroid/`) and iOS UI is SwiftUI (`HomePilotiOS/`).

Architecture, data flow and feature ownership: @docs/PROJECT_KNOWLEDGE.md

## Where code goes

- `shared/src/commonMain/` — default home for anything both platforms need: HA REST/WebSocket (`homeassistant/`), OAuth (`auth/`), connections and secrets (`connection/`, `store/`), dashboards (`dashboard/`), agenda (`mainTabs/agenda/`), profile, discovery. Rules for shared code are in `shared/CLAUDE.md`.
- `shared/src/androidMain/`, `shared/src/iosMain/` — `actual` implementations only (engines, Keychain/KVault, files, crypto).
- `HomePilotAndroid/` — Compose screens. Shared ViewModels are held in `viewmodel/AndroidSharedViewModels.kt`.
- `HomePilotiOS/` — SwiftUI and Apple-only APIs (EventKit, Bonjour, ASWebAuthenticationSession). Rules in `HomePilotiOS/CLAUDE.md`.

A feature normally touches all three: shared state/logic first, then the Compose and SwiftUI consumers. When a shared API changes, update both platforms in the same change.

## Ground rules

- `HomeAssistantRepository` owns the single HA connection. Never create per-screen clients.
- Credentials and tokens only go through `SecretStore` (Keychain / KVault). Never put them in source, logs, `local.properties`, test fixtures or commit messages.
- Logs go through `Logger`, which strips payloads (`DiagnosticPolicy.kt`). Don't log server content, URLs, tokens or exception text another way.
- Persistence is current-format only. No migrations or legacy imports (`docs/CURRENT_FORMAT_POLICY.md`).
- Keep changes focused. No new dependencies or cross-module refactors unless the task needs them.
- Conventional commits, scoped by module: `feat(shared): …`, `fix(ios): …`, `refactor(android): …`.

## Builds, tests and lint

**Do not run builds, tests or lint unless the user asks** (for example with `/verify`). When you finish a change, say plainly what was not verified.

Reference commands, for when the user asks:

| Check | Command |
| --- | --- |
| Shared compile | `./gradlew :shared:compileKotlinMetadata` |
| Shared tests (JVM + iOS sim) | `./gradlew :shared:check` |
| One test class | `./gradlew :shared:testAndroidHostTest --tests "pl.onegeekypal.homepilot.dashboard.DashboardDomainTest"` |
| Android build / unit tests / lint | `./gradlew :HomePilotAndroid:assembleDebug`, `:HomePilotAndroid:testDebugUnitTest`, `:HomePilotAndroid:lintDebug` |
| Kotlin style | `./gradlew :shared:ktlintCheck :HomePilotAndroid:ktlintCheck` |
| iOS build | see `HomePilotiOS/CLAUDE.md` |

- Gradle uses the normal `~/.gradle` cache and daemon. The daemon JVM (JDK 25) is provisioned by Gradle from `gradle/gradle-daemon-jvm.properties`; any JDK 17+ can launch the wrapper.
- Android bytecode targets JVM 23. Don't change `sourceCompatibility`, `targetCompatibility` or `JvmTarget`.
- CI (`.github/workflows/lint.yml`, `test.yml`) is the source of truth for which checks gate a PR.

## Automatic hooks

- Editing a `.kt` file runs `ktlint -F` on that file when a ktlint CLI matching the module's pinned engine is installed (shared 1.8.0, Android 1.6.0); otherwise it does nothing.
- Creating a `.swift` file under `HomePilotiOS/` reports an error back if `project.pbxproj` doesn't reference it yet. Register it right away, as `HomePilotiOS/CLAUDE.md` explains.

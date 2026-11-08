# HomePilot agent guide

HomePilot controls Home Assistant devices. It shares Kotlin Multiplatform (KMP) business logic and ViewModels between Android (Jetpack Compose) and iOS (SwiftUI). Read `docs/PROJECT_KNOWLEDGE.md` when you need feature ownership, startup paths, or data flow.

## Where to work

- `shared/src/commonMain/`: domain logic, networking (Ktor), models (kotlinx-serialization), persistence (KStore), and observable state. Prefer shared implementations for cross-platform behavior.
- `shared/src/androidMain/` and `shared/src/iosMain/`: platform-specific implementations of shared APIs. Follow `shared/AGENTS.md` for shared code.
- `HomePilotAndroid/`: Android UI and services.
- `HomePilotiOS/`: SwiftUI and Apple-only APIs. Follow `HomePilotiOS/AGENTS.md` for iOS changes.
- When a shared API changes, inspect both Android and iOS consumers. Avoid unrelated edits to the other platform.

## Safety and conventions

- Keep changes focused. Follow nearby Kotlin/Swift style; avoid new dependencies or cross-module refactors unless needed.
- Keep credentials in platform-backed secret storage. Never commit tokens, keys, or `local.properties`; do not copy the README's example Home Assistant token into that file.
- Use conventional commit messages when asked to commit, for example `feat(shared): add device state mapper`.

## Build and verification

Use JDK 27 to run Gradle (Gradle 9.8.1 supports Java 27). Android output remains targeted to JVM 23; do not change source/target compatibility or `JvmTarget` to 27. On macOS, run agent-driven Gradle commands with a writable temporary home (replace `<tasks>`):

```bash
HOMEPILOT_JAVA_HOME="$(/usr/libexec/java_home -v 27)"
GRADLE_USER_HOME=/private/tmp/homepilot-gradle \
JAVA_HOME="$HOMEPILOT_JAVA_HOME" \
./gradlew <tasks> --no-daemon
```

- Shared compile: `:shared:compileKotlinMetadata` (does not need secrets).
- Android debug build: `:HomePilotAndroid:assembleDebug`.
- iOS simulator build: see `HomePilotiOS/AGENTS.md`.
- If `/usr/libexec/java_home -v 27` fails, select an installed JDK 27 manually and verify its `bin/java -version` reports version 27 before continuing. If no JDK 27 is available, stop and report the setup blocker. If dependency downloads fail due to restricted network access, report an environment blocker; do not fall back to `~/.gradle` after a permission or lock failure.
- Complete implementation and integrated source/diff review before the final validation gate. Batch architecture questions and review findings; do not run repeated full builds/tests after individual helpers. Terra applies configured formatter/autofix commands before manual style fixes and reviews the resulting diff. Delegate non-mutating lint, builds and authorized tests to the configured `local-validator` (no model override). Prefer lint → builds → tests; do not run expensive stages known to be invalidated by unfinished work.
- Read `.github/workflows/lint.yml` and `test.yml` and follow `docs/AGENT_CI_VALIDATION.md`. A reported lint/CI failure requires checking **all applicable CI stages**, not only the reported line or source set. The user's implementation request authorizes relevant tests unless narrowed. `:shared:check` is allowed when reproducing the actual CI test stage, not as a substitute for other documented tasks; unrelated broad `build`/`check` tasks remain prohibited. Record CI-only steps and blocked stages explicitly.
- Rerun failed and affected checks after bounded fixes; do not repeat successful expensive stages without an impact reason. Report actual check-task results and XML counts on the final tree. If the validator is unavailable, report the setup blocker; do not substitute a model.
- For an explicit `$pre-merge-check` or request to run the pre-merge workflow, follow `docs/AGENT_PRE_MERGE.md`. Do not run that workflow proactively.

## Completion

- Report the exact build/check commands run and whether they passed. Separate code failures from toolchain, sandbox, or network blockers.
- Review the diff for unrelated changes and secrets. Do not claim unrun tests or lint passed.

---
name: new-feature
description: Checklist for implementing a HomePilot feature across shared KMP code, Android Compose and iOS SwiftUI. Use when adding or changing user-facing behaviour.
argument-hint: "<feature description>"
---

Implement `$ARGUMENTS` across the KMP stack. Don't run builds, tests or lint as part of this; the user runs `/verify` when they want them.

1. **Locate.** Find the owning feature area in `shared/src/commonMain/` (see `docs/PROJECT_KNOWLEDGE.md`) and the matching Compose and SwiftUI screens. Read the relevant `docs/*.md` design note if one exists (dashboard work: `DASHBOARD_ARCHITECTURE.md`, `DYNAMIC_DASHBOARD_BLOCKS.md`; sign-in/connections: `SIGN_IN_SECURITY_ARCHITECTURE.md`).
2. **Plan.** If the change spans several files or the design is unclear, propose a short plan (shared API shape, UI on each platform) before editing.
3. **Shared first.** Models, repository and ViewModel changes in `commonMain`, following `shared/CLAUDE.md`: library `MutableStateFlow(viewModelScope, …)`, NativeCoroutines annotations, a single immutable UI state, and `Mock*ViewModel` updated for previews. HA access goes through `HomeAssistantRepository`; secrets through `SecretStore`.
4. **Tests.** Add or update `commonTest` tests for new logic (ViewModel state transitions, mappers, serialization). Write them; don't run them.
5. **Android.** Update the Compose UI in `HomePilotAndroid/`.
6. **iOS.** Update SwiftUI in `HomePilotiOS/`. Register every new `.swift` file in `project.pbxproj` (`HomePilotiOS/CLAUDE.md`).
7. **Self-review.** Read the full diff: both platforms consume the changed shared API, there are no secrets or payload logging, no per-event quadratic work on `liveEntitySnapshot` paths, and no unrelated edits.
8. **Hand-off.** Summarize what changed per module and list exactly what was **not** verified (compile, tests, lint, UI on each platform). Suggest `/verify` and `/ios-run` as next steps; don't run them.

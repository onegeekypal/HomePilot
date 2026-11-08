# Shared Kotlin guidance

Root `AGENTS.md` applies here too. Read `docs/PROJECT_KNOWLEDGE.md` for shared feature ownership and Home Assistant data flow.

- Put common business logic, networking, models, persistence, and state in `src/commonMain/`. Use `expect/actual` for platform APIs, not platform UI in shared code.
- Preserve `HomeAssistantRepository` as the connection owner; do not create per-screen clients. Keep credentials in platform-backed secret storage.
- Shared ViewModels extend `com.rickclephas.kmp.observableviewmodel.ViewModel`, not `androidx.lifecycle.ViewModel`. Use `viewModelScope` for ViewModel coroutines, `MutableStateFlow(viewModelScope, ...)` for observable state, and `stateIn(viewModelScope, ...)` when converting flows. Expose immutable UI state and never expose mutable flows publicly.
- Annotate exported `StateFlow` with `@NativeCoroutinesState`, exported `Flow` and suspend APIs with `@NativeCoroutines`, and child ViewModels with `@NativeCoroutinesRefinedState` as appropriate to existing bridge usage.
- Do not use `GlobalScope.launch`, `runBlocking`, or `LiveData` in shared code. Prefer coroutines over callback-based async APIs.
- Keep the existing NativeCoroutines/KMP-ObservableViewModel bridge; do not replace it with Swift Export unless requested.
- Tests live under `src/commonTest/`; root testing authorization still applies.
- Apply configured ktlint format/autofix before manual style repair; final validation must check all configured shared source sets via `:shared:ktlintCheck`, not only the source set named by the first error. See `docs/AGENT_CI_VALIDATION.md` for the complete CI-stage checklist and permitted `:shared:check` reproduction.

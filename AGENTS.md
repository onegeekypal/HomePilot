# AGENTS.md for HomePilot (KMM + Home Assistant)

This file provides guidance to AI coding assistants working on **HomePilot**.

HomePilot is a Kotlin Multiplatform Mobile (KMM) app integrating with Home Assistant. It shares ViewModels between Android and SwiftUI using KMP-ObservableViewModel and NativeCoroutines. The project uses Ktor for networking, kotlinx-serialization for JSON, and KStore for persistence.

---

## Project Overview

- **Purpose:** Control and monitor Home Assistant devices
- **Tech Stack:** Kotlin Multiplatform, Ktor, kotlinx-serialization, KStore
- **UI:** Jetpack Compose (Android), SwiftUI (iOS)
- **Architecture:** Shared-first KMM with platform-specific UI

---

## Repository Structure

- `shared/` – shared business logic (KMM module)
    - `commonMain/` – core logic, models, ViewModels
    - `androidMain/`, `iosMain/` – platform-specific implementations
- `HomePilotAndroid/` – Android UI and platform code
- `HomePilotiOS/` – iOS UI and platform code

- **Shared-first rule:** Always prefer implementing business logic, networking, models, and state handling in `shared/`. Only use platform modules when strictly required.

---

## Key Commands

- **Build all:** `./gradlew build`
- **Android build:** `./gradlew :HomePilotAndroid:assembleDebug`
- **Shared compile check (no secrets required):** `./gradlew :shared:compileKotlinMetadata`
- **iOS build:** `xcodebuild -project HomePilotiOS/HomePilotiOS.xcodeproj -scheme HomePilotiOS -configuration Debug -sdk iphonesimulator`
- **iOS run (via Xcode):** Open `HomePilotiOS/HomePilotiOS.xcodeproj` in Xcode
- **Tests:** `./gradlew test`
- **Clean build:** `./gradlew clean build`

---

## Code Guidelines

- Use MVVM with shared ViewModels
- Use Kotlin coroutines for async work
- Use Ktor for networking
- Use `kotlinx-serialization` for JSON models
- Use KStore for persistence
- Keep shared code platform-agnostic
- Use `expect/actual` for platform APIs
- Follow existing Kotlin style and naming conventions

---

## Critical KMM Rules (Must Follow)

### Shared ViewModels

- Use `com.rickclephas.kmp.observableviewmodel.ViewModel`
- Do NOT use `androidx.lifecycle.ViewModel` in shared code
- Use `MutableStateFlow(viewModelScope, ...)` for observable state
- Use `stateIn(viewModelScope, ...)` when converting flows
- Use `viewModelScope` for coroutines (no custom scopes)
- Expose a single immutable UI state model when practical

### Swift Interop (Required)

- Annotate `StateFlow` with `@NativeCoroutinesState`
- Annotate `Flow` and suspend APIs with `@NativeCoroutines`
- Use `@NativeCoroutinesRefinedState` for child ViewModels

### Strict Prohibitions

- Do NOT use `GlobalScope.launch`
- Do NOT use `runBlocking`
- Do NOT use `LiveData` in shared code
- Do NOT expose mutable flows publicly
- Do NOT use callback-based APIs when coroutines are appropriate
- Do NOT place platform-specific UI code in `shared/`

---

## Constraints / Guardrails

- Keep changes minimal and focused
- Do not refactor across modules unless required
- Do not modify Android code when working on iOS (and vice versa)
- Do not introduce new dependencies unless necessary
- Do not commit secrets or credentials
- Treat `local.properties` as local-only

---

## Testing and CI

- Shared tests: `shared/commonTest`
- Run with: `./gradlew test`
- CI should run:
    - build
    - tests

---

## Workflow Expectations

- Ensure build and tests pass
- Follow conventional commits (e.g. `feat(shared): add device state mapper`)
- Ask or propose a plan if unsure instead of guessing

---

## Notes

- Prefer shared implementations over platform-specific ones
- Always consider impact on both Android and iOS when changing shared code
- Keep APIs Swift-friendly via NativeCoroutines
- Preserve current project structure and Gradle modules  

# Shared Kotlin (KMP)

Shared ViewModels are consumed by both Compose and SwiftUI. Swift sees them through KMP-ObservableViewModel and KMP-NativeCoroutines, so the rules below are what keeps iOS working. Don't replace that bridge (no Swift Export) unless asked.

## ViewModels

- Extend `com.rickclephas.kmp.observableviewmodel.ViewModel`, never `androidx.lifecycle.ViewModel`.
- Existing pattern: `open class FooViewModel internal constructor(deps…) : ViewModel()`, with a public no-arg constructor that pulls dependencies from Koin, plus a `MockFooViewModel` subclass for SwiftUI/Compose previews. Follow it for new ViewModels and register dependencies in `di/SharedModule.kt`.
- State: `private val _state = MutableStateFlow(viewModelScope, FooUiState())` (the **library** `MutableStateFlow`, which needs the scope for Swift observation), exposed as `val state = _state.asStateFlow()`. Use the library's `stateIn`, not `kotlinx.coroutines.flow.stateIn`.
- Expose one immutable `data class` UI state per screen and update it with `_state.update { it.copy(…) }`. Never expose a mutable flow.
- Launch work in `viewModelScope`. No `GlobalScope`, `runBlocking`, `LiveData`, callback APIs, or scopes passed into ViewModel constructors. Repositories may use the app-level `CoroutineScope` from Koin.

## Swift interop annotations

- `StateFlow` exposed to Swift: `@NativeCoroutinesState` (Swift gets `stateValue` / `stateFlow`).
- `Flow` and `suspend` functions exposed to Swift: `@NativeCoroutines` (Swift gets an async API).
- A ViewModel exposed by another ViewModel: `@NativeCoroutinesRefinedState`, so Swift doesn't deallocate it early.
- Public names become Swift API. Keep them predictable and avoid overloads that differ only by parameter type.

## Layering

UI → shared ViewModel → repository → data source (REST/WebSocket/store). There is no use-case layer; don't add one for a single feature. Only ViewModels expose state to UI.

## Platform code

- `commonMain` holds no platform UI or platform APIs. Use `expect`/`actual` in `androidMain`/`iosMain` (`nativeMain` for the Ktor Darwin engine).
- Swift-only frameworks (EventKit, Bonjour, auth sessions) stay in `HomePurseriOS/` and talk to shared code through a ViewModel or a small interface.

## Concurrency and hot paths

- `liveEntitySnapshot` / `allEntities` change on every HA `state_changed` event. Anything that `combine`s them (for example `DashboardViewModel`'s page composition) runs per event on the main thread: keep that work roughly linear in entity count, using maps/sets instead of nested `filter`/`any`/`none` scans.
- Respect the connection owner/generation/epoch checks in `HomeAssistantRepository` and the dashboard ViewModel. They prevent stale data from a previous connection or account from showing up.

## Tests

- Tests go in `src/commonTest/` (run on the JVM host via `testAndroidHostTest` and on the iOS simulator via `iosSimulatorArm64Test`). Use `ktor-client-mock` for HTTP, and `kotlinx-coroutines-test` with `Dispatchers.setMain(UnconfinedTestDispatcher())` for ViewModels.
- iOS-only code (Keychain, files, logger) is tested in `src/iosTest/`.
- Write tests with the change, but only run them when the user asks.

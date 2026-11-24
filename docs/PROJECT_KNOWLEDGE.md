# HomePilot Project Knowledge

## Purpose

HomePilot is a Kotlin Multiplatform app for controlling and monitoring Home Assistant. Shared Kotlin owns business logic, Home Assistant access, persistence, and observable state. Android uses Jetpack Compose. iOS uses SwiftUI.

## Modules and startup

| Area | Responsibility | Entry point |
| --- | --- | --- |
| `shared/` | Shared domain logic, repositories, ViewModels, models, storage, and DI | `pl.onegeekypal.homepilot.di.initKoin()` |
| `HomePilotAndroid/` | Android Compose UI and platform services | `MainApplication` then `MainActivity` |
| `HomePilotiOS/` | SwiftUI UI and Apple-only integrations | `iOSApp` then `AppRootScreen` |

`shared` produces a static framework named `shared` for `iosArm64` and `iosSimulatorArm64`. Android and iOS both start Koin before shared ViewModels are created.

## Shared architecture

### Dependency injection

`shared/src/commonMain/kotlin/pl/onegeekypal/homepilot/di/SharedModule.kt` defines shared Koin services:

- Application-lifetime `CoroutineScope`
- Platform secret store, `ConnectionCredentialStore`, and catalog-backed `RuntimeConnectionStore`
- `HomeAssistantRepository` singleton
- `DashboardRepository` singleton
- mDNS discovery and OAuth repositories
- `ProfileCache` singleton
- `ConnectionPrivateCaches` singleton: profile/agenda content-cache IO and durable cleanup intents
- Per-ViewModel `HomeFavouritesHandler`

### Home Assistant data flow

`HomeAssistantRepository` is shared connection owner. It restores stored credentials, builds `HomeAssistantClient`, binds REST and WebSocket APIs, exposes state flows, and routes service calls. `HomeAssistantClient`, `HomeAssistantRestApi`, and `HomeAssistantWebSocketApi` live under `shared/.../homeassistant/`.

`DiscoveryRepository` finds servers through mDNS. `HAOAuthRepository` drives Home Assistant OAuth token exchange. Session credentials persist through platform-backed secret storage; do not place tokens in source or `local.properties`.

Authentication requires metadata-advertised S256 PKCE. Legacy session imports and
dashboard schema migrations are not supported; see `CURRENT_FORMAT_POLICY.md` for
the current-only persistence contract and explicit development-reset guidance.
See `SIGN_IN_SECURITY_ARCHITECTURE.md` for the browser/callback flow, credential
storage, route trust, refresh/sign-out coordination, and security limitations.
Production profile/agenda cache operations go through `ConnectionPrivateCaches`
inside the repository's active-owner guard. Its mutex serializes content IO and
deletion; its separate `connections/cache-cleanup.json` intent survives catalog
removal. Lock direction is repository session → runtime/preparation → cache
coordinator → raw delegates; cache operations never call back into the repository.

### Feature areas

- `auth/`: authentication state and OAuth flow.
- `discovery/`: mDNS server discovery and selection.
- `homeassistant/`: protocol clients, repository, service calls, HA data models.
- `dashboard/`: dashboard schema, persistence, layout rules, editing, and dashboard state.
- `mainTabs/agenda/`: agenda data, preferences, cache, and state.
- `profile/`: user profile and cached profile data.
- `store/`: platform storage, cache paths, and secret storage.

### ViewModels and Swift interop

Shared ViewModels inherit `com.rickclephas.kmp.observableviewmodel.ViewModel`. They expose immutable `StateFlow` UI state where practical, use `viewModelScope`, and annotate cross-platform flows and suspend APIs with NativeCoroutines annotations. iOS consumes these ViewModels through the NativeCoroutines/KMP-ObservableViewModel bridge. Do not replace this bridge or migrate Swift language mode without an explicit request.

## Platform UI

### Android

`MainActivity` calls `setCacheAndFiles`, applies `MyApplicationTheme`, and renders `MainPageView`. Android Compose screens and dashboard UI are in `HomePilotAndroid/src/main/java/pl/onegeekypal/homepilot/android/`. `AndroidSharedViewModels.kt` bridges shared ViewModels to Compose.

### iOS

`iOSApp` initializes Koin and image caching, then renders `AppRootScreen`. SwiftUI features are grouped under `Agenda`, `Dashboard`, `Discovery`, `Profile`, `Registries`, and `Shared`. `AppleCalendarService` is intentionally iOS-only.

New Swift source files require matching `project.pbxproj` entries for build file, file reference, group, and Sources phase.

## Build and verification

- Shared compile: `./gradlew :shared:compileKotlinMetadata`
- Android debug assemble: `./gradlew :HomePilotAndroid:assembleDebug`
- iOS build: use the documented `xcodebuild` command in `HomePilotiOS/AGENTS.md` and an arm64 simulator.

Use JDK 27 to run Gradle with wrapper 9.8.1. Android source/target compatibility and `JvmTarget` remain JVM 23; JDK 27 is the Gradle runtime only. Agent-run Gradle commands must set `GRADLE_USER_HOME=/private/tmp/homepilot-gradle` and `JAVA_HOME` to JDK 27. If macOS `/usr/libexec/java_home -v 27` fails, select an installed JDK 27 manually and verify `bin/java -version` reports version 27. Root `AGENTS.md` governs test authorization. Finish implementation/source review before final validation; use `docs/AGENT_CI_VALIDATION.md` for all CI stages and formatter-first repairs.

## Change guide

1. Put shared business logic, models, networking, persistence, and state in `shared/` first.
2. Keep Android-only code in `HomePilotAndroid/` and iOS-only UI or system APIs in `HomePilotiOS/`.
3. Preserve Home Assistant connection ownership in `HomeAssistantRepository`; do not create per-screen clients.
4. Preserve token and credential handling through secret storage.
5. When shared APIs change, check both Compose and SwiftUI consumers.
6. Follow root `AGENTS.md` for shared guardrails, `shared/AGENTS.md` and `HomePilotiOS/AGENTS.md` for local rules, and `docs/AGENT_PRE_MERGE.md` only for an explicitly requested pre-merge check.

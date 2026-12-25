# HomePurser Project Knowledge

## Purpose

HomePurser is a Kotlin Multiplatform app for controlling and monitoring Home Assistant. Shared Kotlin owns business logic, Home Assistant access, persistence, and observable state. Android uses Jetpack Compose. iOS uses SwiftUI.

## Modules and startup

| Area | Responsibility | Entry point |
| --- | --- | --- |
| `shared/` | Shared domain logic, repositories, ViewModels, models, storage, and DI | `pl.onegeekypal.homepurser.di.initKoin()` |
| `HomePurserAndroid/` | Android Compose UI and platform services | `MainApplication` then `MainActivity` |
| `HomePurseriOS/` | SwiftUI UI and Apple-only integrations | `iOSApp` then `AppRootScreen` |

`shared` produces a static framework named `shared` for `iosArm64` and `iosSimulatorArm64`. Android and iOS both start Koin before shared ViewModels are created.

## Shared architecture

### Dependency injection

`shared/src/commonMain/kotlin/pl/onegeekypal/homepurser/di/SharedModule.kt` defines shared Koin services:

- Application-lifetime `CoroutineScope`
- Platform secret store, `ConnectionCredentialStore`, and catalog-backed `RuntimeConnectionStore`
- `HomeAssistantRepository` singleton
- `HomeLayoutRepository` singleton (dashboard page layouts)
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
- `dashboard/`: dashboard pages, widget grid, page layout persistence, in-place editing, and device commands (`docs/DASHBOARD_ARCHITECTURE.md`).
- `mainTabs/agenda/`: agenda data, preferences, cache, and state.
- `profile/`: user profile and cached profile data.
- `background/`: app background style, sky mood from `sun.sun`, weather and season, and its palette (`BackgroundRepository` singleton).
- `licences/`: reads the bundled third-party notices for Profile → About (`docs/THIRD_PARTY_LICENSES.md`).
- `store/`: platform storage, cache paths, and secret storage.

### ViewModels and Swift interop

Shared ViewModels inherit `com.rickclephas.kmp.observableviewmodel.ViewModel`. They expose immutable `StateFlow` UI state where practical, use `viewModelScope`, and annotate cross-platform flows and suspend APIs with NativeCoroutines annotations. iOS consumes these ViewModels through the NativeCoroutines/KMP-ObservableViewModel bridge. Do not replace this bridge or migrate Swift language mode without an explicit request.

## Platform UI

### Android

`MainActivity` calls `setCacheAndFiles`, applies `MyApplicationTheme`, and renders `MainPageView`. Android Compose screens and dashboard UI are in `HomePurserAndroid/src/main/java/pl/onegeekypal/homepurser/android/`. `AndroidSharedViewModels.kt` bridges shared ViewModels to Compose.

### iOS

`iOSApp` initializes Koin and image caching, then renders `AppRootScreen`. SwiftUI features are grouped under `Agenda`, `Dashboard`, `Discovery`, `Profile`, `Registries`, and `Shared`. `AppleCalendarService` is intentionally iOS-only.

New Swift source files require matching `project.pbxproj` entries for build file, file reference, group, and Sources phase.

### Theme and design system

`DESIGN.md` (design system section) is the canonical table of tokens, the state palette, type roles, radii and the component inventory. Each platform defines the tokens natively: on Android the Compose theme (`MyApplicationTheme.kt`) with `ThemeColors.kt` (`HomePurserTheme.colors`: role fill/glyph/ink, surfaces, accent) and `ThemeMetrics.kt` (`HomePurserType` roles, `Radius`, `Space`), no Material You dynamic colour; a SwiftUI theme namespace over the asset catalogs on iOS. Screens use tokens. Agenda retains source calendar and to-do colours and computes contrast through the shared `AgendaHuePalette`. The design plan was approved in HP-32; iOS implements the tokens in `Theme/` and `Colors.xcassets` (HP-34), Android in HP-33. Which colour role a device state has is decided in shared `dashboard/DashboardTone.kt`. The Lint & policy job checks raw colours, contrast and iOS parity. Android unit tests check Compose parity using the generated `docs/design-tokens.json`.

## Build and verification

- Shared compile: `./gradlew :shared:compileKotlinMetadata`
- Android debug assemble: `./gradlew :HomePurserAndroid:assembleDebug`
- iOS build: use the documented `xcodebuild` command in `HomePurseriOS/CLAUDE.md`.

Gradle wrapper 9.8.1 runs its daemon on JDK 25, provisioned from `gradle/gradle-daemon-jvm.properties`; any JDK 17+ can launch the wrapper. Android source/target compatibility and `JvmTarget` remain JVM 23. See `docs/TESTING.md` for test commands.

## Change guide

1. Put shared business logic, models, networking, persistence, and state in `shared/` first.
2. Keep Android-only code in `HomePurserAndroid/` and iOS-only UI or system APIs in `HomePurseriOS/`.
3. Preserve Home Assistant connection ownership in `HomeAssistantRepository`; do not create per-screen clients.
4. Preserve token and credential handling through secret storage.
5. When shared APIs change, check both Compose and SwiftUI consumers.
6. Follow root `CLAUDE.md` for shared guardrails and `shared/CLAUDE.md` / `HomePurseriOS/CLAUDE.md` for module rules.

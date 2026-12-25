package pl.onegeekypal.homepurser.di

import com.rickclephas.kmp.observableviewmodel.ViewModelScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.StateFlow
import org.koin.core.context.startKoin
import org.koin.dsl.module
import pl.onegeekypal.homepurser.auth.HAOAuthRepository
import pl.onegeekypal.homepurser.background.BackgroundRepository
import pl.onegeekypal.homepurser.connection.AtomicConnectionFiles
import pl.onegeekypal.homepurser.connection.ConnectionCredentialStore
import pl.onegeekypal.homepurser.connection.ConnectionPrivateCaches
import pl.onegeekypal.homepurser.connection.ConnectionStore
import pl.onegeekypal.homepurser.connection.RuntimeConnectionStore
import pl.onegeekypal.homepurser.connection.VaultConnectionSecrets
import pl.onegeekypal.homepurser.dashboard.EntityHistoryRepository
import pl.onegeekypal.homepurser.dashboard.HomeLayoutRepository
import pl.onegeekypal.homepurser.discovery.DiscoveryRepository
import pl.onegeekypal.homepurser.discovery.DiscoveryRepositoryImpl
import pl.onegeekypal.homepurser.discovery.MdnsDiscoveryService
import pl.onegeekypal.homepurser.discovery.MdnsDiscoveryServiceImpl
import pl.onegeekypal.homepurser.homeassistant.HomeAssistantRepository
import pl.onegeekypal.homepurser.homeassistant.dataModels.DeviceRegistryEntry
import pl.onegeekypal.homepurser.mainTabs.home.HomeFavouritesHandler
import pl.onegeekypal.homepurser.profile.ProfileCache
import pl.onegeekypal.homepurser.store.createSecretStore
import pl.onegeekypal.homepurser.store.files

/**
 * Koin module shared across all platforms.
 *
 * Provides:
 * - An app-level [CoroutineScope] (outlives any ViewModel).
 * - A singleton secret-storage stack for persisted Home Assistant credentials.
 * - A singleton [HomeAssistantRepository] that owns the HA client and all data flows.
 * - Discovery infrastructure: [MdnsDiscoveryService], [DiscoveryRepository], [HAOAuthRepository].
 * - A per-ViewModel parametrized factory for [HomeFavouritesHandler].
 *
 * Any future ViewModel that needs the shared HA client simply requests
 * [HomeAssistantRepository] from Koin — no manual wiring required.
 */
val sharedModule =
    module {
        // App-lifetime coroutine scope — not tied to any ViewModel or UI lifecycle.
        single<CoroutineScope> { CoroutineScope(SupervisorJob() + Dispatchers.Default) }

        // One platform-backed secret store per app session.
        single { createSecretStore() }

        // The connection catalog is the sole credential persistence authority.
        single { ConnectionCredentialStore(VaultConnectionSecrets(get())) }
        single {
            ConnectionStore(
                AtomicConnectionFiles(files?.toString() ?: error("App files directory unavailable")),
                get(),
            )
        }
        single { RuntimeConnectionStore(get()) }
        single {
            ConnectionPrivateCaches(
                AtomicConnectionFiles(files?.toString() ?: error("App files directory unavailable")),
                get(),
            )
        }

        // Singleton repository; all ViewModels share the same instance and therefore
        // the same WebSocket connection, state flows, and session credentials.
        // HAOAuthRepository is injected so the repository can silently refresh access tokens.
        single {
            HomeAssistantRepository(
                scope = get(),
                runtimeConnectionStore = get(),
                oAuthRepository = get(),
                privateCaches = get(),
            )
        }
        single { HomeLayoutRepository(scope = get()) }
        single { EntityHistoryRepository(get<HomeAssistantRepository>()) }

        // ── Discovery ─────────────────────────────────────────────────────────────

        // One shared mDNS browser instance per app session.
        single<MdnsDiscoveryService> { MdnsDiscoveryServiceImpl() }

        // Singleton repository backed by the shared mDNS service.
        single<DiscoveryRepository> { DiscoveryRepositoryImpl(get()) }

        // OAuth repository — holds a shared HttpClient for Home Assistant token exchange.
        single { HAOAuthRepository() }

        // ── Favourites ────────────────────────────────────────────────────────────

        // Parametrized factory: one new instance per ViewModel, created with runtime
        // parameters (device state flow + coroutine scope) supplied via parametersOf().
        factory { (allDevicesFlow: StateFlow<List<DeviceRegistryEntry>>, scope: ViewModelScope) ->
            HomeFavouritesHandler(allDevicesFlow, scope, get())
        }

        // ── Profile cache ─────────────────────────────────────────────────────────

        // Raw delegate owned by ConnectionPrivateCaches in production.
        single { ProfileCache() }

        // ── App background ────────────────────────────────────────────────────────

        single { BackgroundRepository(get<CoroutineScope>(), get<HomeAssistantRepository>()) }
    }

/**
 * Starts Koin with the shared module.
 *
 * Call this once at app startup:
 * - **Android** – inside `Application.onCreate()` (see `MainApplication`).
 * - **iOS**     – inside the `App.init()` initialiser (see `iOSApp.swift`).
 */
fun initKoin() {
    startKoin {
        modules(sharedModule)
    }
}

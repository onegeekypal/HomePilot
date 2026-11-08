import SwiftUI
import shared

@main
struct iOSApp: App {
    init() {
        // Start Koin before any ViewModel is created.
        // Sets up the shared HomeAssistantRepository singleton and the app-level
        // CoroutineScope it depends on.
        SharedModuleKt.doInitKoin()

        // Configure the shared Nuke ImagePipeline with a 50 MB disk cache and
        // a 15-minute TTL that mirrors the KMM ProfileCache expiry window.
        ImagePipelineConfig.setup()
    }

	var body: some Scene {
		WindowGroup {
            appContent
		}
	}
    @ViewBuilder private var appContent: some View {
        #if DEBUG
        if ProcessInfo.processInfo.arguments.contains("--dashboard-room-gallery") {
            DashboardRoomDesignGallery(
                design: ProcessInfo.processInfo.arguments.contains("--room-design-panels") ? .panels : ProcessInfo.processInfo.arguments.contains("--room-design-grid") ? .devicegrid : .ledger,
                summary: ProcessInfo.processInfo.arguments.contains("--room-summary")
            )
            .preferredColorScheme(ProcessInfo.processInfo.arguments.contains("-dark-cards") ? .dark : .light)
            .dynamicTypeSize(ProcessInfo.processInfo.arguments.contains("-accessible-cards") ? .accessibility2 : .large)
        } else if ProcessInfo.processInfo.arguments.contains("--dashboard-card-gallery") || ProcessInfo.processInfo.arguments.contains("-dashboard-card-gallery") {
            DashboardCardGallery(
                size: ProcessInfo.processInfo.arguments.contains("-small-cards") ? .small : ProcessInfo.processInfo.arguments.contains("-large-cards") ? .large : .medium,
                initialPhase: ProcessInfo.processInfo.arguments.contains("-waiting-cards") ? .awaitingdevice : ProcessInfo.processInfo.arguments.contains("-failed-cards") ? .failed : .idle,
                offset: ProcessInfo.processInfo.arguments.contains("-secondary-cards") ? 10 : 0
            )
            .preferredColorScheme(ProcessInfo.processInfo.arguments.contains("-dark-cards") ? .dark : .light)
            .dynamicTypeSize(ProcessInfo.processInfo.arguments.contains("-accessible-cards") ? .accessibility2 : .large)
        } else { rootContent }
        #else
        rootContent
        #endif
    }

    @ViewBuilder private var rootContent: some View {
            if ProcessInfo.processInfo.arguments.contains("-global-background-ui-test") {
                MainTabScreen(
                    selectedTab: .dashboard,
                    homeAssistantViewModel: MockHomeAssistantViewModel(),
                    dashboardViewModel: MockDashboardViewModel(),
                    appViewModel: MockAuthViewModel(),
                    profileViewModel: MockProfileViewModel()
                )
            } else if ProcessInfo.processInfo.arguments.contains("-dashboard-ui-test") {
                NavigationStack {
                    DashboardScreen(dashboardViewModel: MockDashboardViewModel(
                        sectionType: ProcessInfo.processInfo.arguments.contains("-horizontal-section-ui-test") ? .horizontalsection : .verticalsection
                    ), connectionState: ProcessInfo.processInfo.arguments.contains("-offline-dashboard-ui-test")
                        ? ConnectionState.Disconnected.shared
                        : ConnectionState.Connected.shared)
                }
            } else {
                AppRootScreen()
            }
    }

}

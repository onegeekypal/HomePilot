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
            AppearanceRoot { appContent }
		}
        // Agenda keyboard shortcuts (⌘N, ⌘T, ⌘R, ⌘1–5); active while the Agenda is shown.
        .commands { AgendaCommands() }
	}

    private var arguments: [String] { ProcessInfo.processInfo.arguments }

    @ViewBuilder private var appContent: some View {
        #if DEBUG
        if arguments.contains("--widget-gallery") {
            WidgetGallery()
                .preferredColorScheme(arguments.contains("-dark-cards") ? .dark : .light)
                .dynamicTypeSize(arguments.contains("-accessible-cards") ? .accessibility2 : .large)
        } else { rootContent }
        #else
        rootContent
        #endif
    }

    /// `-pages-ui-test` (or the older `-dashboard-ui-test`) shows the dashboard on the sample home.
    @ViewBuilder private var rootContent: some View {
        if arguments.contains("-pages-ui-test") || arguments.contains("-dashboard-ui-test") {
            NavigationStack {
                DashboardPagesScreen(
                    dashboardViewModel: MockDashboardViewModel(),
                    connectionState: arguments.contains("-offline-dashboard-ui-test")
                        ? ConnectionState.Disconnected.shared
                        : ConnectionState.Connected.shared
                )
            }
            .preferredColorScheme(arguments.contains("-dark-cards") ? .dark : .light)
            .dynamicTypeSize(arguments.contains("-accessible-cards") ? .accessibility2 : .large)
        } else if arguments.contains("-agenda-ui-test") {
            // The Agenda on a repository-less view model: no network, empty calendars.
            NavigationStack {
                AgendaScreen(viewModel: MockAgendaViewModel(), onShowProfile: {})
                    .containerBackground(for: .navigation) { HomeBackgroundView() }
            }
        } else if arguments.contains("-global-background-ui-test") {
            MainTabScreen(
                selectedTab: .dashboard,
                homeAssistantViewModel: MockHomeAssistantViewModel(),
                dashboardViewModel: MockDashboardViewModel(),
                appViewModel: MockAuthViewModel(),
                profileViewModel: MockProfileViewModel()
            )
        } else {
            AppRootScreen()
        }
    }
}

import KMPObservableViewModelSwiftUI
@preconcurrency import KMPNativeCoroutinesAsync
import Foundation
import SwiftUI
import shared

struct AppRootScreen: View {
    @StateViewModel var homeAssistantViewModel: HomeAssistantViewModel = HomeAssistantViewModel()
    @StateViewModel var dashboardViewModel: DashboardViewModel = DashboardViewModel()
    @StateViewModel var appViewModel: AuthViewModel = AuthViewModel()
    @StateViewModel var profileViewModel: ProfileViewModel = ProfileViewModel()

    var body: some View {
        MainTabScreen(
            selectedTab: .dashboard,
            homeAssistantViewModel: homeAssistantViewModel,
            dashboardViewModel: dashboardViewModel,
            appViewModel: appViewModel,
            profileViewModel: profileViewModel
        )
        .onOpenURL { url in
            Task { try? await asyncFunction(for: appViewModel.acceptAuthorizationCallback(url: url.absoluteString)) }
        }
        .onContinueUserActivity(NSUserActivityTypeBrowsingWeb) { activity in
            if let url = activity.webpageURL {
                Task { try? await asyncFunction(for: appViewModel.acceptAuthorizationCallback(url: url.absoluteString)) }
            }
        }
    }
}

//#Preview {
//    AppRootScreen()
//}

import KMPObservableViewModelSwiftUI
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
        .onAppear {
            NSLog("[TIMING] AppRootScreen onAppear root view models constructed")
        }
    }
}

//#Preview {
//    AppRootScreen()
//}

import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

#Preview("Dashboard") {
    MainTabScreen(
        selectedTab: .dashboard,
        homeAssistantViewModel: MockHomeAssistantViewModel(),
        dashboardViewModel: MockDashboardViewModel(),
        appViewModel: MockAuthViewModel(),
        profileViewModel: MockProfileViewModel()
    )
}

#Preview("Agenda") {
    MainTabScreen(
        selectedTab: .agenda,
        homeAssistantViewModel: MockHomeAssistantViewModel(),
        dashboardViewModel: MockDashboardViewModel(),
        appViewModel: MockAuthViewModel(),
        profileViewModel: MockProfileViewModel()
    )
}

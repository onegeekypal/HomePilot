import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

#Preview("Configured user") {
    UserProfileSheet(
        profileViewModel: MockProfileViewModel(),
        homeAssistantViewModel: MockHomeAssistantViewModel(),
        appViewModel: MockAuthViewModel(),
        dashboardViewModel: MockDashboardViewModel()
    )
}

#Preview("Avatar") {
    UserAvatarView(name: "Ada Lovelace", imageUrl: nil)
}

import SwiftUI
import shared

private struct DashboardRoomDesignKey: EnvironmentKey {
    static let defaultValue: DashboardRoomDesign = .devicegrid
}

private struct DashboardGeneratedRoomEntityCardsKey: EnvironmentKey {
    static let defaultValue = false
}

extension EnvironmentValues {
    var dashboardRoomDesign: DashboardRoomDesign {
        get { self[DashboardRoomDesignKey.self] }
        set { self[DashboardRoomDesignKey.self] = newValue }
    }

    var dashboardGeneratedRoomEntityCards: Bool {
        get { self[DashboardGeneratedRoomEntityCardsKey.self] }
        set { self[DashboardGeneratedRoomEntityCardsKey.self] = newValue }
    }
}

extension View {
    func dashboardRoomDesign(_ design: DashboardRoomDesign) -> some View {
        environment(\.dashboardRoomDesign, design)
    }

    func dashboardGeneratedRoomEntityCards(_ enabled: Bool = true) -> some View {
        environment(\.dashboardGeneratedRoomEntityCards, enabled)
    }
}

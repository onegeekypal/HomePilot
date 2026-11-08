import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

enum DashboardStudioDragPayload {
    private static let blockPrefix = "dashboard-studio-block:"
    case block(String)

    static func blockPayload(_ id: String) -> String { "\(blockPrefix)\(id)" }

    static func parse(_ payload: String) -> Self? {
        if let id = payload.stripPrefix(blockPrefix), !id.isEmpty { return .block(id) }
        return nil
    }
}

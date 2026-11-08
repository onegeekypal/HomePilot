import CoreTransferable
import UniformTypeIdentifiers

struct DashboardStudioCardDragPayload: Codable, Identifiable, Transferable {
    let itemId: String
    var id: String { itemId }

    static var transferRepresentation: some TransferRepresentation {
        CodableRepresentation(contentType: .dashboardStudioCard)
    }
}

private extension UTType {
    static let dashboardStudioCard = UTType(exportedAs: "orgIdentifier.HomePilotiOS.dashboard-studio-card")
}

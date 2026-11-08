import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

extension String {
    func stripPrefix(_ prefix: String) -> String? {
        guard hasPrefix(prefix) else { return nil }
        return String(dropFirst(prefix.count))
    }
}

extension DashboardBlockType {
    var canContainStudioBlocks: Bool { isSection }
    var acceptsStudioCards: Bool { self == .cardgrid || self == .cardcollection || self == .featurecard }

    var treeTitle: String {
        switch self {
        case .heading: "Heading"
        case .cardgrid: "Control Grid"
        case .cardcollection: "Device Collection"
        case .featurecard: "Featured Control"
        case .blockgroup: "Section"
        case .verticalsection, .horizontalsection: "Section"
        case .collapsibleheadersection: "Section"
        default: name
        }
    }

    var treeSymbol: String {
        switch self {
        case .heading: "textformat.size"
        case .cardgrid: "square.grid.2x2"
        case .cardcollection: "rectangle.stack"
        case .featurecard: "rectangle.inset.filled"
        case .blockgroup: "folder"
        case .verticalsection: "rectangle.split.1x2"
        case .horizontalsection: "rectangle.split.2x1"
        case .collapsibleheadersection: "folder.fill"
        default: "square.dashed"
        }
    }
}

extension DashboardContainerUiState {
    var singleAvailableStudioCardTargetId: String? {
        let targets = availableStudioCardTargetIds
        return targets.count == 1 ? targets[0] : nil
    }

    var availableStudioCardTargetIds: [String] {
        let ownTarget = blockType.acceptsStudioCards && !isCardCapacityReached ? [id] : []
        return ownTarget + children.flatMap(\.availableStudioCardTargetIds)
    }
}

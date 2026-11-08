import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
@preconcurrency import shared

extension DashboardBlockType {
    var inspectorIcon: String {
        switch self {
        case .heading: return "textformat.size"
        case .cardgrid: return "square.grid.2x2"
        case .cardcollection: return "rectangle.stack"
        case .featurecard: return "rectangle.inset.filled"
        case .blockgroup: return "square.dashed"
        case .verticalsection: return "rectangle.split.1x2"
        case .horizontalsection: return "rectangle.split.2x1"
        case .collapsibleheadersection: return "chevron.down.square"
        default: return "square.dashed"
        }
    }
}

extension ContainerLayoutPreset {
    static let dashboardCases: [ContainerLayoutPreset] = [
        .adaptivegrid, .controlrow, .horizontalstrip, .statuslist, .featurepanel, .autofit
    ]

    var displayName: String {
        switch self {
        case .adaptivegrid: return "Adaptive Grid"
        case .controlrow: return "Control Row"
        case .horizontalstrip: return "Horizontal Strip"
        case .statuslist: return "Status List"
        case .featurepanel: return "Feature Panel"
        case .autofit: return "Auto Fit"
        default: return name
        }
    }

    var responsiveLayouts: ResponsiveContainerLayouts {
        DashboardResponsiveResolver.shared.resolve(preset: self)
    }
}

extension DashboardFragmentType {
    static let dashboardCases: [DashboardFragmentType] = [
        .quickactions, .ataglance, .devicespotlight, .metrics, .browse
    ]

    var displayName: String {
        switch self {
        case .quickactions: return "Quick Actions"
        case .ataglance: return "At a Glance"
        case .devicespotlight: return "Device Spotlight"
        case .metrics: return "Metrics"
        case .browse: return "Browse"
        default: return name
        }
    }

    var fragmentDescription: String {
        switch self {
        case .quickactions: return "Lights, switches, and fans for direct control."
        case .ataglance: return "Security and device state at a glance."
        case .devicespotlight: return "One full-size climate, cover, or lock control."
        case .metrics: return "A compact list of sensor readings."
        case .browse: return "A compact rail of controllable devices."
        default: return ""
        }
    }

    var symbolName: String {
        switch self {
        case .quickactions: return "hand.tap"
        case .ataglance: return "eye"
        case .devicespotlight: return "rectangle.inset.filled"
        case .metrics: return "chart.bar"
        case .browse: return "rectangle.3.group"
        default: return "square.grid.2x2"
        }
    }

    func supports(domain: String) -> Bool {
        switch self {
        case .quickactions: return ["light", "switch", "input_boolean", "fan"].contains(domain)
        case .ataglance: return ["binary_sensor", "lock", "cover", "climate"].contains(domain)
        case .devicespotlight: return ["climate", "cover", "lock"].contains(domain)
        case .metrics: return domain == "sensor"
        case .browse: return ["light", "switch", "input_boolean", "fan", "cover", "climate", "lock"].contains(domain)
        default: return false
        }
    }
}

extension DashboardBlockType {
    static let dashboardCases: [DashboardBlockType] = [
        .heading, .cardgrid, .cardcollection, .featurecard, .verticalsection
    ]

    var displayName: String {
        switch self {
        case .heading: return "Heading"
        case .cardgrid: return "Control Grid"
        case .cardcollection: return "Device Collection"
        case .featurecard: return "Featured Control"
        case .blockgroup: return "Section"
        case .verticalsection, .horizontalsection: return "Section"
        case .collapsibleheadersection: return "Section"
        default: return name
        }
    }

    var blockDescription: String {
        switch self {
        case .heading: return "Title and optional subtitle."
        case .cardgrid: return "Reserve up to nine compact control spaces."
        case .cardcollection: return "Show several devices together in a flexible collection."
        case .featurecard: return "Give one device a larger, focused control."
        case .blockgroup: return "Legacy Section."
        case .verticalsection, .horizontalsection: return "Group child blocks. Choose their arrangement in the inspector."
        case .collapsibleheadersection: return "Group related dashboard content."
        default: return ""
        }
    }

    var symbolName: String {
        switch self {
        case .heading: return "textformat.size"
        case .cardgrid: return "square.grid.2x2"
        case .cardcollection: return "rectangle.stack"
        case .featurecard: return "rectangle.inset.filled"
        case .blockgroup: return "square.dashed"
        case .verticalsection: return "rectangle.split.1x2"
        case .horizontalsection: return "rectangle.split.2x1"
        case .collapsibleheadersection: return "chevron.down.square"
        default: return "square"
        }
    }

    var acceptsCards: Bool {
        self == .cardgrid || self == .cardcollection || self == .featurecard
    }
}

extension DashboardHeadingSize {
    var displayName: String {
        switch self {
        case .small: return "Small"
        case .medium: return "Medium"
        case .large: return "Large"
        default: return name
        }
    }

    var dashboardFont: Font {
        switch self {
        case .small: return .headline
        case .medium: return DashboardDesign.section
        case .large: return DashboardDesign.display
        default: return DashboardDesign.section
        }
    }
}

extension DashboardCollectionFlow {
    var displayName: String {
        switch self {
        case .expand: return "Expand"
        case .verticalscroll: return "Vertical scroll"
        case .horizontalscroll: return "Horizontal scroll"
        default: return name
        }
    }
}

extension DashboardCardSize {
    var displayName: String {
        switch self {
        case .small: return "Small"
        case .medium: return "Medium"
        case .large: return "Large"
        default: return name
        }
    }
}

extension DashboardDynamicCardPresentation {
    func generatedRoomCardSize(for card: DashboardCard) -> DashboardCardSize {
        switch self {
        case .compact: return .small
        case .control: return .medium
        case .detailed: return .large
        case .automatic:
            let large = DashboardCardPresentationPolicy.shared.resolve(card: card, size: .large)
            if large.showsSupportingControls { return .large }
            let medium = DashboardCardPresentationPolicy.shared.resolve(card: card, size: .medium)
            return medium.showsVariantControl ? .medium : .small
        default: return .small
        }
    }
}

extension DashboardHeaderAction {
    var buttonLabel: String {
        if let label, !label.isEmpty { return label }
        switch action {
        case .toggle: return "Toggle"
        case .turnon: return "Turn On"
        case .turnoff: return "Turn Off"
        case .open: return "Open"
        case .close: return "Close"
        case .stop: return "Stop"
        case .lock: return "Lock"
        case .unlock: return "Unlock"
        default: return action.name
        }
    }
}

extension DashboardHeaderActionType {
    static let dashboardCases: [DashboardHeaderActionType] = [
        .toggle, .turnon, .turnoff, .open, .close, .stop, .lock, .unlock
    ]

    var displayName: String {
        switch self {
        case .toggle: return "Toggle"
        case .turnon: return "Turn On"
        case .turnoff: return "Turn Off"
        case .open: return "Open"
        case .close: return "Close"
        case .stop: return "Stop"
        case .lock: return "Lock"
        case .unlock: return "Unlock"
        default: return name
        }
    }
}

extension DashboardEntityCandidate {
    var headerActionDomain: Bool {
        ["light", "switch", "input_boolean", "fan", "cover", "lock"].contains(domain)
    }
}

extension ResponsiveContainerLayouts {
    func layout(for widthClass: DashboardWidthClass) -> ContainerLayoutSpec {
        switch widthClass {
        case .narrow: return narrow
        case .regular: return regular
        case .wide: return wide
        }
    }
}

extension DashboardContainerUiState: @retroactive Identifiable {}

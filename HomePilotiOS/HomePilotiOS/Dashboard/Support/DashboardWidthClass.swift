import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

enum DashboardWidthClass {
    case narrow, regular, wide

    init(width: CGFloat) {
        if width < 600 { self = .narrow }
        else if width < 840 { self = .regular }
        else { self = .wide }
    }

}

extension DashboardContainerUiState {
    func layout(for widthClass: DashboardWidthClass) -> ContainerLayoutSpec {
        switch widthClass {
        case .narrow: return responsiveLayouts.narrow
        case .regular: return responsiveLayouts.regular
        case .wide: return responsiveLayouts.wide
        }
    }
}

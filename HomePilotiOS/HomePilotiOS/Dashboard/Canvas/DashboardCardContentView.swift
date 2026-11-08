import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct DashboardCardContentView: View {
    let card: DashboardCard
    let size: DashboardCardSize
    @StateViewModel var viewModel: DashboardViewModel
    var compositeDetails: Binding<Bool>? = nil
    @State private var localEntityDetails = false
    @State private var localCompositeDetails = false

    var body: some View {
        switch card.contentType {
        case .entity:
            DashboardEntityCardContentView(card: card, size: size, viewModel: viewModel, openControls: { localEntityDetails = true })
                .sheet(isPresented: $localEntityDetails) { DashboardCardControlsSheet(card: card, viewModel: viewModel) }
        case .deviceoverview, .entitieslist, .groupcontrol, .gauge:
            DashboardCompositeCardContentView(card: card, size: size, viewModel: viewModel, showDetails: compositeDetails ?? $localCompositeDetails)
        default:
            ContentUnavailableView("Unsupported card", systemImage: "rectangle.slash")
        }
    }
}

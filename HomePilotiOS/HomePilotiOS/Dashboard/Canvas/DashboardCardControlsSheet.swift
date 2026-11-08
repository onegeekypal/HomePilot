import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct DashboardCardControlsSheet: View {
    let card: DashboardCard
    @StateViewModel var viewModel: DashboardViewModel
    @Environment(\.dismiss) private var dismiss

    private var live: DashboardCard { viewModel.uiState.card(matching: card) }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: DashboardDesign.spaceL) {
                    DashboardCardIdentityView(card: live)
                    DashboardCardControlsView(card: live, size: .large, viewModel: viewModel, inDetails: true)
                    DashboardCommandFeedbackView(card: live, viewModel: viewModel, detailed: true)
                    if let deviceClass = live.entityCard?.deviceClass { Text(deviceClass.capitalized).foregroundStyle(.secondary) }
                    Text(live.entityId).font(.footnote).foregroundStyle(.secondary)
                }
                .padding(DashboardDesign.spaceL)
            }
            .navigationTitle(card.semanticTitle)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done", action: dismiss.callAsFunction)
                }
            }
        }
        .onChange(of: viewModel.uiState.activeDashboardId) { _, _ in dismiss() }
        .presentationDetents([.medium, .large])
        .accessibilityIdentifier("dashboardCardControls_\(card.itemId)")
    }
}

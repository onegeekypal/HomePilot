import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

/// Everything a device can do, opened from a widget's body. Widgets stay glanceable; depth lives here.
struct DeviceDetailSheet: View {
    let card: DashboardCard
    @StateViewModel var viewModel: DashboardViewModel
    @Environment(\.dismiss) private var dismiss

    /// The widget as currently composed, so state updates while the sheet is open.
    private var widget: DashboardWidgetUiState? { viewModel.pageState.widget(itemId: card.itemId) }
    private var live: DashboardCard { widget?.card ?? viewModel.pageState.card(matching: card) }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: DashboardDesign.spaceL) {
                    header
                    DashboardCardControlsView(card: live, viewModel: viewModel, inDetails: true)
                    DashboardCommandFeedbackView(card: live, viewModel: viewModel, detailed: true)
                    if let widget {
                        Toggle(isOn: Binding(
                            get: { widget.isOnHome },
                            set: { viewModel.setOnHome(entityId: live.entityId, onHome: $0) }
                        )) {
                            Label("Show on Home", systemImage: "house")
                        }
                        .accessibilityIdentifier("deviceDetailShowOnHome")
                    }
                }
                .padding(DashboardDesign.spaceL)
            }
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done", action: dismiss.callAsFunction)
                }
            }
        }
        .presentationDetents([.medium, .large])
        .accessibilityIdentifier("deviceDetail_\(card.itemId)")
    }

    private var header: some View {
        HStack(spacing: DashboardDesign.spaceM) {
            Image(systemName: live.widgetSymbol)
                .font(.system(size: 28, weight: .semibold))
                .foregroundStyle(live.widgetIsActive ? Color.white : live.widgetTint)
                .frame(width: 64, height: 64)
                .background(live.widgetIsActive ? live.widgetTint : live.widgetTint.opacity(0.15), in: Circle())
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 4) {
                Text(live.semanticTitle).font(.title2.weight(.bold))
                Text(live.widgetStateText).font(.body).foregroundStyle(.secondary)
            }
        }
    }
}

extension DashboardPageUiState {
    func widget(itemId: String) -> DashboardWidgetUiState? {
        for section in sections {
            if let widget = section.widgets.first(where: { $0.card.itemId == itemId }) { return widget }
        }
        return nil
    }
}

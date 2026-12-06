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
                VStack(alignment: .leading, spacing: Theme.Space.x24) {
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
                .padding(Theme.Space.x24)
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
        HStack(spacing: Theme.Space.x16) {
            Image(systemName: live.widgetSymbol)
                .font(.title.weight(.semibold))
                .foregroundStyle(live.tone().filled ? Color.hpOnGlyph : live.toneColors.glyph)
                .frame(width: 64, height: 64)
                .background(live.tone().filled ? live.toneColors.glyph : live.toneColors.glyph.opacity(0.15), in: Circle())
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: Theme.Space.x4) {
                Text(live.semanticTitle).font(.hpTitle)
                Text(live.widgetStateText).font(.hpBody).foregroundStyle(Color.hpTextSecondary)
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

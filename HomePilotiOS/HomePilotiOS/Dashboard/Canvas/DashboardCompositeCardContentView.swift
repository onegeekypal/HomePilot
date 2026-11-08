import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct DashboardCompositeCardContentView: View {
    let card: DashboardCard
    let size: DashboardCardSize
    @StateViewModel var viewModel: DashboardViewModel
    @Binding var showDetails: Bool
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    private var current: DashboardCard {
        viewModel.uiState.cards.first { $0.itemId == card.itemId } ?? card
    }
    private var members: [DashboardCard] { current.composite?.members ?? [] }
    private var visibleCount: Int { dynamicTypeSize.isAccessibilitySize || size == .small ? 0 : (size == .medium ? 1 : 3) }

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            if !current.title.isEmpty { Text(current.title).font(.headline).lineLimit(1) }
            if let gauge = current.gaugeState {
                gaugeContent(gauge)
            } else {
                if !current.displayState.isEmpty { Text(current.displayState).font(.caption).lineLimit(1) }
                if size != .small, current.composite?.canControlGroup == true { groupControls }
                if size != .small, let primary = members.first(where: { $0.entityId == current.composite?.primaryEntityId }), [.light, .toggle, .fan].contains(primary.kind) {
                    Button(primary.isOn?.boolValue == true ? "Turn off" : "Turn on") {
                        viewModel.memberPrimaryAction(itemId: card.itemId, entityId: primary.entityId)
                    }.buttonStyle(.bordered).disabled(
                        viewModel.uiState.isEditing || !viewModel.uiState.isConnected || current.actionStatus == .pending
                    )
                }
                ForEach(Array(members.prefix(visibleCount)), id: \.entityId) { member in
                    HStack {
                        Text(member.semanticTitle).lineLimit(1)
                        Spacer()
                        Text(member.displayState).foregroundStyle(.secondary).lineLimit(1)
                    }.font(.caption)
                }
            }
            Spacer(minLength: 0)
            Button("Details", systemImage: "info.circle") { showDetails = true }
                .font(.caption).frame(minHeight: 44)
                .accessibilityIdentifier("dashboardCardDetails_\(card.itemId)")
        }
        .padding(8)
        .sheet(isPresented: $showDetails) { detailSheet }
    }

    @ViewBuilder private func gaugeContent(_ gauge: DashboardGaugeUiState) -> some View {
        if let value = gauge.value {
            Text("\(value.doubleValue.formatted()) \(gauge.unit ?? "")")
                .font(size == .small ? .headline : .title2).monospacedDigit()
            if size != .small {
                ProgressView(value: gauge.fraction).tint(gaugeColor(gauge))
                    .accessibilityLabel("Gauge range \(gauge.minimum.formatted()) to \(gauge.maximum.formatted())")
                Text("\(gauge.minimum.formatted()) – \(gauge.maximum.formatted()) · \(gauge.tone.name)").font(.caption)
            }
        } else {
            Text("Unavailable").foregroundStyle(.secondary)
        }
    }

    private func gaugeColor(_ gauge: DashboardGaugeUiState) -> Color {
        switch gauge.tone { case .critical: .red; case .warning: .orange; default: .accentColor }
    }

    private var groupControls: some View {
        HStack {
            Button("All on") { viewModel.setGroupOn(itemId: card.itemId, turnOn: true) }
            Button("All off") { viewModel.setGroupOn(itemId: card.itemId, turnOn: false) }
        }.buttonStyle(.bordered)
            .disabled(viewModel.uiState.isEditing || !viewModel.uiState.isConnected || current.actionStatus == .pending)
    }

    private var detailSheet: some View {
        NavigationStack {
            List {
                if let gauge = current.gaugeState { gaugeContent(gauge) }
                if current.composite?.isLive == true { Text("Live selection includes future matching entities.").font(.caption) }
                if current.composite?.canControlGroup == true { groupControls }
                ForEach(members, id: \.entityId) { member in
                    Section(member.semanticTitle) {
                        Text(member.displayState)
                        Text(member.entityId).font(.caption).foregroundStyle(.secondary)
                        DashboardCardControlsView(card: member, size: .large, viewModel: viewModel, memberEntityId: member.entityId, inDetails: true)
                            .disabled(
                                viewModel.uiState.isEditing || !viewModel.uiState.isConnected || current.actionStatus == .pending
                            )
                        DashboardCommandFeedbackView(card: member, viewModel: viewModel, memberEntityId: member.entityId, detailed: true)
                    }
                }
                if let results = current.composite?.results, !results.isEmpty {
                    Section("Command results") {
                        ForEach(results, id: \.entityId) { result in
                            VStack(alignment: .leading) {
                                Text(result.entityId).font(.caption)
                                Text(result.message)
                            }
                        }
                        if results.contains(where: { $0.status == .failed }) {
                            Button("Retry failed commands") { viewModel.retryAction(itemId: card.itemId) }
                                .disabled(
                                    viewModel.uiState.isEditing || !viewModel.uiState.isConnected || current.actionStatus == .pending
                                )
                        }
                    }
                }
            }
            .navigationTitle(current.semanticTitle)
            .toolbar { ToolbarItem(placement: .cancellationAction) { Button("Done") { showDetails = false } } }
        }
    }
}

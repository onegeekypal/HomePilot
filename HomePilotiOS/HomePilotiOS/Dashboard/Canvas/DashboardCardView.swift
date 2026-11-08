import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct DashboardCardView: View {
    let card: DashboardCard
    let size: DashboardCardSize
    @StateViewModel var viewModel: DashboardViewModel
    @State private var showControls = false
    @State private var showCompositeDetails = false
    @State private var confirmUnlock = false

    private var presentation: DashboardCardPresentationSpec {
        DashboardCardPresentationPolicy.shared.resolve(card: card, size: size)
    }

    var body: some View {
        Group {
            if card.contentType == .entity, size == .small {
                DashboardCardSurfaceView(card: card, size: size) { smallControls }
                    .onLongPressGesture(minimumDuration: 0.5, perform: openControlsIfAvailable)
            } else {
                cardSurface
            }
        }
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("dashboardCard_\(card.itemId)")
        .sensoryFeedback(.impact, trigger: showControls)
        .sensoryFeedback(.impact, trigger: showCompositeDetails)
        .sheet(isPresented: $showControls) {
            DashboardCardControlsSheet(card: card, viewModel: viewModel)
        }
        .alert("Unlock \(card.semanticTitle)?", isPresented: $confirmUnlock) {
            Button("Cancel", role: .cancel) {}
            Button("Unlock", role: .destructive) {
                guard canPerformPrimaryAction, presentation.primaryAction?.label == "Unlock" else { return }
                viewModel.setPower(itemId: card.itemId, on: false, entityId: nil)
            }
                .disabled(!canPerformPrimaryAction)
        }
    }

    private var cardSurface: some View {
        DashboardCardSurfaceView(card: card, size: size) {
            if card.contentType == .entity {
                DashboardEntityCardContentView(card: card, size: size, viewModel: viewModel, openControls: openControlsIfAvailable)
            } else {
                DashboardCardContentView(card: card, size: size, viewModel: viewModel, compositeDetails: $showCompositeDetails)
            }
        }
    }

    private var smallControls: some View {
        HStack(spacing: DashboardDesign.spaceS) {
            Button(action: openControlsIfAvailable) {
                DashboardCardIdentityView(card: card, stateLabel: smallStateLabel, emphasizesState: card.kind == .sensor)
                    .frame(maxWidth: .infinity, minHeight: 44, alignment: .leading)
                    .contentShape(Rectangle())
            }
            .accessibilityLabel("\(card.semanticTitle), \(smallStateLabel)")
            .accessibilityHint("Opens controls")
            if presentation.primaryActionPlacement == .inline_, let action = presentation.primaryAction {
                Button(action: { performPrimaryAction(action) }) {
                    Image(systemName: card.actionStatus == .pending ? "clock" : primaryActionIcon)
                        .font(.title3.weight(.semibold))
                        .frame(width: 44, height: 44)
                        .contentShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                }
                .buttonStyle(.plain)
                .foregroundStyle(card.dashboardTint)
                .background(card.dashboardTint.opacity(0.12), in: RoundedRectangle(cornerRadius: 12, style: .continuous))
                .accessibilityLabel(action.label)
                .accessibilityValue(card.actionStatus == .pending ? "Updating" : card.dashboardStateLabel)
                .accessibilityIdentifier("dashboardCardPrimary_\(card.itemId)")
                .disabled(!canPerformPrimaryAction)
            } else {
                Button(action: openControlsIfAvailable) {
                    Image(systemName: card.actionStatus == .failed ? "exclamationmark.circle" : "ellipsis")
                        .font(.body.weight(.semibold))
                        .foregroundStyle(card.actionStatus == .failed ? Color.red : card.dashboardTint)
                        .frame(width: 44, height: 44)
                        .contentShape(Rectangle())
                }
                .accessibilityLabel("Details")
                .accessibilityValue(card.actionError ?? "")
                .accessibilityIdentifier("dashboardCardMore_\(card.itemId)")
            }
        }
        .buttonStyle(.plain)
        .padding(8)
    }

    private var smallStateLabel: String {
        if !viewModel.uiState.isConnected { return "Offline · \(card.dashboardStateLabel)" }
        if card.kind == .sensor {
            let value = card.value?.doubleValue.formatted() ?? "—"
            return [value, card.unit].compactMap { $0 }.joined(separator: " ")
        }
        if let error = card.actionError, !error.isEmpty {
            return card.dashboardStateLabel.isEmpty ? error : "\(card.dashboardStateLabel) · \(error)"
        }
        if card.actionStatus == .pending { return "Updating · \(card.dashboardStateLabel)" }
        return card.dashboardStateLabel
    }

    private var primaryActionIcon: String {
        switch card.kind {
        case .cover: return presentation.primaryAction?.label == "Close" ? "arrow.down" : "arrow.up"
        case .lock: return presentation.primaryAction?.label == "Unlock" ? "lock.open" : "lock.fill"
        default: return "power"
        }
    }

    private var canPerformPrimaryAction: Bool {
        presentation.primaryAction != nil &&
            card.actionStatus != .pending &&
            viewModel.uiState.isConnected &&
            !viewModel.uiState.isEditing
    }

    private func performPrimaryAction(_ action: DashboardCardActionDescriptor) {
        guard canPerformPrimaryAction else { return }
        if action.requiresConfirmation {
            confirmUnlock = true
        } else {
            viewModel.primaryAction(itemId: card.itemId)
        }
    }

    private func openControlsIfAvailable() {
        if card.contentType == .entity { showControls = true }
        else { showCompositeDetails = true }
    }
}

#Preview("Fixed dashboard card sizes") {
    let viewModel = MockDashboardViewModel()
    ScrollView {
        VStack(spacing: DashboardDesign.cardGap) {
            DashboardCardView(card: viewModel.uiState.cards[0], size: .small, viewModel: viewModel)
            DashboardCardView(card: viewModel.uiState.cards[0], size: .medium, viewModel: viewModel)
            DashboardCardView(card: viewModel.uiState.cards[0], size: .large, viewModel: viewModel)
        }
        .padding()
    }
}

#Preview("Small cards · reported states") {
    DashboardCardGallery(size: .small)
}

#Preview("Small cards · pending") {
    DashboardCardGallery(size: .small, initialPhase: .awaitingdevice)
}

#Preview("Small cards · failed") {
    DashboardCardGallery(size: .small, initialPhase: .failed)
}

#Preview("Composite card") {
    let viewModel = MockDashboardViewModel()
    if let card = viewModel.uiState.cards.first(where: { $0.contentType != .entity }) {
        DashboardCardView(card: card, size: .medium, viewModel: viewModel)
            .padding()
    } else {
        ContentUnavailableView("No composite fixture", systemImage: "rectangle.3.group")
    }
}

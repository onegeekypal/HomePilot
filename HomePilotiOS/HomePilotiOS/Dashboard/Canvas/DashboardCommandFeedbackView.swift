import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct DashboardCommandFeedbackView: View {
    let card: DashboardCard
    @StateViewModel var viewModel: DashboardViewModel
    var memberEntityId: String? = nil
    var detailed = false

    private var phase: DashboardCommandPhase { card.entityCard?.commandPhase ?? .idle }
    private var message: String {
        switch phase {
        case .sending: "Sending"
        case .awaitingdevice: "Waiting for device"
        case .unconfirmed: "Outcome unknown"
        case .failed: "Command failed"
        default: card.actionStatus == .pending ? "Sending" : ""
        }
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            if !viewModel.uiState.isConnected {
                Label("Offline", systemImage: "wifi.slash").font(.caption)
            } else if !message.isEmpty {
                Label(message, systemImage: card.actionStatus == .pending ? "clock" : "exclamationmark.circle")
                    .font(.caption).accessibilityLabel(message)
            }
            if detailed, let error = card.actionError {
                Text(error).font(.subheadline)
                HStack {
                    if card.entityCard?.canRetry == true {
                        Button("Retry") { viewModel.retryDeviceAction(itemId: card.itemId, entityId: memberEntityId) }
                            .disabled(!viewModel.uiState.isConnected)
                    }
                    Button("Dismiss") { viewModel.dismissDeviceError(itemId: card.itemId, entityId: memberEntityId) }
                }.frame(minHeight: 44)
            }
        }
        .foregroundStyle(.secondary)
        .onChange(of: message) { _, message in
            if !message.isEmpty { AccessibilityNotification.Announcement(message).post() }
        }
    }
}

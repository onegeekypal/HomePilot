import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct DashboardCommandFeedbackView: View {
    let card: DashboardCard
    @StateViewModel var viewModel: DashboardViewModel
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
        VStack(alignment: .leading, spacing: Theme.Space.x4) {
            if !viewModel.pageState.isConnected {
                Label("Offline", systemImage: "wifi.slash").font(.hpCaption)
            } else if !message.isEmpty {
                Label(message, systemImage: card.actionStatus == .pending ? "clock" : "exclamationmark.circle")
                    .font(.hpCaption).accessibilityLabel(message)
            }
            if detailed, let error = card.actionError {
                Text(error).font(.subheadline)
                HStack {
                    if card.entityCard?.canRetry == true {
                        Button("Retry") { viewModel.retryAction(itemId: card.itemId) }
                            .disabled(!viewModel.pageState.isConnected)
                    }
                    Button("Dismiss") { viewModel.dismissActionError(itemId: card.itemId) }
                }.frame(minHeight: 44)
            }
        }
        .foregroundStyle(Color.hpTextSecondary)
        .onChange(of: message) { _, message in
            if !message.isEmpty { AccessibilityNotification.Announcement(message).post() }
        }
    }
}

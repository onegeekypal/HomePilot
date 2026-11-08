import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct AgendaSyncStatusView: View {
    let state: AgendaSyncState
    let lastSyncedAt: String?
    let error: String?
    let onRetry: () -> Void

    private var message: String? {
        switch state {
        case .loadingCache:
            return "Loading saved agenda..."
        case .showingCachedData:
            return lastSyncedAt.map { "Showing saved agenda · \($0)" } ?? "Showing saved agenda"
        case .refreshing:
            return lastSyncedAt.map { "Updating agenda... · \($0)" } ?? "Updating agenda..."
        case .refreshFailed:
            return error ?? "Could not update agenda"
        case .refreshed:
            return lastSyncedAt
        default:
            return nil
        }
    }

    private var isError: Bool { state == .refreshFailed }
    private var isLoading: Bool { state == .loadingCache || state == .refreshing }

    var body: some View {
        if let message {
            HStack(spacing: 8) {
                if isLoading {
                    ProgressView()
                        .controlSize(.mini)
                } else {
                    Image(systemName: isError ? "exclamationmark.triangle.fill" : "checkmark.circle.fill")
                        .font(.caption)
                        .foregroundStyle(isError ? Color.orange : Color.secondary)
                }

                Text(message)
                    .font(.caption)
                    .foregroundStyle(isError ? Color.orange : Color.secondary)
                    .lineLimit(1)

                Spacer(minLength: 8)

                if isError {
                    Button("Retry", action: onRetry)
                        .font(.caption.weight(.semibold))
                }
            }
            .padding(.horizontal, 12)
            .padding(.vertical, 6)
            .background(isError ? Color.orange.opacity(0.10) : Color(uiColor: .secondarySystemBackground))
            Divider()
        }
    }
}

#Preview("Agenda sync error") {
    AgendaSyncStatusView(
        state: .refreshFailed,
        lastSyncedAt: nil,
        error: "Home Assistant is unavailable.",
        onRetry: {}
    )
}

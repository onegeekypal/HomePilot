import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct AgendaSyncStatusView: View {
    let state: AgendaSyncState
    let lastSyncedAt: String?
    let error: String?
    let onRetry: () -> Void

    /// Only a failure gets a line of text. Loading and refreshing happen on every page
    /// change, so they show as a fixed-size spinner in the header (`isSyncing`) instead;
    /// a line that appears and disappears would make the whole screen jump.
    private var message: String? {
        guard state == .refreshFailed else { return nil }
        let saved = lastSyncedAt.map { " Showing the saved agenda · \($0)." } ?? ""
        return (error ?? "Couldn't update the agenda.") + saved
    }

    private var isError: Bool { state == .refreshFailed }

    static func isSyncing(_ state: AgendaSyncState) -> Bool {
        state == .loadingCache || state == .refreshing
    }

    /// One quiet line of text under the header title.
    var body: some View {
        if let message {
            HStack(spacing: Theme.Space.x8) {
                Image(systemName: "exclamationmark.triangle.fill")
                    .accessibilityHidden(true)

                Text(message)
                    .lineLimit(1)

                if isError {
                    Button("Retry", action: onRetry)
                        .fontWeight(.semibold)
                        .buttonStyle(.borderless)
                        .frame(minHeight: 44)
                }
            }
            .font(.hpFootnote)
            .foregroundStyle(isError ? AgendaDesign.overdue : Color.hpTextSecondary)
            .accessibilityElement(children: .combine)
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

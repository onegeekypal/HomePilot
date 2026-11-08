import SwiftUI
import shared

struct DashboardConnectionBanner: View {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    let connectionState: ConnectionState
    let reconnect: () -> Void

    var body: some View {
        HStack(spacing: DashboardDesign.spaceS) {
            Group {
                if isConnecting {
                    ProgressView()
                        .controlSize(.small)
                        .tint(statusColor)
                        .transition(statusTransition)
                } else {
                    Image(systemName: "wifi.slash")
                        .font(.footnote.bold())
                        .foregroundStyle(statusColor)
                        .transition(statusTransition)
                }
            }
            .accessibilityHidden(true)

            Text(title)
                .font(.subheadline.bold())
                .contentTransition(.opacity)
                .accessibilityLabel(accessibilityTitle)
                .accessibilityIdentifier("dashboardConnectionBanner")

            if isOffline {
                Divider()
                    .frame(height: DashboardDesign.spaceM)

                Button("Retry now", systemImage: "arrow.clockwise", action: reconnect)
                    .labelStyle(.iconOnly)
                    .buttonStyle(.plain)
                    .frame(width: 44, height: 44)
                    .accessibilityIdentifier("dashboardReconnect")
                    .transition(.opacity)
            }
        }
        .padding(.leading, DashboardDesign.spaceM)
        .padding(.trailing, isOffline ? DashboardDesign.spaceXS : DashboardDesign.spaceM)
        .frame(minHeight: 44)
        .fixedSize(horizontal: true, vertical: false)
        .glassEffect(.regular, in: .capsule)
        .frame(maxWidth: .infinity, alignment: .center)
        .animation(
            reduceMotion ? .easeOut(duration: 0.12) : .snappy(duration: 0.24),
            value: title
        )
    }

    private var isConnecting: Bool {
        connectionState is ConnectionState.Connecting || connectionState is ConnectionState.DataLoading
    }

    private var isOffline: Bool {
        connectionState is ConnectionState.Disconnected || connectionState is ConnectionState.Error
    }

    private var title: String {
        switch connectionState {
        case is ConnectionState.Connecting:
            "Connecting…"
        case is ConnectionState.DataLoading:
            "Syncing…"
        default:
            "Offline"
        }
    }

    private var accessibilityTitle: String {
        switch connectionState {
        case is ConnectionState.Connecting:
            "Connecting to Home Assistant"
        case is ConnectionState.DataLoading:
            "Connected, syncing data"
        default:
            "Offline. Showing saved dashboard. Controls unavailable."
        }
    }

    private var statusColor: Color {
        isOffline ? .orange : .secondary
    }

    private var statusTransition: AnyTransition {
        reduceMotion ? .opacity : .scale(scale: 0.82).combined(with: .opacity)
    }
}

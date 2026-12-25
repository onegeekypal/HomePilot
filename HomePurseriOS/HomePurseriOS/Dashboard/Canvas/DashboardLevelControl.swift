import SwiftUI

/// Native accessibility, local gesture preview, one command on horizontal release.
struct DashboardLevelControl: View {
    let title: String
    let value: Double?
    var step: Double = 1
    let tint: Color
    let commit: (Double) -> Void
    @Environment(\.isEnabled) private var isEnabled
    @GestureState private var drag: (value: Double?, horizontal: Bool?) = (nil, nil)

    var body: some View {
        GeometryReader { geometry in
            let displayed = drag.value ?? value
            ZStack(alignment: .leading) {
                RoundedRectangle(cornerRadius: Theme.Radius.lg).fill(tint.opacity(0.10))
                RoundedRectangle(cornerRadius: Theme.Radius.lg)
                    .fill(tint.opacity(0.28))
                    .frame(width: geometry.size.width * (displayed ?? 0) / 100)
                HStack {
                    Text(title)
                    Spacer(minLength: Theme.Space.x4)
                    Text(displayed.map { "\(Int($0.rounded()))%" } ?? "—").monospacedDigit()
                }
                .font(.hpLabel)
                .foregroundStyle(Color.hpText)
                .padding(.horizontal, Theme.Space.x12)
                .accessibilityHidden(true)
            }
            .contentShape(RoundedRectangle(cornerRadius: Theme.Radius.lg))
            .simultaneousGesture(
                DragGesture(minimumDistance: 12)
                    .updating($drag) { gesture, state, _ in
                        if state.horizontal == nil { state.horizontal = abs(gesture.translation.width) > abs(gesture.translation.height) }
                        guard isEnabled, state.horizontal == true else { return }
                        state.value = snapped(gesture.location.x / max(1, geometry.size.width) * 100)
                    }
                    .onEnded { gesture in
                        guard isEnabled, drag.horizontal == true else { return }
                        commit(snapped(gesture.location.x / max(1, geometry.size.width) * 100))
                    }
            )
        }
        .frame(height: 52)
        .foregroundStyle(tint)
        .opacity(isEnabled ? 1 : 0.5)
        .accessibilityElement()
        .accessibilityLabel(title)
        .accessibilityValue(value.map { "\(Int($0.rounded())) percent" } ?? "Unknown")
        .accessibilityAdjustableAction { direction in
            guard isEnabled, let value else { return }
            switch direction {
            case .increment: commit(snapped(value + step))
            case .decrement: commit(snapped(value - step))
            @unknown default: break
            }
        }
    }

    private func snapped(_ value: Double) -> Double {
        min(100, max(0, (value / max(1, step)).rounded() * max(1, step)))
    }
}

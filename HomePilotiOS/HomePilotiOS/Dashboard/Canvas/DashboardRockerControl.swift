import SwiftUI

struct DashboardRockerControl: View {
    let isOn: Bool
    var showsState = true
    let tint: Color
    let action: () -> Void
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.isEnabled) private var isEnabled

    var body: some View {
        Button(action: action) {
            HStack {
                if showsState { Text(isOn ? "On" : "Off").font(.title2.bold()) }
                Spacer()
                Capsule().fill(tint.opacity(isOn ? 0.85 : 0.15))
                    .frame(width: 78, height: 44)
                    .overlay(alignment: isOn ? .trailing : .leading) {
                        Circle().fill(.background).frame(width: 36, height: 36).padding(Theme.Space.x4)
                    }
                    .animation(reduceMotion ? nil : .easeInOut(duration: 0.18), value: isOn)
            }
            .padding(Theme.Space.x12)
            .foregroundStyle(tint)
            .background(tint.opacity(0.12), in: RoundedRectangle(cornerRadius: Theme.Radius.lg))
            .contentShape(RoundedRectangle(cornerRadius: Theme.Radius.lg))
        }
        .buttonStyle(.plain)
        .opacity(isEnabled ? 1 : 0.5)
        .accessibilityLabel(isOn ? "Turn off" : "Turn on")
        .accessibilityValue(isOn ? "On" : "Off")
    }
}

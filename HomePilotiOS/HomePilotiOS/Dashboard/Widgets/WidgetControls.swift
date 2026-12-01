import SwiftUI

/// Colours a widget's contents use on its current fill, so controls read on both quiet and filled tiles.
struct WidgetPalette {
    let isFilled: Bool
    let tint: Color

    var primary: Color { isFilled ? Color.black.opacity(0.86) : Color.primary }
    var secondary: Color { isFilled ? Color.black.opacity(0.58) : Color.secondary }
    var track: Color { isFilled ? Color.black.opacity(0.10) : Color.primary.opacity(0.08) }
    var fill: Color { isFilled ? Color.white.opacity(0.9) : tint.opacity(0.55) }
    var control: Color { isFilled ? Color.black.opacity(0.08) : Color.primary.opacity(0.07) }
}

/// A compact level bar: drag horizontally to set, one command on release. VoiceOver adjusts in steps.
struct WidgetLevelBar: View {
    let label: String
    let value: Double?
    var step: Double = 1
    let palette: WidgetPalette
    var height: CGFloat = 40
    let commit: (Double) -> Void
    @Environment(\.isEnabled) private var isEnabled
    @GestureState private var dragValue: Double?

    var body: some View {
        control.dynamicTypeSize(...DynamicTypeSize.xxxLarge)
    }

    private var control: some View {
        GeometryReader { geometry in
            let shown = dragValue ?? value ?? 0
            ZStack(alignment: .leading) {
                Capsule().fill(palette.track)
                Capsule()
                    .fill(palette.fill)
                    .frame(width: max(height, geometry.size.width * shown / 100))
                    .opacity(value == nil ? 0 : 1)
                Text(value == nil ? "—" : "\(Int(shown.rounded()))%")
                    .font(.footnote.weight(.semibold).monospacedDigit())
                    .foregroundStyle(palette.primary)
                    .padding(.horizontal, 14)
                    .accessibilityHidden(true)
            }
            .contentShape(Capsule())
            .gesture(
                DragGesture(minimumDistance: 6)
                    .updating($dragValue) { gesture, state, _ in
                        guard isEnabled else { return }
                        state = snapped(gesture.location.x / max(1, geometry.size.width) * 100)
                    }
                    .onEnded { gesture in
                        guard isEnabled else { return }
                        commit(snapped(gesture.location.x / max(1, geometry.size.width) * 100))
                    }
            )
        }
        .frame(height: height)
        .opacity(isEnabled ? 1 : 0.55)
        .accessibilityElement()
        .accessibilityLabel(label)
        .accessibilityValue(value.map { "\(Int($0.rounded())) percent" } ?? "Unknown")
        .accessibilityAdjustableAction { direction in
            guard isEnabled, let value else { return }
            switch direction {
            case .increment: commit(snapped(value + max(step, 10)))
            case .decrement: commit(snapped(value - max(step, 10)))
            @unknown default: break
            }
        }
    }

    private func snapped(_ raw: Double) -> Double {
        let unit = max(1, step)
        return min(100, max(0, (raw / unit).rounded() * unit))
    }
}

/// − value + in one capsule. Used for target temperature.
struct WidgetStepper: View {
    let label: String
    let value: Double?
    let unit: String
    let minimum: Double?
    let maximum: Double?
    let step: Double
    let palette: WidgetPalette
    var valueFont: Font = .headline
    let commit: (Double) -> Void

    var body: some View {
        control.dynamicTypeSize(...DynamicTypeSize.xxxLarge)
    }

    private var control: some View {
        HStack(spacing: 0) {
            button("Lower \(label)", icon: "minus", delta: -step, disabled: !canChange(-step))
            Text(value.map { "\($0.formatted())\(unit)" } ?? "—")
                .font(valueFont.monospacedDigit())
                .foregroundStyle(palette.primary)
                .lineLimit(1)
                .minimumScaleFactor(0.7)
                .frame(maxWidth: .infinity)
                .accessibilityHidden(true)
            button("Raise \(label)", icon: "plus", delta: step, disabled: !canChange(step))
        }
        .frame(height: 40)
        .background(palette.control, in: Capsule())
        .accessibilityElement(children: .contain)
        .accessibilityLabel("\(label), \(value.map { $0.formatted() } ?? "unavailable")\(unit)")
    }

    private func button(_ title: String, icon: String, delta: Double, disabled: Bool) -> some View {
        Button(title, systemImage: icon) {
            if let value { commit(value + delta) }
        }
        .labelStyle(.iconOnly)
        .font(.body.weight(.semibold))
        .foregroundStyle(palette.primary)
        .frame(width: 44, height: 44)
        .contentShape(Rectangle())
        .buttonStyle(.plain)
        .disabled(disabled)
    }

    private func canChange(_ delta: Double) -> Bool {
        guard let value else { return false }
        let next = value + delta
        return (minimum.map { next >= $0 } ?? true) && (maximum.map { next <= $0 } ?? true)
    }
}

/// A row of round icon buttons, e.g. Open / Stop / Close.
struct WidgetIconButtons: View {
    struct Item: Identifiable {
        let id: String
        let icon: String
        let action: () -> Void
    }

    let items: [Item]
    let palette: WidgetPalette

    var body: some View {
        control.dynamicTypeSize(...DynamicTypeSize.xxxLarge)
    }

    private var control: some View {
        HStack(spacing: 8) {
            ForEach(items) { item in
                Button(item.id, systemImage: item.icon, action: item.action)
                    .labelStyle(.iconOnly)
                    .font(.body.weight(.semibold))
                    .foregroundStyle(palette.primary)
                    .frame(maxWidth: .infinity, minHeight: 40)
                    .background(palette.control, in: Capsule())
                    .contentShape(Capsule())
                    .buttonStyle(.plain)
            }
        }
    }
}

/// A tall level control for Large widgets: the fill rises with brightness or speed.
/// Drag vertically to set; one command on release. VoiceOver adjusts in steps.
struct WidgetLevelSlab: View {
    let label: String
    let value: Double?
    var step: Double = 1
    let palette: WidgetPalette
    let commit: (Double) -> Void
    @Environment(\.isEnabled) private var isEnabled
    @GestureState private var dragValue: Double?

    var body: some View {
        control.dynamicTypeSize(...DynamicTypeSize.xxxLarge)
    }

    private var control: some View {
        GeometryReader { geometry in
            let shown = dragValue ?? value ?? 0
            let height = geometry.size.height
            ZStack(alignment: .bottom) {
                RoundedRectangle(cornerRadius: 16, style: .continuous).fill(palette.track)
                RoundedRectangle(cornerRadius: 16, style: .continuous)
                    .fill(palette.fill)
                    .frame(height: shown <= 0 ? 0 : max(16, height * shown / 100))
                Text(value == nil ? "—" : "\(Int(shown.rounded()))%")
                    .font(.caption.weight(.semibold).monospacedDigit())
                    .foregroundStyle(palette.primary)
                    .lineLimit(1)
                    .minimumScaleFactor(0.7)
                    .frame(maxHeight: .infinity, alignment: .top)
                    .padding(.top, 8)
                    .accessibilityHidden(true)
            }
            .contentShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
            .gesture(
                DragGesture(minimumDistance: 4)
                    .updating($dragValue) { gesture, state, _ in
                        guard isEnabled else { return }
                        state = snapped((1 - gesture.location.y / max(1, height)) * 100)
                    }
                    .onEnded { gesture in
                        guard isEnabled else { return }
                        commit(snapped((1 - gesture.location.y / max(1, height)) * 100))
                    }
            )
        }
        .opacity(isEnabled ? 1 : 0.55)
        .accessibilityElement()
        .accessibilityLabel(label)
        .accessibilityValue(value.map { "\(Int($0.rounded())) percent" } ?? "Unknown")
        .accessibilityAdjustableAction { direction in
            guard isEnabled, let value else { return }
            switch direction {
            case .increment: commit(snapped(value + max(step, 10)))
            case .decrement: commit(snapped(value - max(step, 10)))
            @unknown default: break
            }
        }
    }

    private func snapped(_ raw: Double) -> Double {
        let unit = max(1, step)
        return min(100, max(0, (raw / unit).rounded() * unit))
    }
}

/// A thermostat dial: a 270° arc filled to the target, a dot at the room temperature,
/// the target in the middle and − / + below. Only the buttons send commands.
struct WidgetDial: View {
    let target: Double?
    let current: Double?
    let minimum: Double
    let maximum: Double
    let step: Double
    let unit: String
    let palette: WidgetPalette
    let tint: Color
    var compact = false
    let commit: (Double) -> Void

    private func fraction(_ value: Double) -> Double {
        guard maximum > minimum else { return 0 }
        return min(1, max(0, (value - minimum) / (maximum - minimum)))
    }

    var body: some View {
        control.dynamicTypeSize(...DynamicTypeSize.xxxLarge)
    }

    private var control: some View {
        VStack(spacing: 2) {
            ZStack {
                Circle()
                    .trim(from: 0, to: 0.75)
                    .stroke(palette.track, style: StrokeStyle(lineWidth: 9, lineCap: .round))
                    .rotationEffect(.degrees(135))
                if let target {
                    Circle()
                        .trim(from: 0, to: 0.75 * fraction(target))
                        .stroke(tint, style: StrokeStyle(lineWidth: 9, lineCap: .round))
                        .rotationEffect(.degrees(135))
                }
                if let current {
                    GeometryReader { geometry in
                        let radius = min(geometry.size.width, geometry.size.height) / 2
                        let angle = Angle.degrees(135 + 270 * fraction(current))
                        Circle()
                            .fill(palette.primary)
                            .frame(width: 7, height: 7)
                            .position(
                                x: geometry.size.width / 2 + radius * cos(angle.radians),
                                y: geometry.size.height / 2 + radius * sin(angle.radians)
                            )
                    }
                    .accessibilityHidden(true)
                }
                VStack(spacing: 0) {
                    Text(target.map { "\($0.formatted())\(unit)" } ?? current.map { "\($0.formatted())\(unit)" } ?? "—")
                        .font(.system(size: compact ? 24 : 30, weight: .semibold, design: .rounded).monospacedDigit())
                        .foregroundStyle(palette.primary)
                        .lineLimit(1)
                        .minimumScaleFactor(0.6)
                    if target != nil, let current {
                        Text("Now \(current.formatted())\(unit)")
                            .font(.caption2.monospacedDigit())
                            .foregroundStyle(palette.secondary)
                            .lineLimit(1)
                    }
                }
                .padding(.horizontal, 14)
            }
            .padding(5)
            .aspectRatio(1, contentMode: .fit)
            .accessibilityElement(children: .ignore)
            .accessibilityLabel("Target temperature")
            .accessibilityValue(target.map { "\($0.formatted())\(unit)" } ?? "Unavailable")
            .accessibilityAdjustableAction { direction in
                guard let target else { return }
                commit(direction == .increment ? target + step : target - step)
            }
            if let target {
                HStack {
                    stepButton("Lower target temperature", icon: "minus", next: target - step)
                    Spacer(minLength: 0)
                    stepButton("Raise target temperature", icon: "plus", next: target + step)
                }
                .padding(.top, -26)
            }
        }
    }

    private func stepButton(_ title: String, icon: String, next: Double) -> some View {
        Button(title, systemImage: icon) { commit(next) }
            .labelStyle(.iconOnly)
            .font(.body.weight(.semibold))
            .foregroundStyle(palette.primary)
            .frame(width: 36, height: 36)
            .background(palette.control, in: Circle())
            .frame(width: 44, height: 44)
            .contentShape(Rectangle())
            .buttonStyle(.plain)
            .disabled(next < minimum || next > maximum)
    }
}

/// A window with blind slats lowered to the cover's position (100 = fully open).
struct WidgetBlindVisual: View {
    let position: Double?
    let isOpen: Bool
    let palette: WidgetPalette

    var body: some View {
        GeometryReader { geometry in
            let closed = 1 - (position ?? (isOpen ? 100 : 0)) / 100
            let slats = 7
            ZStack(alignment: .top) {
                RoundedRectangle(cornerRadius: 6, style: .continuous).fill(Color.white.opacity(isOpen ? 0.55 : 0.25))
                VStack(spacing: 2) {
                    ForEach(0..<slats, id: \.self) { _ in
                        Capsule().fill(palette.primary.opacity(0.35)).frame(height: 3)
                    }
                }
                .padding(.horizontal, 4)
                .padding(.top, 4)
                .frame(height: max(8, geometry.size.height * closed), alignment: .top)
                .clipped()
                RoundedRectangle(cornerRadius: 6, style: .continuous)
                    .strokeBorder(palette.primary.opacity(0.35), lineWidth: 1.5)
            }
        }
        .accessibilityHidden(true)
    }
}

/// A capsule toggle for Wide and Large widgets. A separate hit target from the widget body.
struct WidgetSwitch: View {
    let label: String
    let isOn: Bool
    let tint: Color
    let commit: (Bool) -> Void

    var body: some View {
        Toggle(label, isOn: Binding(get: { isOn }, set: { commit($0) }))
            .labelsHidden()
            .tint(tint)
            .frame(minWidth: 51, minHeight: 44)
            .contentShape(Rectangle())
    }
}

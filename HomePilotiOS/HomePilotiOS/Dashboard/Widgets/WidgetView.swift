import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

/// One device as a home-screen-style widget.
///
/// The icon disc is the quick action (toggle, open, lock) and the rest of the widget opens the
/// device's controls; inline controls are their own targets. What each size shows comes from
/// `WidgetSpecs.content`, so every size has fixed slots and nothing stacks or clips.
/// State is shown by fill: an active device is a filled, warm tile; an idle one stays quiet.
struct WidgetView: View {
    let card: DashboardCard
    let size: WidgetSize
    @StateViewModel var viewModel: DashboardViewModel
    /// Gallery and edit mode render widgets that must not send commands.
    var isInteractive = true
    /// The device's room, shown before the state when the widget appears outside that room.
    var roomName: String? = nil
    /// The last 24 hours, for content that draws it.
    var history: WidgetHistory? = nil
    @State var showDetails = false
    @State var confirmUnlock = false
    @Environment(\.dynamicTypeSize) var dynamicTypeSize

    var spec: WidgetSpec { WidgetSpecs.shared.spec(card: card) }
    var content: WidgetContent { WidgetSpecs.shared.content(card: card, size: size) }
    var palette: WidgetPalette { WidgetPalette(isFilled: isFilled, role: card.toneColors) }

    var body: some View {
        contentView
            .padding(size == .mini ? 10 : 12)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
            .background(palette.surface)
            .clipShape(shape)
            .overlay { if !isFilled { shape.strokeBorder(Color.hpOutline, lineWidth: 0.5) } }
            .contentShape(shape)
            .onTapGesture { if isInteractive { showDetails = true } }
            .animation(.easeOut(duration: 0.2), value: isFilled)
            .accessibilityElement(children: .contain)
            .accessibilityLabel(card.semanticTitle)
            .accessibilityValue(stateText)
            .accessibilityAction(named: "Details") { if isInteractive { showDetails = true } }
            .accessibilityIdentifier("widget_\(card.itemId)")
            .sheet(isPresented: $showDetails) {
                DeviceDetailSheet(card: card, viewModel: viewModel)
            }
            .alert("Unlock \(card.semanticTitle)?", isPresented: $confirmUnlock) {
                Button("Cancel", role: .cancel) {}
                Button("Unlock", role: .destructive) {
                    if canCommand { viewModel.setPower(itemId: card.itemId, on: false) }
                }
            }
    }

    // MARK: - Shared parts

    /// Name over one state line. The name may take two lines only when nothing else needs the room.
    func identity(nameFont: Font = Font.hpLabel, nameLines: Int = 2) -> some View {
        // Larger text makes rows taller, so a name may use a second line there.
        let nameLines = dynamicTypeSize.isAccessibilitySize ? max(2, nameLines) : nameLines
        return VStack(alignment: .leading, spacing: 1) {
            Text(title)
                .font(nameFont)
                .foregroundStyle(palette.primary)
                .lineLimit(nameLines)
                .minimumScaleFactor(0.85)
                .multilineTextAlignment(.leading)
                .fixedSize(horizontal: false, vertical: true)
            stateLine
        }
    }

    /// "On · 2 h · Kitchen": state first so it survives truncation, then duration and room.
    var stateLine: some View {
        TimelineView(.periodic(from: .now, by: 60)) { context in
            Text(stateLineText(at: context.date))
                .font(.hpFootnote)
                .foregroundStyle(card.actionStatus == .failed ? Color.hpAttentionText : palette.secondary)
                .lineLimit(1)
                .minimumScaleFactor(0.85)
        }
    }

    func stateLineText(at date: Date) -> String {
        var parts = [visibleStateText]
        if card.actionStatus == .idle, showsDuration, let since = card.widgetChangedAt {
            parts.append(Self.duration(from: since, to: date))
        }
        if let roomName, !roomName.isEmpty { parts.append(roomName) }
        return parts.joined(separator: " · ")
    }

    /// The icon disc. When the device has a one-tap action, the disc is that button.
    @ViewBuilder func icon(diameter: CGFloat) -> some View {
        let disc = ZStack {
            Circle().fill(isFilled ? palette.role.glyph : palette.control)
            if card.actionStatus == .pending {
                ProgressView().controlSize(.small).tint(isFilled ? Color.hpOnGlyph : .hpTextSecondary)
            } else {
                Image(systemName: card.widgetSymbol)
                    .font(.system(size: diameter * 0.45, weight: .semibold))
                    .foregroundStyle(isFilled ? Color.hpOnGlyph : palette.role.glyph)
                    .contentTransition(.symbolEffect(.replace))
            }
        }
        .frame(width: diameter, height: diameter)
        .overlay(alignment: .topTrailing) {
            if card.actionStatus == .failed {
                Image(systemName: "exclamationmark.circle.fill")
                    .font(.system(size: diameter * 0.32))
                    .foregroundStyle(Color.hpOnGlyph, Color.hpAttentionGlyph)
                    .offset(x: 4, y: -4)
            }
        }

        if let action = spec.quickAction {
            Button {
                perform(action)
            } label: {
                disc.frame(minWidth: 44, minHeight: 44, alignment: .topLeading).contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .disabled(!canCommand)
            .accessibilityLabel(action.label)
            .accessibilityValue(stateText)
            .accessibilityIdentifier("widgetQuickAction_\(card.itemId)")
        } else {
            disc.accessibilityHidden(true)
        }
    }

    /// The reading as large text: "21.5 °C", "64 %".
    func readingText(_ style: Font.TextStyle) -> some View {
        Text(readingValue)
            .font(.system(style, design: .rounded).weight(.semibold).monospacedDigit())
            .foregroundStyle(palette.primary)
            .lineLimit(1)
            .minimumScaleFactor(0.6)
    }

    var readingValue: String {
        if card.kind == .climate {
            let climate = card.entityCard?.climate
            return (climate?.current ?? climate?.target).map { "\($0.doubleValue.formatted())°" } ?? "—"
        }
        guard let value = card.value?.doubleValue else { return card.dashboardStateLabel }
        return "\(value.formatted())\(card.unit.map { $0 == "%" || $0.hasPrefix("°") ? $0 : " \($0)" } ?? "")"
    }

    /// 24-hour low and high under a graph.
    func lowHigh(_ history: WidgetHistory?) -> some View {
        HStack {
            if let low = history?.min?.doubleValue, let high = history?.max?.doubleValue {
                Text("Low \(low.formatted(.number.precision(.fractionLength(0...1))))")
                Spacer(minLength: 4)
                Text("High \(high.formatted(.number.precision(.fractionLength(0...1))))")
            } else {
                Text("Last 24 hours")
            }
        }
        .font(.hpCaption2.monospacedDigit())
        .foregroundStyle(palette.secondary)
        .lineLimit(1)
    }

    // MARK: - State

    var shape: RoundedRectangle {
        RoundedRectangle(cornerRadius: Theme.Radius.lg, style: .continuous)
    }

    var isFilled: Bool { card.tone().filled }

    var title: String { card.title.isEmpty ? card.semanticTitle : card.title }

    var canCommand: Bool {
        isInteractive && viewModel.pageState.isConnected && !viewModel.pageState.isEditing && card.actionStatus != .pending
    }

    func perform(_ action: DashboardCardActionDescriptor) {
        guard canCommand else { return }
        if action.requiresConfirmation {
            confirmUnlock = true
        } else {
            viewModel.primaryAction(itemId: card.itemId)
        }
    }

    /// The one state line, e.g. "On · 72%", "Heating · now 19.5°", "Closed".
    /// When a level control is visible it already shows the percentage, so the line drops it.
    var stateText: String {
        if card.actionStatus == .failed { return card.actionError ?? "Didn't respond" }
        if card.actionStatus == .pending { return "Updating…" }
        if !viewModel.pageState.isConnected && isInteractive { return "Offline" }
        return [.levelbar, .slab].contains(content) ? card.widgetStateTextWithoutLevel : card.widgetStateText
    }

    var visibleStateText: String { card.actionStatus == .failed ? "Failed" : stateText }

    var shortStateText: String {
        if card.actionStatus == .failed { return "Failed" }
        if card.actionStatus == .pending { return "…" }
        return card.widgetShortStateText
    }

    /// Switches and contacts say how long they have been in this state.
    private var showsDuration: Bool {
        switch card.kind {
        case .toggle, .binarysensor: return true
        case .light: return content == .switch_ || content == .label
        default: return false
        }
    }

    static func duration(from start: Date, to now: Date) -> String {
        let minutes = max(0, Int(now.timeIntervalSince(start) / 60))
        if minutes < 1 { return "now" }
        if minutes < 60 { return "\(minutes) min" }
        let hours = minutes / 60
        if hours < 24 { return "\(hours) h" }
        return start.formatted(.dateTime.day().month(.abbreviated))
    }
}

// MARK: - Card presentation helpers

extension DashboardCard {
    /// When the device last changed state, if Home Assistant reported it.
    var widgetChangedAt: Date? {
        entityCard?.changedAtEpochSeconds.map { Date(timeIntervalSince1970: TimeInterval($0.int64Value)) }
    }

    /// The light's current colour, for the swatch on colour-capable lights.
    var widgetLightColor: Color? {
        guard kind == .light, isOn?.boolValue == true, let light = entityCard?.light, light.supportsColor || light.supportsTemperature else {
            return nil
        }
        if light.colorMode == "hs" || light.colorMode == "xy" || light.colorMode == "rgb",
           let hue = light.hue?.doubleValue, let saturation = light.saturation?.doubleValue {
            return .bulb(hue: hue, saturation: saturation)
        }
        if let kelvin = light.kelvin?.doubleValue { return .bulb(kelvin: kelvin) }
        return nil
    }

    /// The state line when a level control shows the percentage: "On", "Opening", "Off".
    var widgetStateTextWithoutLevel: String {
        switch kind {
        case .light, .fan:
            guard let on = isOn?.boolValue else { return dashboardStateLabel }
            return on ? "On" : "Off"
        default:
            return dashboardStateLabel
        }
    }

    var widgetSymbol: String {
        if kind == .light { return isOn?.boolValue == true ? "lightbulb.fill" : "lightbulb" }
        if kind == .lock {
            switch entityCard?.reportedState {
            case "locked": return "lock.fill"
            case "unlocked": return "lock.open.fill"
            default: return "exclamationmark.lock.fill"
            }
        }
        if kind == .climate { return "thermometer.medium" }
        if kind == .cover { return (percentage?.intValue ?? 0) > 0 || entityCard?.reportedState == "open" ? "blinds.horizontal.open" : "blinds.horizontal.closed" }
        if kind == .sensor {
            switch entityCard?.deviceClass {
            case "temperature": return "thermometer.medium"
            case "humidity": return "humidity.fill"
            case "battery": return "battery.75percent"
            case "power", "energy": return "bolt.fill"
            case "illuminance": return "sun.max.fill"
            case "carbon_dioxide", "pm25": return "aqi.medium"
            default: return "gauge.with.dots.needle.50percent"
            }
        }
        return dashboardIconName
    }

    /// The full state line for Small, Wide, Large and Hero widgets.
    var widgetStateText: String {
        switch kind {
        case .light, .fan:
            guard let on = isOn?.boolValue else { return dashboardStateLabel }
            if on, let percent = percentage?.intValue { return "On · \(percent)%" }
            return on ? "On" : "Off"
        case .cover:
            if let percent = percentage?.intValue, percent > 0, percent < 100 { return "\(dashboardStateLabel) · \(percent)%" }
            return dashboardStateLabel
        case .climate:
            // What it is doing beats what it is set to: "Heating" over "Heat"; then the target.
            let mode = entityCard?.climate?.activity.map { $0.replacingOccurrences(of: "_", with: " ").capitalized }
                ?? dashboardStateLabel
            if let target = entityCard?.climate?.target?.doubleValue { return "\(mode) · to \(target.formatted())°" }
            return mode
        case .sensor:
            guard let value = value?.doubleValue else { return dashboardStateLabel }
            return "\(value.formatted())\(unit.map { " \($0)" } ?? "")"
        default:
            return dashboardStateLabel
        }
    }

    /// The compact value for Mini widgets: "72%", "21.5°", "Locked", "Open".
    var widgetShortStateText: String {
        switch kind {
        case .light, .fan:
            if isOn?.boolValue == true, let percent = percentage?.intValue { return "\(percent)%" }
            return isOn?.boolValue == true ? "On" : "Off"
        case .climate:
            return entityCard?.climate?.target.map { "\($0.doubleValue.formatted())°" } ?? dashboardStateLabel
        case .sensor:
            guard let value = value?.doubleValue else { return dashboardStateLabel }
            return "\(value.formatted())\(unit ?? "")"
        default:
            return dashboardStateLabel
        }
    }
}

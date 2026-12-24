import SwiftUI
import shared

/// The layout for each `WidgetContent`. Every layout has fixed slots for its size:
/// Mini is icon and value, Small is icon and two lines, Wide puts a control or graph on the
/// right, Large is a header over one hero visual, Hero adds a graph or secondary controls.
extension WidgetView {
    @ViewBuilder var contentView: some View {
        switch content {
        case .badge: badge
        case .reading: reading
        case .levelbar: levelBar
        case .coverbar: coverBar
        case .switch_: switchRow
        case .stepper: stepperRow
        case .lockbutton: lockRow
        case .sparkline: sparklineRow
        case .timeline: timelineRow
        case .slab: slab
        case .blindvisual: blind
        case .dial: dial
        case .lockpad: lockPad
        case .valuegraph: valueGraph
        case .dialgraph: dialGraph
        case .chart: chart
        default: label
        }
    }

    // MARK: Mini and Small

    /// Icon, the value, and the name on one line.
    private var badge: some View {
        VStack(alignment: .leading, spacing: 2) {
            icon(diameter: 30)
            Spacer(minLength: 2)
            Text(shortStateText)
                .font(.hpLabel.monospacedDigit())
                .foregroundStyle(palette.primary)
                .lineLimit(1)
                .minimumScaleFactor(0.75)
            Text(title)
                .font(.hpCaption2)
                .foregroundStyle(palette.secondary)
                .lineLimit(1)
                .minimumScaleFactor(0.75)
        }
    }

    /// The standard tile: icon beside the name and one state line. Larger sizes of kinds with
    /// nothing more to show use it too, with the name given more room.
    private var label: some View {
        Group {
            if size == .large || size == .hero {
                VStack(alignment: .leading, spacing: Theme.Space.x8) {
                    icon(diameter: 44)
                    Spacer(minLength: 0)
                    identity(nameFont: .hpHeadline, nameLines: 3)
                }
            } else {
                HStack(alignment: .center, spacing: Theme.Space.x12) {
                    icon(diameter: 40)
                    identity(nameLines: roomName == nil ? 2 : 1)
                    Spacer(minLength: 0)
                }
                .frame(maxHeight: .infinity)
            }
        }
    }

    /// A reading first: the value large, the name under it.
    private var reading: some View {
        VStack(alignment: .leading, spacing: 0) {
            HStack(spacing: Theme.Space.x4) {
                Image(systemName: card.widgetSymbol)
                    .font(.hpFootnote.weight(.semibold))
                    .foregroundStyle(palette.accent)
                    .accessibilityHidden(true)
                Text(title)
                    .font(.hpFootnote.weight(.medium))
                    .foregroundStyle(palette.secondary)
                    .lineLimit(1)
                    .minimumScaleFactor(0.85)
            }
            Spacer(minLength: 0)
            HStack(alignment: .lastTextBaseline, spacing: Theme.Space.x8) {
                readingText(.title)
                if card.kind == .climate {
                    Text(climateActivity)
                        .font(.hpCaption)
                        .foregroundStyle(palette.secondary)
                        .lineLimit(1)
                        .minimumScaleFactor(0.8)
                } else if let roomName {
                    Text(roomName)
                        .font(.hpCaption)
                        .foregroundStyle(palette.secondary)
                        .lineLimit(1)
                }
            }
        }
    }

    // MARK: Wide

    private func wideRow(@ViewBuilder trailing: () -> some View) -> some View {
        HStack(alignment: .center, spacing: Theme.Space.x12) {
            icon(diameter: 40)
            identity(nameLines: 1)
                .frame(minWidth: 84, maxWidth: .infinity, alignment: .leading)
            trailing()
        }
        .frame(maxHeight: .infinity)
    }

    private var levelLabel: String {
        card.kind == .fan ? "Speed" : card.kind == .cover ? "Position" : "Brightness"
    }

    private var levelValue: Double? {
        card.percentage?.doubleValue ?? (card.isOn?.boolValue == false ? 0 : nil)
    }

    private var levelStep: Double {
        card.kind == .fan ? max(1, card.entityCard?.speedStep ?? 1) : 1
    }

    private func setLevel(_ value: Double) {
        if canCommand { viewModel.setPercentage(itemId: card.itemId, value: Int32(value.rounded())) }
    }

    /// Identity and a brightness or speed bar; colour lights show their colour as a dot.
    private var levelBar: some View {
        wideRow {
            HStack(spacing: Theme.Space.x8) {
                if let color = card.widgetLightColor {
                    swatch(color, diameter: 22)
                }
                WidgetLevelBar(label: levelLabel, value: levelValue, step: levelStep, palette: palette, height: 40, commit: setLevel)
                    .frame(minWidth: 120, maxWidth: 170)
                    .disabled(!canCommand)
            }
        }
    }

    /// Identity with a thin position track, then open, stop and close.
    private var coverBar: some View {
        HStack(alignment: .center, spacing: Theme.Space.x12) {
            icon(diameter: 40)
            VStack(alignment: .leading, spacing: Theme.Space.x4) {
                identity(nameLines: 1)
                if let position = card.percentage?.doubleValue {
                    GeometryReader { geometry in
                        ZStack(alignment: .leading) {
                            Capsule().fill(palette.track)
                            Capsule().fill(palette.accent).frame(width: max(4, geometry.size.width * position / 100))
                        }
                    }
                    .frame(height: 4)
                    .accessibilityHidden(true)
                }
            }
            .frame(minWidth: 84, maxWidth: .infinity, alignment: .leading)
            coverButtons(vertical: false)
                .frame(minWidth: 130, maxWidth: 150)
        }
        .frame(maxHeight: .infinity)
    }

    /// Identity with how long it has been on or off, and a switch.
    private var switchRow: some View {
        Group {
            if size == .large || size == .hero {
                VStack(alignment: .leading, spacing: Theme.Space.x8) {
                    HStack(alignment: .top) {
                        icon(diameter: 44)
                        Spacer(minLength: 0)
                        powerSwitch
                    }
                    Spacer(minLength: 0)
                    identity(nameFont: .hpHeadline, nameLines: 2)
                }
            } else {
                wideRow { powerSwitch }
            }
        }
    }

    private var powerSwitch: some View {
        WidgetSwitch(label: title, isOn: card.isOn?.boolValue == true, tint: palette.role.glyph) { on in
            if canCommand { viewModel.setPower(itemId: card.itemId, on: on) }
        }
        .disabled(!canCommand)
    }

    /// The room reading and the target stepper.
    private var stepperRow: some View {
        HStack(alignment: .center, spacing: Theme.Space.x12) {
            icon(diameter: 40)
            VStack(alignment: .leading, spacing: 0) {
                Text(title)
                    .font(Font.hpLabel)
                    .foregroundStyle(palette.primary)
                    .lineLimit(1)
                stateLine
            }
            .frame(minWidth: 84, maxWidth: .infinity, alignment: .leading)
            if let climate = card.entityCard?.climate, climate.supportsTarget, climate.target != nil {
                WidgetStepper(
                    label: "Target temperature",
                    value: climate.target?.doubleValue,
                    unit: "°",
                    minimum: climate.minimum?.doubleValue,
                    maximum: climate.maximum?.doubleValue,
                    step: climate.step,
                    palette: palette,
                    valueFont: .hpHeadline
                ) { value in
                    if canCommand { viewModel.setTargetTemperature(itemId: card.itemId, value: value) }
                }
                .frame(minWidth: 130, maxWidth: 160)
                .disabled(!canCommand)
            }
        }
        .frame(maxHeight: .infinity)
    }

    /// Lock state and a Lock or Unlock button. Unlocking always asks first.
    private var lockRow: some View {
        wideRow {
            lockButton
                .frame(minWidth: 110, maxWidth: 130)
        }
    }

    private var lockButton: some View {
        lockButtonContent.dynamicTypeSize(...DynamicTypeSize.xxxLarge)
    }

    @ViewBuilder private var lockButtonContent: some View {
        if let action = spec.quickAction {
            Button {
                perform(action)
            } label: {
                Label(action.label, systemImage: action.label == "Unlock" ? "lock.open" : "lock.fill")
                    .font(.hpLabel)
                    .frame(maxWidth: .infinity, minHeight: 40)
                    .foregroundStyle(palette.primary)
                    .background(palette.control, in: Capsule())
            }
            .buttonStyle(.plain)
            .disabled(!canCommand)
            .accessibilityIdentifier("widgetLock_\(card.itemId)")
        }
    }

    /// The reading and its last 24 hours.
    private var sparklineRow: some View {
        HStack(alignment: .center, spacing: Theme.Space.x12) {
            VStack(alignment: .leading, spacing: 2) {
                HStack(spacing: Theme.Space.x4) {
                    Image(systemName: card.widgetSymbol)
                        .font(.hpFootnote.weight(.semibold))
                        .foregroundStyle(palette.accent)
                        .accessibilityHidden(true)
                    Text(roomName.map { "\($0) · \(title)" } ?? title)
                        .font(.hpFootnote.weight(.medium))
                        .foregroundStyle(palette.secondary)
                        .lineLimit(1)
                }
                readingText(.title)
            }
            .frame(minWidth: 100, alignment: .leading)
            .layoutPriority(1)
            WidgetSparkline(history: history, tint: palette.accent, palette: palette, unit: sparklineUnit)
                .frame(maxWidth: .infinity, maxHeight: 52)
        }
        .frame(maxHeight: .infinity)
    }

    /// State with how long, over the last 24 hours as an on/off strip.
    private var timelineRow: some View {
        HStack(alignment: .center, spacing: Theme.Space.x12) {
            icon(diameter: 40)
            identity(nameLines: 1)
                .frame(minWidth: 84, maxWidth: .infinity, alignment: .leading)
            WidgetTimeline(history: history, tint: palette.accent, palette: palette)
                .frame(minWidth: 120, maxWidth: 150)
        }
        .frame(maxHeight: .infinity)
    }

    // MARK: Large

    /// Identity on the left; a tall brightness or speed slab on the right.
    private var slab: some View {
        HStack(alignment: .top, spacing: Theme.Space.x12) {
            VStack(alignment: .leading, spacing: Theme.Space.x8) {
                icon(diameter: 44)
                Spacer(minLength: 0)
                if let color = card.widgetLightColor {
                    Button {
                        if isInteractive { showDetails = true }
                    } label: {
                        swatch(color, diameter: 26)
                            .frame(minWidth: 44, minHeight: 32, alignment: .leading)
                            .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel("Colour")
                }
                identity(nameFont: .hpHeadline, nameLines: 2)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            WidgetLevelSlab(label: levelLabel, value: levelValue, step: levelStep, palette: palette, commit: setLevel)
                .frame(width: 52)
                .disabled(!canCommand)
        }
    }

    /// A blind lowered to the position, the name, then open, stop and close.
    private var blind: some View {
        VStack(alignment: .leading, spacing: Theme.Space.x8) {
            HStack(alignment: .top) {
                icon(diameter: 44)
                Spacer(minLength: 0)
                WidgetBlindVisual(position: card.percentage?.doubleValue, isOpen: card.isOn?.boolValue == true, palette: palette)
                    .frame(width: 46, height: 54)
            }
            Spacer(minLength: 0)
            identity(nameFont: .hpHeadline, nameLines: 1)
            coverButtons(vertical: false)
        }
    }

    /// The thermostat dial with − / +.
    private var dial: some View {
        VStack(alignment: .leading, spacing: 0) {
            dialHeader
            dialControl(compact: true)
                .frame(maxWidth: .infinity, maxHeight: .infinity)
        }
    }

    /// "Heating", "Idle", "Off": what the thermostat is doing, short enough for any size.
    private var climateActivity: String {
        if card.actionStatus != .idle { return visibleStateText }
        return card.entityCard?.climate?.activity.map { $0.replacingOccurrences(of: "_", with: " ").capitalized }
            ?? card.dashboardStateLabel
    }

    private var dialHeader: some View {
        HStack(spacing: Theme.Space.x4) {
            Image(systemName: card.widgetSymbol)
                .font(.hpFootnote.weight(.semibold))
                .foregroundStyle(palette.accent)
                .accessibilityHidden(true)
            Text(title)
                .font(.hpFootnote.weight(.semibold))
                .foregroundStyle(palette.primary)
                .lineLimit(1)
            Spacer(minLength: 4)
            // At accessibility sizes the name needs the width; the dial and modes show the state.
            if !dynamicTypeSize.isAccessibilitySize || card.actionStatus != .idle {
                Text(climateActivity)
                    .font(.hpCaption)
                    .foregroundStyle(card.actionStatus == .failed ? Color.hpAttentionText : palette.secondary)
                    .lineLimit(1)
            }
        }
    }

    @ViewBuilder private func dialControl(compact: Bool) -> some View {
        let climate = card.entityCard?.climate
        WidgetDial(
            target: climate?.supportsTarget == true ? climate?.target?.doubleValue : nil,
            current: climate?.current?.doubleValue,
            minimum: climate?.minimum?.doubleValue ?? 7,
            maximum: climate?.maximum?.doubleValue ?? 30,
            step: climate?.step ?? 0.5,
            unit: "°",
            palette: palette,
            tint: palette.accent,
            compact: compact
        ) { value in
            if canCommand { viewModel.setTargetTemperature(itemId: card.itemId, value: value) }
        }
        .disabled(!canCommand)
    }

    /// A big round lock: the state at a glance and the action in one tap (unlock asks first).
    private var lockPad: some View {
        VStack(alignment: .leading, spacing: Theme.Space.x8) {
            Text(title)
                .font(.hpHeadline)
                .foregroundStyle(palette.primary)
                .lineLimit(1)
            stateLine
            Spacer(minLength: 0)
            HStack {
                Spacer(minLength: 0)
                Button {
                    if let action = spec.quickAction { perform(action) }
                } label: {
                    ZStack {
                        Circle().fill(isFilled ? palette.role.glyph : palette.control)
                        if card.actionStatus == .pending {
                            ProgressView().tint(isFilled ? Color.hpOnGlyph : .hpTextSecondary)
                        } else {
                            Image(systemName: card.widgetSymbol)
                                .font(.largeTitle.weight(.semibold))
                                .foregroundStyle(isFilled ? Color.hpOnGlyph : palette.role.glyph)
                                .contentTransition(.symbolEffect(.replace))
                        }
                    }
                    .frame(width: 84, height: 84)
                }
                .buttonStyle(.plain)
                .disabled(!canCommand || spec.quickAction == nil)
                .accessibilityLabel(spec.quickAction?.label ?? card.dashboardStateLabel)
                .accessibilityIdentifier("widgetQuickAction_\(card.itemId)")
                Spacer(minLength: 0)
            }
            Spacer(minLength: 0)
        }
    }

    /// The reading large, its last 24 hours, and the day's low and high.
    private var valueGraph: some View {
        VStack(alignment: .leading, spacing: Theme.Space.x4) {
            HStack(spacing: Theme.Space.x4) {
                Image(systemName: card.widgetSymbol)
                    .font(.hpFootnote.weight(.semibold))
                    .foregroundStyle(palette.accent)
                    .accessibilityHidden(true)
                Text(roomName.map { "\($0) · \(title)" } ?? title)
                    .font(.hpFootnote.weight(.medium))
                    .foregroundStyle(palette.secondary)
                    .lineLimit(1)
            }
            readingText(.largeTitle)
            WidgetSparkline(history: history, tint: palette.accent, palette: palette, unit: sparklineUnit)
                .frame(maxHeight: .infinity)
            lowHigh(history)
        }
    }

    // MARK: Hero

    /// The dial beside the room's last 24 hours, with the modes underneath.
    private var dialGraph: some View {
        HStack(alignment: .top, spacing: Theme.Space.x16) {
            VStack(alignment: .leading, spacing: 0) {
                dialHeader
                dialControl(compact: false)
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
            }
            .frame(maxWidth: .infinity)
            VStack(alignment: .leading, spacing: Theme.Space.x8) {
                Text("Last 24 hours")
                    .font(.hpCaption)
                    .foregroundStyle(palette.secondary)
                WidgetSparkline(history: history, tint: palette.accent, palette: palette, unit: "°")
                    .frame(maxHeight: .infinity)
                modeButtons
            }
            .frame(maxWidth: .infinity)
        }
    }

    private var modeButtons: some View {
        modeButtonRow.dynamicTypeSize(...DynamicTypeSize.xxxLarge)
    }

    @ViewBuilder private var modeButtonRow: some View {
        let modes = Array(card.modes.prefix(3))
        if modes.count > 1 {
            HStack(spacing: Theme.Space.x8) {
                ForEach(modes, id: \.self) { mode in
                    let selected = card.selectedMode == mode
                    Button(mode.replacingOccurrences(of: "_", with: " ").capitalized) {
                        if canCommand { viewModel.setHvacMode(itemId: card.itemId, mode: mode) }
                    }
                    .font(.hpCaption.weight(.semibold))
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)
                    .foregroundStyle(selected ? Color.hpOnGlyph : palette.primary)
                    .frame(maxWidth: .infinity, minHeight: 32)
                    .background(selected ? palette.role.glyph : palette.control, in: Capsule())
                    .buttonStyle(.plain)
                    .disabled(!canCommand)
                    .accessibilityAddTraits(selected ? .isSelected : [])
                }
            }
        }
    }

    /// A full-width 24-hour chart with labels.
    private var chart: some View {
        HStack(alignment: .top, spacing: Theme.Space.x16) {
            VStack(alignment: .leading, spacing: Theme.Space.x4) {
                icon(diameter: 36)
                Spacer(minLength: 0)
                Text(title)
                    .font(.hpHeadline)
                    .foregroundStyle(palette.primary)
                    .lineLimit(2)
                readingText(.largeTitle)
                lowHigh(history)
            }
            .frame(width: 130, alignment: .leading)
            WidgetSparkline(history: history, tint: palette.accent, palette: palette, showsAxes: true, unit: sparklineUnit)
        }
    }

    // MARK: Parts

    private var sparklineUnit: String {
        card.unit.map { $0.hasPrefix("°") ? "°" : $0 == "%" ? "%" : "" } ?? ""
    }

    private func swatch(_ color: Color, diameter: CGFloat) -> some View {
        Circle()
            .fill(color)
            .overlay(Circle().strokeBorder(Color.hpOutline, lineWidth: 1))
            .frame(width: diameter, height: diameter)
            .accessibilityHidden(true)
    }

    private func coverButtons(vertical: Bool) -> some View {
        var items: [WidgetIconButtons.Item] = []
        let itemId = card.itemId
        let model = viewModel
        if card.entityCard?.canOpen == true {
            items.append(WidgetIconButtons.Item(id: "Open", icon: "arrow.up", action: { model.openCover(itemId: itemId) }))
        }
        if card.entityCard?.canStop == true {
            items.append(WidgetIconButtons.Item(id: "Stop", icon: "pause.fill", action: { model.stopCover(itemId: itemId) }))
        }
        if card.entityCard?.canClose == true {
            items.append(WidgetIconButtons.Item(id: "Close", icon: "arrow.down", action: { model.closeCover(itemId: itemId) }))
        }
        return WidgetIconButtons(items: items, palette: palette)
            .disabled(!canCommand)
    }
}

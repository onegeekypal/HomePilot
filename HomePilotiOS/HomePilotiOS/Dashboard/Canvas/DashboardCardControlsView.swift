import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct DashboardCardControlsView: View {
    let card: DashboardCard
    let size: DashboardCardSize
    @StateViewModel var viewModel: DashboardViewModel
    var memberEntityId: String? = nil
    var inDetails = false
    var primaryOnly = false
    @State private var confirmUnlock = false
    @State private var showColor = false

    private var busy: Bool { card.actionStatus == .pending }
    private var canUnlock: Bool {
        viewModel.uiState.isConnected && !viewModel.uiState.isEditing && !busy &&
            DashboardCardPresentationPolicy.shared.resolve(card: card, size: size).primaryAction?.label == "Unlock"
    }
    private var supportsLightColor: Bool {
        card.entityCard?.light?.supportsColor == true || card.entityCard?.light?.supportsTemperature == true
    }
    private var showLevel: Bool {
        if primaryOnly { return false }
        switch card.kind {
        case .light: return card.entityCard?.light?.supportsBrightness == true || card.variant == .brightness
        case .fan: return card.entityCard?.speedStep != nil || card.variant == .speed
        case .cover: return card.percentage != nil || card.variant == .position
        default: return false
        }
    }

    var body: some View {
        VStack(spacing: DashboardDesign.spaceS) {
            if showLevel {
                DashboardLevelControl(title: levelTitle, value: card.percentage?.doubleValue,
                                      step: card.kind == .fan ? card.entityCard?.speedStep ?? 1 : 1,
                                      tint: card.dashboardControlTint) { setPercentage(Int32($0.rounded())) }
                    .disabled(busy)
            }
            if card.kind == .climate, !primaryOnly {
                temperatureControls.disabled(busy)
                if (size == .large || inDetails), !card.modes.isEmpty { hvacControl }
            }
            if card.kind == .cover {
                if size == .large || inDetails || !showLevel || busy || card.entityCard?.reportedState == "opening" || card.entityCard?.reportedState == "closing" {
                    coverControls
                }
            } else if card.kind == .toggle {
                DashboardRockerControl(isOn: card.isOn?.boolValue == true, showsState: !card.displayState.isEmpty, tint: card.dashboardTint) {
                    setPower(card.isOn?.boolValue != true)
                }
                .disabled(busy || card.isOn == nil)
                .accessibilityIdentifier("dashboardCardPrimary_\(card.itemId)")
            } else if card.kind == .light {
                if size == .medium, supportsLightColor {
                    HStack(spacing: DashboardDesign.spaceS) {
                        powerButton
                        colorButton
                    }
                } else {
                    powerButton
                }
            } else if card.kind == .fan {
                powerButton
            } else if card.kind == .lock {
                HStack {
                    if card.entityCard?.reportedState != "locked" { actionButton("Lock", icon: "lock.fill") { setPower(true) } }
                    if card.entityCard?.reportedState != "unlocked" {
                        actionButton("Unlock", icon: "lock.open") { if canUnlock { confirmUnlock = true } }
                            .disabled(!canUnlock)
                    }
                }
                .disabled(busy)
                .accessibilityIdentifier("dashboardCardPrimary_\(card.itemId)")
            }
            if card.kind == .light, !primaryOnly, (size == .large || inDetails), supportsLightColor {
                colorButton
            }
        }
        .disabled(!viewModel.uiState.isConnected || viewModel.uiState.isEditing)
        .accessibilityHint(viewModel.uiState.isConnected ? "" : "Offline. Controls unavailable.")
        .alert("Unlock \(card.semanticTitle)?", isPresented: $confirmUnlock) {
            Button("Cancel", role: .cancel) {}
            Button("Unlock", role: .destructive) { if canUnlock { setPower(false) } }
                .disabled(!canUnlock)
        }
        .sheet(isPresented: $showColor) {
            DashboardLightColorSheet(card: card, viewModel: viewModel, memberEntityId: memberEntityId)
                .disabled(!viewModel.uiState.isConnected || viewModel.uiState.isEditing || busy)
        }
    }

    private var levelTitle: String {
        switch card.kind { case .light: "Brightness"; case .fan: "Speed"; default: "Position" }
    }

    @ViewBuilder private var temperatureControls: some View {
        let climate = card.entityCard?.climate
        if let climate, climate.supportsRange && (card.selectedMode == "heat_cool" || !climate.supportsTarget) {
            DashboardTemperatureControl(title: "Heat below", value: climate.low?.doubleValue, unit: card.unit ?? "°",
                minimum: climate.minimum?.doubleValue, maximum: climate.high.map { $0.doubleValue - climate.step }, step: climate.step, tint: card.dashboardTint) { low in
                    if let high = climate.high?.doubleValue { viewModel.setTemperatureRange(itemId: card.itemId, low: low, high: high, entityId: memberEntityId) }
                }
            DashboardTemperatureControl(title: "Cool above", value: climate.high?.doubleValue, unit: card.unit ?? "°",
                minimum: climate.low.map { $0.doubleValue + climate.step }, maximum: climate.maximum?.doubleValue, step: climate.step, tint: card.dashboardTint) { high in
                    if let low = climate.low?.doubleValue { viewModel.setTemperatureRange(itemId: card.itemId, low: low, high: high, entityId: memberEntityId) }
                }
        } else {
            DashboardTemperatureControl(title: "Target", value: climate?.target?.doubleValue ?? card.value?.doubleValue,
                unit: card.unit ?? "°", minimum: climate?.minimum?.doubleValue, maximum: climate?.maximum?.doubleValue,
                step: climate?.step ?? 0.5, tint: card.dashboardTint, commit: setTemperature)
                .disabled(busy || climate?.supportsTarget == false)
        }
    }

    private var coverControls: some View {
        HStack(spacing: 4) {
            if card.entityCard?.canOpen == true { actionButton("Open", icon: "arrow.up") { cover("open") }.disabled(busy) }
            if card.entityCard?.canStop == true { actionButton("Stop", icon: "pause.fill") { cover("stop") } }
            if card.entityCard?.canClose == true { actionButton("Close", icon: "arrow.down") { cover("close") }.disabled(busy) }
        }
    }

    private var hvacControl: some View {
        Menu(card.selectedMode?.capitalized ?? "HVAC Mode") {
            ForEach(card.modes, id: \.self) { mode in Button(mode.capitalized) { setMode(mode) } }
        }
        .frame(maxWidth: .infinity, minHeight: 44)
        .tint(card.dashboardTint)
        .disabled(busy)
    }

    private var powerButton: some View {
        actionButton(card.isOn?.boolValue == true ? "Turn Off" : "Turn On", icon: "power") { setPower(card.isOn?.boolValue != true) }
            .disabled(busy || card.isOn == nil)
            .accessibilityIdentifier("dashboardCardPrimary_\(card.itemId)")
    }

    private var colorButton: some View {
        actionButton(card.entityCard?.light?.colorMode == "color_temp" ? "White temperature" : "Light color", icon: "circle.lefthalf.filled") {
            showColor = true
        }
        .disabled(busy)
    }

    private func actionButton(_ title: String, icon: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            ViewThatFits(in: .horizontal) {
                Label(title, systemImage: icon).fixedSize()
                Text(title).fixedSize()
                Image(systemName: icon)
            }
                .font(.subheadline)
                .frame(maxWidth: .infinity, minHeight: 44)
                .contentShape(RoundedRectangle(cornerRadius: 12))
        }
        .buttonStyle(.plain)
        .accessibilityLabel(title)
        .foregroundStyle(card.dashboardTint)
        .background(card.dashboardTint.opacity(0.12), in: RoundedRectangle(cornerRadius: 12))
    }

    private func setPower(_ on: Bool) {
        viewModel.setPower(itemId: card.itemId, on: on, entityId: memberEntityId)
    }
    private func setPercentage(_ value: Int32) {
        if let memberEntityId { viewModel.memberPercentage(itemId: card.itemId, entityId: memberEntityId, value: value) }
        else { viewModel.setPercentage(itemId: card.itemId, value: value) }
    }
    private func setTemperature(_ value: Double) {
        if let memberEntityId { viewModel.memberTemperature(itemId: card.itemId, entityId: memberEntityId, value: value) }
        else { viewModel.setTargetTemperature(itemId: card.itemId, value: value) }
    }
    private func setMode(_ value: String) {
        if let memberEntityId { viewModel.memberHvacMode(itemId: card.itemId, entityId: memberEntityId, mode: value) }
        else { viewModel.setHvacMode(itemId: card.itemId, mode: value) }
    }
    private func cover(_ command: String) {
        if let memberEntityId { viewModel.memberCover(itemId: card.itemId, entityId: memberEntityId, command: command) }
        else {
            switch command { case "open": viewModel.openCover(itemId: card.itemId); case "close": viewModel.closeCover(itemId: card.itemId); default: viewModel.stopCover(itemId: card.itemId) }
        }
    }

}

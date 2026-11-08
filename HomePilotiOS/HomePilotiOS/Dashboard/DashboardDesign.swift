import SwiftUI
import shared

enum DashboardDesign {
    static let accent = Color("AppPrimary")
    static let canvas = Color("DashboardCanvas")
    static let surface = Color("DashboardSurface")
    static let activeSurface = Color("DashboardActive")
    static let liquidMaterial: Material = .ultraThinMaterial
    static let liquidControlMaterial: Material = .ultraThinMaterial
    static let liquidHighlight = Color.white.opacity(0.56)
    static let liquidShadow = Color.black.opacity(0.12)
    static let liquidPressedOpacity = 0.84
    static let liquidPressScale: CGFloat = 0.98
    static let liquidAnimation = Animation.easeOut(duration: 0.16)
    static let spaceXS: CGFloat = 4
    static let spaceS: CGFloat = 8
    static let spaceM: CGFloat = 16
    static let spaceL: CGFloat = 24
    static let spaceXL: CGFloat = 32
    static let cardGap: CGFloat = 12

    static let controlRadius: CGFloat = 12
    static let cardRadius: CGFloat = 20
    static let cardOutline = Color.secondary.opacity(0.16)

    static let editorRowMinHeight: CGFloat = 56
    static let editorIndent: CGFloat = 20
    static let editorIconSize: CGFloat = 28
    static let editorDropSlotHeight: CGFloat = 18
    static let editorSelection = activeSurface
    static let editorSeparator = Color.secondary.opacity(0.16)

    static let display = Font.system(.largeTitle, design: .rounded).weight(.bold)
    static let section = Font.system(.title3, design: .default).weight(.semibold)
    static let value = Font.system(.title2, design: .rounded).weight(.semibold)
    static let cardTitle = Font.system(.subheadline, design: .default).weight(.semibold)
}

extension DashboardCardSize {
    var dashboardHeight: CGFloat {
        CGFloat(DashboardCardHeightLattice.shared.points(size: self))
    }
}

extension DashboardCard {
    var dashboardIconName: String {
        switch contentType {
        case .deviceoverview: return "sensor"
        case .entitieslist: return "list.bullet.rectangle"
        case .groupcontrol: return "rectangle.3.group"
        case .gauge: return "gauge.with.dots.needle.67percent"
        default: break
        }
        switch kind {
        case .light: return "lightbulb.fill"
        case .toggle: return "switch.2"
        case .fan: return "fan.fill"
        case .cover: return "window.vertical.open"
        case .climate: return "thermometer.medium"
        case .lock:
            if let state = entityCard?.reportedState, !state.isEmpty, !["locked", "unlocked"].contains(state) { return "exclamationmark.shield" }
            return isOn?.boolValue == true ? "lock.fill" : "lock.open"
        case .sensor: return "gauge.with.dots.needle.67percent"
        case .binarysensor:
            switch entityCard?.deviceClass {
            case "motion", "occupancy", "presence": return isOn?.boolValue == true ? "figure.walk.motion" : "figure.stand"
            case "door", "opening", "garage_door": return isOn?.boolValue == true ? "door.left.hand.open" : "door.left.hand.closed"
            case "window": return isOn?.boolValue == true ? "window.vertical.open" : "window.vertical.closed"
            case "smoke", "gas": return "smoke"
            case "moisture": return isOn?.boolValue == true ? "drop.fill" : "drop"
            default: return "sensor.tag.radiowaves.forward"
            }
        case .unavailable: return "exclamationmark.circle"
        case .unsupported: return "questionmark.circle"
        default: return "circle.dashed"
        }
    }

    var dashboardIsActive: Bool { isActive }

    var dashboardTint: Color {
        guard contentType == .entity else { return DashboardDesign.accent }
        switch kind {
        case .light: return Color("CardAmber")
        case .toggle, .lock: return Color("CardSage")
        case .fan, .cover: return Color("CardBlue")
        case .climate: return Color("CardTerracotta")
        case .sensor, .binarysensor: return Color("CardTeal")
        default: return .secondary
        }
    }
}

extension DashboardUiState {
    func card(matching fallback: DashboardCard) -> DashboardCard {
        guard let parent = cards.first(where: { $0.itemId == fallback.itemId }) else { return fallback }
        if parent.contentType == .entity { return parent }
        return parent.composite?.members.first(where: { $0.entityId == fallback.entityId }) ?? fallback
    }
}

extension DashboardCard {
    var dashboardControlTint: Color {
        guard dashboardIsActive, let light = entityCard?.light,
              light.colorMode != "color_temp", let hue = light.hue?.doubleValue,
              let saturation = light.saturation?.doubleValue else { return dashboardTint }
        return Color(hue: hue / 360, saturation: saturation / 100, brightness: 0.7)
    }

    var dashboardStateLabel: String {
        guard !displayState.isEmpty else { return "" }
        let state = entityCard?.reportedState.isEmpty == false ? entityCard!.reportedState : displayState
        guard kind == .binarysensor else { return state == "heat_cool" ? "Heat / cool" : state.replacingOccurrences(of: "_", with: " ").capitalized }
        switch entityCard?.deviceClass {
        case "motion", "occupancy", "presence": return isOn?.boolValue == true ? "Detected" : "Clear"
        case "door", "window", "opening", "garage_door": return isOn?.boolValue == true ? "Open" : "Closed"
        case "moisture": return isOn?.boolValue == true ? "Wet" : "Dry"
        case "smoke", "gas", "problem", "safety": return isOn?.boolValue == true ? "Detected" : "Clear"
        default: return state == "heat_cool" ? "Heat / cool" : state.replacingOccurrences(of: "_", with: " ").capitalized
        }
    }
}

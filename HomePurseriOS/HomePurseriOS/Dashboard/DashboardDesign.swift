import SwiftUI
import shared

/// Dashboard layout constants. Colour, type, radii and spacing live in `Theme/`.
enum DashboardDesign {
    static let spaceXL: CGFloat = 32
    static let editorRowMinHeight: CGFloat = 56
}

extension DashboardCard {
    var dashboardIconName: String {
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
}

extension DashboardPageUiState {
    /// The live version of a card shown on this page, so open sheets follow device updates.
    func card(matching fallback: DashboardCard) -> DashboardCard {
        for section in sections {
            if let widget = section.widgets.first(where: { $0.card.itemId == fallback.itemId }) { return widget.card }
        }
        return fallback
    }
}

extension DashboardCard {
    var dashboardControlTint: Color {
        guard dashboardIsActive, let light = entityCard?.light,
              light.colorMode != "color_temp", let hue = light.hue?.doubleValue,
              let saturation = light.saturation?.doubleValue else { return toneColors.glyph }
        return .bulb(hue: hue, saturation: saturation, brightness: 0.7)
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

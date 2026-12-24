import SwiftUI
import shared

/// One colour role from DESIGN.md: a filled surface, its glyph disc and the text on that fill.
struct RoleColors {
    let fill: Color
    let glyph: Color
    let ink: Color
}

/// What a colour means. Which role a device has is decided in shared Kotlin (`DashboardTone`).
enum ColorRole {
    case primary, lights, heating, secure, attention, neutral

    init(_ tone: ToneRole) {
        switch tone {
        case .primary: self = .primary
        case .lights: self = .lights
        case .heating: self = .heating
        case .secure: self = .secure
        case .attention: self = .attention
        default: self = .neutral
        }
    }

    var colors: RoleColors {
        switch self {
        case .primary: RoleColors(fill: .hpPrimaryFill, glyph: .hpPrimaryGlyph, ink: .hpPrimaryInk)
        case .lights: RoleColors(fill: .hpLightsFill, glyph: .hpLightsGlyph, ink: .hpLightsInk)
        case .heating: RoleColors(fill: .hpHeatingFill, glyph: .hpHeatingGlyph, ink: .hpHeatingInk)
        case .secure: RoleColors(fill: .hpSecureFill, glyph: .hpSecureGlyph, ink: .hpSecureInk)
        case .attention: RoleColors(fill: .hpAttentionFill, glyph: .hpAttentionGlyph, ink: .hpAttentionInk)
        case .neutral: RoleColors(fill: .hpCard, glyph: .hpTextSecondary, ink: .hpText)
        }
    }
}

extension DashboardCard {
    var toneColors: RoleColors { ColorRole(tone().role).colors }
}

extension RoomAccent {
    static let all: [RoomAccent] = [.amber, .sage, .blue, .terracotta, .teal, .plum, .graphite]

    var colors: RoleColors {
        switch self {
        case .amber: ColorRole.lights.colors
        case .blue: ColorRole.primary.colors
        case .sage: RoleColors(fill: .hpRoomSageFill, glyph: .hpRoomSageGlyph, ink: .hpRoomSageInk)
        case .terracotta: RoleColors(fill: .hpRoomTerracottaFill, glyph: .hpRoomTerracottaGlyph, ink: .hpRoomTerracottaInk)
        case .teal: RoleColors(fill: .hpRoomTealFill, glyph: .hpRoomTealGlyph, ink: .hpRoomTealInk)
        case .plum: RoleColors(fill: .hpRoomPlumFill, glyph: .hpRoomPlumGlyph, ink: .hpRoomPlumInk)
        default: RoleColors(fill: .hpRoomGraphiteFill, glyph: .hpRoomGraphiteGlyph, ink: .hpRoomGraphiteInk)
        }
    }

    /// A room with no chosen colour uses the amber of its lights.
    static func colors(for accent: RoomAccent?) -> RoleColors { accent?.colors ?? ColorRole.lights.colors }
}

extension Color {
    /// Icons and short labels on a solid glyph disc.
    static var hpOnGlyph: Color { .white }

    /// Drop shadow under floating edit badges.
    static var hpShadow: Color { Color.black.opacity(0.2) }

    /// Hairline around quiet cards and between rows.
    static var hpOutline: Color { Color.hpTextSecondary.opacity(0.18) }
}

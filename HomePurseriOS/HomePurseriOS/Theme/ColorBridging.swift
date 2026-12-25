import SwiftUI
import UIKit

// Colours that arrive as data: calendar hex strings, the shared agenda palette and light bulbs.

extension UIColor {
    convenience init(agendaHex hex: String) {
        let cleaned = hex.trimmingCharacters(in: CharacterSet(charactersIn: "#"))
        let value = UInt64(cleaned, radix: 16) ?? 0x4A90D9
        self.init(
            red: CGFloat((value >> 16) & 0xFF) / 255,
            green: CGFloat((value >> 8) & 0xFF) / 255,
            blue: CGFloat(value & 0xFF) / 255,
            alpha: 1
        )
    }

    /// Opaque 0xFFRRGGBB, for the shared palette.
    var agendaArgb: Int64 {
        var r: CGFloat = 0, g: CGFloat = 0, b: CGFloat = 0, a: CGFloat = 0
        getRed(&r, green: &g, blue: &b, alpha: &a)
        func channel(_ c: CGFloat) -> Int64 { Int64((min(max(c, 0), 1) * 255).rounded()) }
        return 0xFF00_0000 | channel(r) << 16 | channel(g) << 8 | channel(b)
    }
}

extension Color {
    /// An opaque 0xAARRGGBB colour from the shared palette.
    init(agendaArgb argb: Int64) {
        self.init(
            red: Double((argb >> 16) & 0xFF) / 255,
            green: Double((argb >> 8) & 0xFF) / 255,
            blue: Double(argb & 0xFF) / 255
        )
    }

    /// "#4A90D9" → Color; unparseable input falls back to the default calendar blue.
    init(hex: String) {
        self.init(uiColor: UIColor(agendaHex: hex))
    }

    /// A light's reported hue (0–360) and saturation (0–100). Device data: never behind text.
    static func bulb(hue: Double, saturation: Double, brightness: Double = 1) -> Color {
        Color(hue: hue / 360, saturation: saturation / 100, brightness: brightness)
    }

    /// A light's white temperature, from warm (2000 K) to cool (6500 K).
    static func bulb(kelvin: Double) -> Color {
        let warmth = min(1, max(0, (6500 - kelvin) / 4500))
        return Color(red: 1, green: 1 - 0.25 * warmth, blue: 1 - 0.55 * warmth)
    }
}

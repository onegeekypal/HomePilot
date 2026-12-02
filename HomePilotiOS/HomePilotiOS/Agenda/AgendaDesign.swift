import SwiftUI
import shared

/// Agenda look: Apple Calendar structure inside the Dashboard's surfaces, type scale and accent.
enum AgendaDesign {
    static let eventRadius: CGFloat = 8
    static let chipRadius: CGFloat = 6
    static let timeColumnWidth: CGFloat = 56

    static let gridLine = Color.secondary.opacity(0.12)
    static let hourLine = Color.secondary.opacity(0.18)
    static let nowLine = Color.red
    /// Overdue text and icons: a deep orange on light surfaces (5:1 on white), system orange on dark.
    static let overdue = Color(UIColor { traits in
        traits.userInterfaceStyle == .dark
            ? UIColor(red: 1.0, green: 0.62, blue: 0.04, alpha: 1)
            : UIColor(red: 0.70, green: 0.35, blue: 0.0, alpha: 1)
    })
    /// System orange, for overdue to-dos drawn through `AgendaHue`.
    static let overdueHex = "#FF9500"
    static let pastTint = Color.primary.opacity(0.025)
    static let weekendTint = Color.primary.opacity(0.018)
    static let pastOpacity = 0.55

    static let title = Font.system(.title, design: .rounded).weight(.bold)
    static let hourLabel = Font.caption2.monospacedDigit()
    static let weekday = Font.caption2.weight(.semibold)
    static let dayNumber = Font.body.weight(.semibold)
    static let blockTitle = Font.caption.weight(.semibold)
    static let blockTime = Font.caption2.monospacedDigit()

    static func time(_ hour: Int, _ minute: Int) -> String {
        String(format: "%02d:%02d", hour, minute)
    }

    /// "calendar.family_events" → "Family Events".
    static func calendarName(entityId: String) -> String? {
        guard !entityId.isEmpty else { return nil }
        let raw = entityId.split(separator: ".", maxSplits: 1).last.map(String.init) ?? entityId
        return raw.split(separator: "_").map { $0.prefix(1).uppercased() + $0.dropFirst() }.joined(separator: " ")
    }

    static func todayKey(_ now: Date = Date()) -> Int {
        let c = Calendar.current.dateComponents([.year, .month, .day], from: now)
        return (c.year ?? 0) * 10000 + (c.month ?? 0) * 100 + (c.day ?? 0)
    }
}

/// A calendar's colour composed for one appearance, from the shared `AgendaHuePalette`
/// (the same WCAG-checked mix Android uses), as explicit opaque colours rather than an
/// alpha wash, so contrast doesn't depend on what is underneath.
struct AgendaHue {
    private let colors: AgendaHueColors
    private let isDark: Bool

    init(hex: String, scheme: ColorScheme) {
        isDark = scheme == .dark
        let traits = UITraitCollection(userInterfaceStyle: isDark ? .dark : .light)
        let surface = UIColor.secondarySystemGroupedBackground.resolvedColor(with: traits)
        colors = AgendaHuePalette.shared.colors(baseHex: hex, surfaceArgb: surface.agendaArgb, dark: isDark)
    }

    /// The calendar colour itself, for dots and legend swatches.
    var swatch: Color { Color(agendaArgb: colors.swatch) }

    func fill(isPast: Bool = false) -> Color { Color(agendaArgb: isPast ? colors.pastFill : colors.fill) }

    func text(isPast: Bool = false) -> Color { Color(agendaArgb: isPast ? colors.pastText : colors.text) }

    /// Times and notes: the text colour nudged toward the fill, never a generic gray.
    func secondaryText(isPast: Bool = false) -> Color {
        Color(agendaArgb: isPast ? colors.pastSecondaryText : colors.secondaryText)
    }

    var border: Color { swatch.opacity(isDark ? 0.55 : 0.45) }

    /// Event edge: a touch lighter than the fill in dark mode, a touch deeper in light, so
    /// the block lifts off the grid without a heavy outline.
    var rim: Color { Color(agendaArgb: colors.rim) }
}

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
}

/// The rounded surface each calendar grid sits in, matching dashboard cards.
private struct AgendaCardModifier: ViewModifier {
    func body(content: Content) -> some View {
        let shape = RoundedRectangle(cornerRadius: DashboardDesign.cardRadius, style: .continuous)
        content
            .background(DashboardDesign.surface, in: shape)
            .clipShape(shape)
            .overlay { shape.strokeBorder(DashboardDesign.cardOutline, lineWidth: 0.5) }
    }
}

extension View {
    func agendaCard() -> some View { modifier(AgendaCardModifier()) }
}

// MARK: - AgendaItem conveniences

extension AgendaItem {
    var agendaColorHex: String {
        switch self {
        case let e as AgendaItem.Event: return e.colorHex
        case let t as AgendaItem.Todo: return t.colorHex
        default: return "#4A90D9"
        }
    }

    var agendaColor: Color { Color(hex: agendaColorHex) }

    var agendaTodo: AgendaItem.Todo? { self as? AgendaItem.Todo }

    var agendaIsCompleted: Bool { agendaTodo?.isCompleted == true }

    var agendaIsAllDay: Bool {
        switch self {
        case let e as AgendaItem.Event: return e.isAllDay
        case let t as AgendaItem.Todo: return t.isAllDay
        default: return false
        }
    }

    var agendaDate: (year: Int, month: Int, day: Int) {
        switch self {
        case let e as AgendaItem.Event: return (Int(e.year), Int(e.month), Int(e.day))
        case let t as AgendaItem.Todo: return (Int(t.year), Int(t.month), Int(t.day))
        default: return (0, 0, 0)
        }
    }

    var agendaDateKey: Int {
        let d = agendaDate
        return d.year * 10000 + d.month * 100 + d.day
    }

    /// Minutes after midnight the item starts or is due (shared with Android).
    var agendaStartMinutes: Int { Int(startMinutes) }

    /// Real end in minutes, with the shared minimum durations (15 min events, 20 min to-dos).
    var agendaEndMinutes: Int { Int(endMinutes) }

    /// "10:00 – 10:15", "Due 10:00" or "All day".
    var agendaTimeLabel: String {
        switch self {
        case let e as AgendaItem.Event:
            if e.isAllDay { return "All day" }
            return "\(AgendaDesign.time(Int(e.startHour), Int(e.startMinute))) – \(AgendaDesign.time(Int(e.endHour), Int(e.endMinute)))"
        case let t as AgendaItem.Todo:
            if t.isAllDay { return "All day" }
            return "Due \(AgendaDesign.time(Int(t.dueHour), Int(t.dueMinute)))"
        default:
            return ""
        }
    }

    /// Kotlin's `description` reaches Swift as `description_`; `.description` is NSObject's dump.
    var agendaNotes: String { description_ }
}

// MARK: - Color(hex:)

extension Color {
    /// "#4A90D9" → Color; unparseable input falls back to the default calendar blue.
    init(hex: String) {
        self.init(uiColor: UIColor(agendaHex: hex))
    }
}

import SwiftUI
import shared

/// Agenda look: Apple Calendar structure inside the Dashboard's surfaces, type scale and accent.
enum AgendaDesign {
    static let eventRadius = Theme.Radius.sm
    static let chipRadius = Theme.Radius.sm
    static let timeColumnWidth: CGFloat = 56

    static let gridLine = Color.hpTextSecondary.opacity(0.12)
    static let hourLine = Color.hpTextSecondary.opacity(0.18)
    static let nowLine = Color.hpAttentionGlyph
    static let overdue = Color.hpAttentionText
    static let pastTint = Color.hpText.opacity(0.025)
    static let weekendTint = Color.hpText.opacity(0.018)
    static let pastOpacity = 0.55

    /// The overdue token as a hex for the current appearance, for to-dos drawn through `AgendaHue`.
    static func overdueHex(scheme: ColorScheme, contrast: ColorSchemeContrast) -> String {
        let traits = UITraitCollection {
            $0.userInterfaceStyle = scheme == .dark ? .dark : .light
            $0.accessibilityContrast = contrast == .increased ? .high : .normal
        }
        let argb = UIColor(resource: .hpAttentionText).resolvedColor(with: traits).agendaArgb
        return String(format: "#%06X", argb & 0xFFFFFF)
    }

    static let hourLabel = Font.hpCaption2.monospacedDigit()
    static let weekday = Font.hpCaption2.weight(.semibold)
    static let dayNumber = Font.hpBody.weight(.semibold)
    static let blockTitle = Font.hpCaption.weight(.semibold)
    static let blockTime = Font.hpCaption2.monospacedDigit()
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
        let surface = UIColor(resource: .hpCard).resolvedColor(with: traits)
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

    /// Text on the bare card (outlined to-dos): the tinted ink, still readable on the card.
    var surfaceText: Color { Color(agendaArgb: colors.surfaceText) }

    var border: Color { swatch.opacity(isDark ? 0.55 : 0.45) }

    /// Event edge: a touch lighter than the fill in dark mode, a touch deeper in light, so
    /// the block lifts off the grid without a heavy outline.
    var rim: Color { Color(agendaArgb: colors.rim) }
}

extension View {
    /// The rounded surface each calendar grid sits in, matching dashboard cards.
    func agendaCard() -> some View { cardSurface() }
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
            return "\(AgendaDateFormat.time(Int(e.startHour), Int(e.startMinute))) – \(AgendaDateFormat.time(Int(e.endHour), Int(e.endMinute)))"
        case let t as AgendaItem.Todo:
            if t.isAllDay { return "All day" }
            return "Due \(AgendaDateFormat.time(Int(t.dueHour), Int(t.dueMinute)))"
        default:
            return ""
        }
    }

    /// Kotlin's `description` reaches Swift as `description_`; `.description` is NSObject's dump.
    var agendaNotes: String { description_ }
}

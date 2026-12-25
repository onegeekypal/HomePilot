import SwiftUI

// One day of the Day/Week timeline: its date facts, its header cell and its grid column
// (weekend and past tints). Events are laid over the columns by AgendaWeekView.

struct WeekDaySlot {
    let year: Int; let month: Int; let day: Int
    let dayLabel: String
    let isToday: Bool
    let isSelected: Bool
    let isPastDay: Bool
    var key: String { "\(year)-\(month)-\(day)" }

    var isWeekend: Bool {
        Calendar.current.date(from: DateComponents(year: year, month: month, day: day))
            .map(Calendar.current.isDateInWeekend) ?? false
    }
}

// ── Header cell ───────────────────────────────────────────────────────────────

struct WeekDayHeaderCell: View {
    let slot: WeekDaySlot
    let width: CGFloat
    let onTap: () -> Void

    @ScaledMetric(relativeTo: .body) private var circle: CGFloat = 34

    var body: some View {
        VStack(spacing: 3) {
            Text(slot.dayLabel.uppercased())
                .font(AgendaDesign.weekday)
                .foregroundStyle(slot.isToday ? Color.accentColor : Color.hpTextSecondary)

            Text("\(slot.day)")
                .font(AgendaDesign.dayNumber.monospacedDigit())
                .foregroundStyle(
                    slot.isToday ? Color.hpOnAccent
                    : slot.isSelected ? Color.accentColor
                    : slot.isWeekend || slot.isPastDay ? Color.hpTextSecondary : Color.hpText
                )
                .frame(width: circle, height: circle)
                .background {
                    if slot.isToday {
                        Circle().fill(Color.accentColor)
                    } else if slot.isSelected {
                        Circle().strokeBorder(Color.accentColor, lineWidth: 1.5)
                    }
                }
        }
        .frame(width: width)
        .contentShape(Rectangle())
        .onTapGesture { onTap() }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("\(slot.dayLabel) \(slot.day)\(slot.isToday ? ", today" : "")")
        .accessibilityHint("Opens this day")
        .accessibilityAddTraits(.isButton)
    }
}

// ── Grid column ───────────────────────────────────────────────────────────────

struct WeekDayGridColumn: View {
    let slot: WeekDaySlot
    let nowOffset: CGFloat
    let hourHeight: CGFloat
    let width: CGFloat

    var body: some View {
        ZStack(alignment: .topLeading) {
            if slot.isWeekend {
                Rectangle()
                    .fill(AgendaDesign.weekendTint)
                    .allowsHitTesting(false)
            }
            if slot.isPastDay {
                Rectangle()
                    .fill(AgendaDesign.pastTint)
                    .allowsHitTesting(false)
            } else if slot.isToday {
                Rectangle()
                    .fill(AgendaDesign.pastTint)
                    .frame(height: nowOffset)
                    .frame(maxHeight: .infinity, alignment: .top)
                    .allowsHitTesting(false)
            }
        }
        .frame(width: width, height: 25 * hourHeight, alignment: .top)
        .overlay(alignment: .leading) {
            Rectangle()
                .fill(AgendaDesign.gridLine)
                .frame(width: 0.5)
        }
    }
}

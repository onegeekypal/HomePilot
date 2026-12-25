import SwiftUI
import shared

/// A timed event or todo on the Day and Week grids. The caller sets the width and position.
/// Events are a solid fill of their calendar colour; to-dos are outlined so the two read
/// differently at a glance, not only by the small checkbox.
struct AgendaEventBlock: View {
    let item: AgendaItem
    let height: CGFloat
    var isPast = false
    /// Week columns are narrow: tighter padding, no notes line.
    var compact = false
    /// Drawn inside another block: a surface-coloured rim separates it from the outer one.
    var isNested = false
    /// Shown in the iPad Day detail pane.
    var isSelected = false
    var onCompleteTodo: (AgendaItem.Todo) -> Void = { _ in }
    var onSelect: (AgendaItem) -> Void = { _ in }

    @Environment(\.colorScheme) private var scheme

    /// Tall enough for the time on its own line.
    private var showsTimeLine: Bool { height >= 38 }
    /// One-line blocks put the start time after the title (Day and wider columns only).
    private var showsInlineTime: Bool { !showsTimeLine && !compact }

    private var startLabel: String {
        AgendaDateFormat.time(item.agendaStartMinutes / 60, item.agendaStartMinutes % 60)
    }

    var body: some View {
        let hue = AgendaHue(hex: item.agendaColorHex, scheme: scheme)
        let shape = RoundedRectangle(cornerRadius: AgendaDesign.eventRadius, style: .continuous)
        let isTodo = item.agendaTodo != nil
        // To-dos sit on the bare card, so their text is checked against the card, not a fill.
        let ink = isTodo ? hue.surfaceText : hue.text(isPast: isPast)
        let secondaryInk = isTodo ? hue.surfaceText : hue.secondaryText(isPast: isPast)

        VStack(alignment: .leading, spacing: 1) {
            HStack(alignment: .firstTextBaseline, spacing: Theme.Space.x4) {
                if let todo = item.agendaTodo {
                    AgendaTodoCheck(todo: todo, color: ink, font: .hpCaption2, onComplete: onCompleteTodo)
                }
                Text(item.title)
                    .font(AgendaDesign.blockTitle)
                    .strikethrough(item.agendaIsCompleted)
                    .foregroundStyle(ink)
                    .lineLimit(height >= 52 ? 2 : 1)
                if showsInlineTime {
                    Text(startLabel)
                        .font(AgendaDesign.blockTime)
                        .foregroundStyle(secondaryInk)
                        .lineLimit(1)
                        .layoutPriority(1)
                }
            }
            if showsTimeLine {
                Text(item.agendaTimeLabel)
                    .font(AgendaDesign.blockTime)
                    .foregroundStyle(secondaryInk)
                    .lineLimit(1)
            }
            if !compact, height >= 72, !item.agendaNotes.isEmpty {
                Text(item.agendaNotes)
                    .font(.hpCaption2)
                    .foregroundStyle(secondaryInk)
                    .lineLimit(1)
            }
        }
        .padding(.vertical, height < 30 ? 2 : Theme.Space.x4)
        .padding(.horizontal, compact ? Theme.Space.x4 : Theme.Space.x8)
        .frame(maxWidth: .infinity, alignment: .topLeading)
        .frame(height: height, alignment: .top)
        .background(isTodo ? Color.hpCard : hue.fill(isPast: isPast), in: shape)
        .overlay {
            // A light rim in the event's own hue (not a dark outline), so neighbouring
            // blocks of one colour read as separate cards with the seam between them.
            shape.strokeBorder(
                isSelected ? hue.text() : isTodo ? hue.border : hue.rim,
                lineWidth: isSelected ? 2 : isTodo ? 1 : 0.75
            )
        }
        .clipShape(shape)
        .background {
            if isNested { shape.stroke(Color.hpCard, lineWidth: 3) }
        }
        .contentShape(shape)
        .onTapGesture { onSelect(item) }
        .accessibilityElement(children: .combine)
        .accessibilityLabel("\(item.title), \(item.agendaTimeLabel)")
        .accessibilityAddTraits(isSelected ? [.isButton, .isSelected] : .isButton)
        .accessibilityAction(named: "Mark complete") {
            if let todo = item.agendaTodo, !todo.isCompleted { onCompleteTodo(todo) }
        }
    }
}

/// An all-day item or overdue todo as a filled bar (Day banner, Week all-day row, Month cells).
struct AgendaAllDayChip: View {
    let item: AgendaItem
    /// Overrides the calendar colour, e.g. orange for overdue to-dos.
    var hueHex: String? = nil
    var font: Font = .hpCaption
    var isPast = false
    var onCompleteTodo: (AgendaItem.Todo) -> Void = { _ in }
    var onSelect: (AgendaItem) -> Void = { _ in }

    @Environment(\.colorScheme) private var scheme

    var body: some View {
        let hue = AgendaHue(hex: hueHex ?? item.agendaColorHex, scheme: scheme)
        let ink = hue.text(isPast: isPast)
        let shape = RoundedRectangle(cornerRadius: AgendaDesign.chipRadius, style: .continuous)
        HStack(spacing: Theme.Space.x4) {
            if let todo = item.agendaTodo {
                AgendaTodoCheck(todo: todo, color: ink, font: font, onComplete: onCompleteTodo)
            }
            Text(item.title)
                .font(font.weight(.medium))
                .strikethrough(item.agendaIsCompleted)
                .foregroundStyle(ink)
                .lineLimit(1)
        }
        .padding(.horizontal, Theme.Space.x8)
        .padding(.vertical, 3)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(hue.fill(isPast: isPast), in: shape)
        .contentShape(shape)
        .onTapGesture { onSelect(item) }
        .accessibilityElement(children: .combine)
        .accessibilityLabel("\(item.title), \(item.agendaTimeLabel)")
        .accessibilityAddTraits(.isButton)
    }
}

/// The round checkbox on todos. Completed todos can't be reopened from the agenda.
struct AgendaTodoCheck: View {
    let todo: AgendaItem.Todo
    let color: Color
    var font: Font = .hpCaption
    let onComplete: (AgendaItem.Todo) -> Void

    var body: some View {
        Button {
            if !todo.isCompleted { onComplete(todo) }
        } label: {
            Image(systemName: todo.isCompleted ? "checkmark.circle.fill" : "circle")
                .font(font.weight(.semibold))
                .foregroundStyle(color)
        }
        .buttonStyle(.plain)
        .disabled(todo.isCompleted)
        .accessibilityLabel(todo.isCompleted ? "Completed" : "Mark complete")
    }
}

/// Red "now" marker: a time pill in the hour column (Day) or just a dot (Week), then the line.
struct AgendaNowIndicator: View {
    let now: Date
    var labelWidth: CGFloat? = nil
    var lineWidth: CGFloat? = nil

    var body: some View {
        HStack(spacing: 0) {
            if let labelWidth {
                let c = Calendar.current.dateComponents([.hour, .minute], from: now)
                Text(AgendaDateFormat.time(c.hour ?? 0, c.minute ?? 0))
                    .font(.hpCaption2.monospacedDigit().weight(.semibold))
                    .foregroundStyle(Color.hpOnGlyph)
                    .padding(.horizontal, 5)
                    .padding(.vertical, 1)
                    .background(AgendaDesign.nowLine, in: Capsule())
                    .frame(width: labelWidth, alignment: .trailing)
                    .padding(.trailing, 2)
            }
            Circle()
                .fill(AgendaDesign.nowLine)
                .frame(width: 7, height: 7)
            Rectangle()
                .fill(AgendaDesign.nowLine)
                .frame(height: 1.5)
                .frame(maxWidth: lineWidth.map { max(0, $0) } ?? .infinity)
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }
}

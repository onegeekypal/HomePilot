import SwiftUI
import shared

/// Details for an agenda event or todo in a sheet (iPhone, and every view but iPad Day).
struct AgendaEventDetailSheet: View {
    let item: AgendaItem
    let calendarName: String?
    let onCompleteTodo: (AgendaItem.Todo) -> Void

    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            ScrollView {
                AgendaEventDetailContent(
                    item: item,
                    calendarName: calendarName,
                    grouped: true,
                    onCompleteTodo: { todo in
                        onCompleteTodo(todo)
                        dismiss()
                    }
                )
                .padding(DashboardDesign.spaceM)
            }
            .background(DashboardDesign.canvas)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") { dismiss() }
                }
            }
        }
        .presentationDetents([.medium, .large])
        .presentationDragIndicator(.visible)
        .tint(DashboardDesign.accent)
    }
}

/// The right-hand pane of the iPad Day view: the tapped item's details, or an empty state
/// (nothing is selected until the user taps an item; changing day clears it).
struct AgendaDayDetailPane: View {
    let item: AgendaItem?
    let dayHasItems: Bool
    let calendarName: String?
    let onCompleteTodo: (AgendaItem.Todo) -> Void
    let onAddItem: () -> Void

    var body: some View {
        if let item {
            ScrollView {
                AgendaEventDetailContent(
                    item: item,
                    calendarName: calendarName,
                    grouped: false,
                    onCompleteTodo: onCompleteTodo
                )
                .padding(DashboardDesign.spaceL)
            }
            .id(item.id)
            .transition(.opacity)
        } else {
            // One empty state whatever the day holds: a new day's items arrive a moment
            // after the date changes, and swapping between two layouts made it flash.
            // Only the description line changes, without animation.
            ContentUnavailableView {
                Label("No Event Selected", systemImage: "hand.tap")
            } description: {
                Text(dayHasItems
                     ? "Tap an event or to-do to see its details here."
                     : "Nothing is planned for this day.")
                    .transaction { $0.animation = nil }
            } actions: {
                Button("Add Item", systemImage: "plus", action: onAddItem)
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
        }
    }
}

/// Title, calendar, date, time, duration, notes and completion for one item.
/// `grouped` draws the rows as cards on a canvas (sheet); otherwise they sit flat
/// because the pane is already a card, and cards don't nest.
struct AgendaEventDetailContent: View {
    let item: AgendaItem
    let calendarName: String?
    let grouped: Bool
    let onCompleteTodo: (AgendaItem.Todo) -> Void

    private var color: Color { item.agendaColor }
    private var todo: AgendaItem.Todo? { item.agendaTodo }

    var body: some View {
        VStack(alignment: .leading, spacing: DashboardDesign.spaceL) {
            titleBlock
            detailsCard
            if !item.agendaNotes.isEmpty { notesCard }
            if let todo, !todo.isCompleted {
                Button {
                    onCompleteTodo(todo)
                } label: {
                    Label("Mark Complete", systemImage: "checkmark.circle")
                        .frame(maxWidth: .infinity)
                }
                .buttonStyle(.borderedProminent)
                .controlSize(.large)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private var titleBlock: some View {
        VStack(alignment: .leading, spacing: DashboardDesign.spaceS) {
            if let calendarName {
                HStack(spacing: 6) {
                    Circle().fill(color).frame(width: 10, height: 10)
                    Text(calendarName)
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(.secondary)
                }
                .accessibilityElement(children: .combine)
                .accessibilityLabel("Calendar: \(calendarName)")
            }
            Text(item.title)
                .font(.system(.title, design: .rounded).weight(.bold))
                .strikethrough(item.agendaIsCompleted)
                .textSelection(.enabled)
                .accessibilityAddTraits(.isHeader)
        }
    }

    private var detailsCard: some View {
        VStack(spacing: 0) {
            row(symbol: "calendar", text: dateLabel)
            Divider().padding(.leading, 40)
            row(symbol: "clock", text: item.agendaTimeLabel, detail: durationLabel)
            if let todo {
                Divider().padding(.leading, 40)
                row(
                    symbol: todo.isCompleted ? "checkmark.circle.fill" : todo.isOverdue ? "exclamationmark.circle" : "circle",
                    text: todo.isCompleted ? "Completed" : todo.isOverdue ? "Overdue" : "To do",
                    tint: todo.isOverdue && !todo.isCompleted ? AgendaDesign.overdue : nil
                )
            }
        }
        .padding(.horizontal, grouped ? DashboardDesign.spaceM : 0)
        .detailCardBackground(grouped)
    }

    private var notesCard: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text("Notes")
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(.secondary)
            Text(item.agendaNotes)
                .font(.body)
                .textSelection(.enabled)
        }
        .padding(grouped ? DashboardDesign.spaceM : 0)
        .frame(maxWidth: .infinity, alignment: .leading)
        .detailCardBackground(grouped)
    }

    private func row(symbol: String, text: String, detail: String? = nil, tint: Color? = nil) -> some View {
        HStack(spacing: DashboardDesign.spaceM) {
            Image(systemName: symbol)
                .font(.body.weight(.semibold))
                .foregroundStyle(tint ?? color)
                .frame(width: 24)
                .accessibilityHidden(true)
            Text(text)
                .font(.body)
                .foregroundStyle(tint ?? .primary)
            Spacer(minLength: DashboardDesign.spaceS)
            if let detail {
                Text(detail)
                    .font(.subheadline.monospacedDigit())
                    .foregroundStyle(.secondary)
            }
        }
        .frame(minHeight: DashboardDesign.editorRowMinHeight)
        .accessibilityElement(children: .combine)
    }

    private var dateLabel: String {
        let d = item.agendaDate
        guard let date = Calendar.current.date(from: DateComponents(year: d.year, month: d.month, day: d.day)) else {
            return ""
        }
        return date.formatted(date: .complete, time: .omitted)
    }

    /// "10 hr" / "1 hr, 30 min" for timed events only.
    private var durationLabel: String? {
        guard let event = item as? AgendaItem.Event, !event.isAllDay else { return nil }
        let minutes = Int(event.endHour) * 60 + Int(event.endMinute) - (Int(event.startHour) * 60 + Int(event.startMinute))
        guard minutes > 0 else { return nil }
        let formatter = DateComponentsFormatter()
        formatter.allowedUnits = [.hour, .minute]
        formatter.unitsStyle = .abbreviated
        return formatter.string(from: TimeInterval(minutes * 60))
    }
}

private extension View {
    @ViewBuilder
    func detailCardBackground(_ enabled: Bool) -> some View {
        if enabled {
            let shape = RoundedRectangle(cornerRadius: DashboardDesign.cardRadius, style: .continuous)
            background(DashboardDesign.surface, in: shape)
                .overlay { shape.strokeBorder(DashboardDesign.cardOutline, lineWidth: 0.5) }
        } else {
            self
        }
    }
}

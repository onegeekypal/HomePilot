import SwiftUI

/// Floating over the calendar, in the thumb's reach: + at the bottom right on both
/// devices, with Today at the bottom left on iPhone (on iPad it's in the top controls).
/// Content underneath leaves room via `AgendaFloatingActions.contentInset`.
struct AgendaFloatingActions: View {
    var showsToday = true
    let onGoToToday: () -> Void
    let onNewEvent: () -> Void
    let onNewTodo: () -> Void

    /// Bottom margin scrolling content needs so its last rows can scroll clear of the
    /// buttons: their height plus the gap around them.
    static let contentInset: CGFloat = 72

    var body: some View {
        GlassEffectContainer {
            HStack {
                if showsToday {
                    AgendaTodayButton(action: onGoToToday)
                }
                Spacer()
                AgendaCreateButton(onNewEvent: onNewEvent, onNewTodo: onNewTodo)
                    .labelStyle(.iconOnly)
                    .fontWeight(.semibold)
                    .buttonBorderShape(.circle)
                    .controlSize(.extraLarge)
                    .buttonStyle(.glassProminent)
                    .foregroundStyle(Color.hpOnAccent)
            }
        }
        .padding(.horizontal, Theme.Space.x16)
    }
}

/// The one place to create: a tap makes an event, a long press offers a to-do too.
struct AgendaCreateButton: View {
    let onNewEvent: () -> Void
    let onNewTodo: () -> Void

    var body: some View {
        Menu {
            Button("New Event", systemImage: "calendar.badge.plus", action: onNewEvent)
            Button("New To-Do", systemImage: "checklist", action: onNewTodo)
        } label: {
            Label("New Event", systemImage: "plus")
        } primaryAction: {
            onNewEvent()
        }
        .accessibilityHint("Touch and hold for a to-do")
        .accessibilityIdentifier("agendaCreateButton")
    }
}

/// iPhone: Today as a glass circle showing today's date like a calendar page, the
/// weekday small and red on top, the day number below.
struct AgendaTodayButton: View {
    let action: () -> Void

    /// Updated when the calendar day turns over (also delivered on returning from the
    /// background), rather than redrawing on a timer.
    @State private var today = Date()

    var body: some View {
        Button(action: action) {
            VStack(spacing: -1) {
                Text(today.formatted(.dateTime.weekday(.abbreviated)).uppercased())
                    .font(.system(.caption2, design: .rounded).weight(.bold))
                    .foregroundStyle(AgendaDesign.nowLine)
                Text(today.formatted(.dateTime.day()))
                    .font(.system(.body, design: .rounded).weight(.semibold).monospacedDigit())
                    .foregroundStyle(Color.hpText)
            }
            // A calendar-page glyph, not running text: capped so it stays inside the circle.
            .dynamicTypeSize(...DynamicTypeSize.xLarge)
            .frame(width: 48, height: 48)
            .contentShape(Circle())
        }
        .buttonStyle(.plain)
        .glassEffect(.regular.interactive(), in: .circle)
        .accessibilityLabel("Today, \(today.formatted(.dateTime.weekday(.wide).day().month(.wide)))")
        .accessibilityIdentifier("agendaTodayButton")
        .onReceive(
            NotificationCenter.default.publisher(for: .NSCalendarDayChanged).receive(on: DispatchQueue.main)
        ) { _ in
            today = Date()
        }
    }
}

#Preview("Agenda floating actions") {
    VStack {
        Spacer()
        AgendaFloatingActions(onGoToToday: {}, onNewEvent: {}, onNewTodo: {})
    }
    .background(Color.hpCanvas)
    .tint(Color.accentColor)
}

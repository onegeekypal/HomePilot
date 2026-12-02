import SwiftUI
import shared

// ─────────────────────────────────────────────────────────────────────────────
// Agenda controls, by layout:
//
//   iPad    (Dec 2026 ⌄)          [Day|Week|Month|Year|List]          (📅 Calendars) (Today)
//           … content …                                                              (+)
//
//   iPad with the sidebar showing: the same controls sit in the nav bar, flush with the
//   avatar (see `AgendaToolbar`); there is no row under it.
//
//   iPhone  (Dec 2026 ⌄)                              (📅)(Avatar)   ← nav bar
//           [ Day | Week | Month | Year | List ]                      ← this row
//           … content …
//           (TUE 1)                                                    (+)
//
// Every control is a system glass button at one control size, so they line up and keep
// the system's pressed, hover and focus states. Keyboard shortcuts live in
// `AgendaCommands`.
// ─────────────────────────────────────────────────────────────────────────────

/// The row of agenda controls under the nav bar. `calendars` is the calendars menu,
/// passed in because it carries the Manage Calendars popover.
struct AgendaControlRow<Calendars: View>: View {
    let mode: CalendarViewMode
    let isRegular: Bool
    let dateLabel: String
    let isSyncing: Bool
    let onOpenDatePicker: () -> Void
    let onSelectMode: (CalendarViewMode) -> Void
    let onGoToToday: () -> Void
    @ViewBuilder let calendars: () -> Calendars

    var body: some View {
        Group {
            if isRegular {
                // Date far left, picker centred, calendars and Today far right: equal
                // flexible sides keep the picker centred whatever the date's length.
                HStack(spacing: DashboardDesign.spaceS) {
                    AgendaDateButton(label: dateLabel, isSyncing: isSyncing, action: onOpenDatePicker)
                        .frame(maxWidth: .infinity, alignment: .leading)
                    AgendaViewPicker(mode: mode, onSelect: onSelectMode)
                        .fixedSize()
                    HStack(spacing: DashboardDesign.spaceS) {
                        calendars()
                        Button("Today", action: onGoToToday)
                            .accessibilityIdentifier("agendaTodayButton")
                    }
                    .frame(maxWidth: .infinity, alignment: .trailing)
                }
                .buttonStyle(.glass)
            } else {
                // The date and calendars are in the nav bar on iPhone.
                AgendaViewPicker(mode: mode, onSelect: onSelectMode)
            }
        }
        .controlSize(.large)
        .padding(.horizontal, DashboardDesign.spaceM)
        .padding(.top, DashboardDesign.spaceXS)
    }
}

/// The shown date; tapping it jumps to any date. While syncing, a spinner takes the
/// chevron's place, so nothing shifts. The caller (nav bar or control row) styles it.
struct AgendaDateButton: View {
    let label: String
    let isSyncing: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 6) {
                // A nav bar item is offered almost no width and would truncate the date
                // to its first letter, so the label keeps its natural width.
                Text(label)
                    .lineLimit(1)
                    .fixedSize()
                ZStack {
                    Image(systemName: "chevron.down")
                        .imageScale(.small)
                        .foregroundStyle(.secondary)
                        .opacity(isSyncing ? 0 : 1)
                    ProgressView()
                        .controlSize(.mini)
                        .opacity(isSyncing ? 1 : 0)
                }
                .frame(width: 16)
                .accessibilityHidden(true)
            }
            .fontWeight(.semibold)
        }
        // Neutral (white in dark mode): it shows where you are; the accent is for actions.
        .tint(.primary)
        .accessibilityLabel(isSyncing ? "\(label), updating" : label)
        .accessibilityHint("Choose a date")
        .accessibilityIdentifier("agendaDateButton")
    }
}

#Preview("Agenda control row") {
    AgendaControlRow(
        mode: .month,
        isRegular: true,
        dateLabel: "Dec 2026",
        isSyncing: false,
        onOpenDatePicker: {},
        onSelectMode: { _ in },
        onGoToToday: {},
        calendars: { Button("Calendars", systemImage: "calendar") {} }
    )
    .tint(DashboardDesign.accent)
}

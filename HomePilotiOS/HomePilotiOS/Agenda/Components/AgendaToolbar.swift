import SwiftUI
import shared

/// Where the Agenda's controls go in the nav bar.
enum AgendaToolbarLayout {
    /// iPhone: date leading; calendars and the avatar trailing.
    case compact
    /// iPad with the sidebar: everything in the nav bar, flush with the avatar.
    case navBar
    /// iPad with the top tab bar: only the avatar; the controls are in `AgendaControlRow`.
    case row
}

/// The Agenda's nav bar items; the nav bar draws their glass.
///
/// - iPhone (`.compact`): date leading; calendars and the avatar trailing.
/// - iPad with the sidebar (`.navBar`): date leading, view picker centred, calendars,
///   Today and the avatar trailing.
/// - iPad with the top tab bar (`.row`): only the avatar; the controls are in
///   `AgendaControlRow` under the nav bar.
struct AgendaToolbar<Calendars: View>: ToolbarContent {
    let layout: AgendaToolbarLayout
    let mode: CalendarViewMode
    let dateLabel: String
    let isSyncing: Bool
    let onOpenDatePicker: () -> Void
    let onSelectMode: (CalendarViewMode) -> Void
    let onGoToToday: () -> Void
    let profileName: String?
    let profileAvatarUrl: URL?
    let onShowProfile: (() -> Void)?
    @ViewBuilder let calendars: () -> Calendars

    var body: some ToolbarContent {
        if layout != .row {
            ToolbarItem(placement: .topBarLeading) {
                AgendaDateButton(label: dateLabel, isSyncing: isSyncing, action: onOpenDatePicker)
            }
            if layout == .navBar {
                ToolbarItem(placement: .principal) {
                    AgendaViewPicker(mode: mode, onSelect: onSelectMode)
                        .fixedSize()
                }
            }
            ToolbarItem(placement: .topBarTrailing) {
                calendars()
            }
            if layout == .navBar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button("Today", action: onGoToToday)
                        .accessibilityIdentifier("agendaTodayButton")
                }
            }
            if onShowProfile != nil {
                ToolbarSpacer(.fixed, placement: .topBarTrailing)
            }
        }
        if let onShowProfile {
            ToolbarItem(placement: .topBarTrailing) {
                ProfileAvatarButton(
                    name: profileName,
                    imageUrl: profileAvatarUrl,
                    size: 34,
                    action: onShowProfile
                )
            }
        }
    }
}

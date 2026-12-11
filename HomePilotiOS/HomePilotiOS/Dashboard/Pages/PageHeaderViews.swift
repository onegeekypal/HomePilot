import SwiftUI
import shared

/// The page title is also the way to every other page: Home, rooms, categories, dashboards.
struct PageTitleMenu: View {
    let title: String
    let navigation: [DashboardNavigationEntryUiState]
    let current: DashboardRoute
    let onSelect: (DashboardRoute) -> Void
    var onNewDashboard: (() -> Void)? = nil

    var body: some View {
        Menu {
            section(.home, title: nil)
            section(.room, title: "Rooms")
            section(.category, title: "Categories")
            section(.custom, title: "Dashboards")
            if let onNewDashboard {
                Section {
                    Button("New Dashboard…", systemImage: "plus", action: onNewDashboard)
                }
            }
        } label: {
            HStack(alignment: .firstTextBaseline, spacing: Theme.Space.x8) {
                Text(title)
                    .font(Font.hpLargeTitle)
                    .foregroundStyle(Color.hpText)
                    .lineLimit(1)
                    .minimumScaleFactor(0.6)
                Image(systemName: "chevron.down")
                    .font(.title3.weight(.bold))
                    .foregroundStyle(Color.hpTextSecondary)
                    .accessibilityHidden(true)
            }
            .frame(minHeight: 44, alignment: .leading)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .tint(Color.hpText)
        .accessibilityLabel("\(title), choose page")
        .accessibilityIdentifier("pageTitleMenu")
    }

    @ViewBuilder private func section(_ kind: DashboardRouteKind, title: String?) -> some View {
        let entries = navigation.filter { $0.route.kind == kind }
        if !entries.isEmpty {
            Section(title ?? "") {
                ForEach(entries, id: \.route) { entry in
                    Button {
                        onSelect(entry.route)
                    } label: {
                        Label(entry.title, systemImage: symbol(for: entry))
                    }
                    .disabled(entry.route == current)
                }
            }
        }
    }

    private func symbol(for entry: DashboardNavigationEntryUiState) -> String {
        switch entry.route.kind {
        case .home: return "house"
        case .room: return entry.icon.flatMap(RoomIcon.symbol(mdiIcon:)) ?? "square.split.bottomrightquarter"
        case .category: return DashboardCategory.entries.first { $0.name == entry.route.id }.map(\.symbol) ?? "square.grid.2x2"
        default: return entry.icon ?? "rectangle.grid.2x2"
        }
    }
}

/// "Lights 2 on · Climate 21° · Security Locked". Each chip opens its category page.
struct StatusChipsRow: View {
    let chips: [DashboardStatusChipUiState]
    let onSelect: (DashboardCategory) -> Void

    var body: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: Theme.Space.x8) {
                ForEach(chips, id: \.category) { chip in
                    StatusChip(
                        systemImage: chip.category.symbol,
                        title: chip.title,
                        value: chip.temperature.map { "\($0.doubleValue.formatted(.number.precision(.fractionLength(0...1))))°" } ?? chip.value,
                        tint: ColorRole(chip.tone.role).colors.glyph,
                        filled: chip.tone.filled
                    ) { onSelect(chip.category) }
                    .accessibilityIdentifier("statusChip_\(chip.category.name)")
                }
            }
            .padding(.vertical, 2)
        }
        .scrollClipDisabled()
    }
}

/// The dashboard's attention banner: only shown while something needs action.
extension AttentionBanner {
    init(issues: [DashboardOverviewIssue]) {
        self.init(items: issues.map { issue in
            AttentionItem(
                id: issue.entityId,
                systemImage: Self.symbol(issue.category),
                title: issue.title,
                message: Self.label(issue.category),
                // A low battery is a quiet warning; everything else here is a safety alert.
                severity: issue.category == .lowbattery ? .notice : .safety
            )
        })
    }

    private static func symbol(_ category: DashboardAttentionCategory) -> String {
        switch category {
        case .smoke: "smoke.fill"
        case .gas: "aqi.high"
        case .moisture: "drop.fill"
        case .lowbattery: "battery.25percent"
        default: "exclamationmark.triangle.fill"
        }
    }

    private static func label(_ category: DashboardAttentionCategory) -> String {
        switch category {
        case .smoke: "Smoke detected"
        case .gas: "Gas detected"
        case .moisture: "Leak detected"
        case .lowbattery: "Battery low"
        default: "Safety alert"
        }
    }
}

/// Scenes as one-tap pills. A pill shows progress while its scene starts, and why it failed.
struct ScenesRow: View {
    let scenes: [DashboardSceneUiState]
    let isEnabled: Bool
    let onActivate: (DashboardSceneUiState) -> Void

    var body: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: Theme.Space.x8) {
                ForEach(scenes, id: \.identity) { scene in
                    ScenePill(
                        title: scene.title,
                        systemImage: scene.isScript ? "play.fill" : "sparkles",
                        isPending: scene.isPending,
                        errorText: scene.error
                    ) { onActivate(scene) }
                    .disabled(!isEnabled || !scene.isAvailable || scene.isPending || scene.isScript)
                    .accessibilityIdentifier("scene_\(scene.entityId)")
                }
            }
            .padding(.vertical, 2)
        }
        .scrollClipDisabled()
    }
}

extension DashboardCategory {
    var symbol: String {
        switch self {
        case .lights: "lightbulb.fill"
        case .climate: "thermometer.medium"
        case .blinds: "blinds.horizontal.closed"
        case .security: "lock.fill"
        default: "switch.2"
        }
    }
}

/// Shown when a layout change could not be saved, or the saved layout file can't be read.
/// For an unreadable file the only way forward is an explicit reset, so it asks first.
struct LayoutErrorBanner: View {
    let message: String
    let isUnsupportedFile: Bool
    let onDismiss: () -> Void
    let onReset: () -> Void
    @State private var confirmReset = false

    var body: some View {
        VStack(alignment: .leading, spacing: Theme.Space.x8) {
            Label {
                Text(message).foregroundStyle(Color.hpText)
            } icon: {
                Image(systemName: "exclamationmark.triangle.fill").foregroundStyle(Color.hpAttentionText)
            }
            .font(.subheadline)
            if isUnsupportedFile {
                HPButton("Reset Page Layouts", variant: .destructive) { confirmReset = true }
                    .accessibilityIdentifier("layoutErrorReset")
            } else {
                HPButton("Dismiss", variant: .secondary, action: onDismiss)
                    .accessibilityIdentifier("layoutErrorDismiss")
            }
        }
        .padding(Theme.Space.x16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .cardSurface()
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("layoutErrorBanner")
        .confirmationDialog("Reset page layouts?", isPresented: $confirmReset, titleVisibility: .visible) {
            Button("Reset Page Layouts", role: .destructive, action: onReset)
        } message: {
            Text("Favourites, page changes, room cards and custom dashboards go back to the defaults for every connection. Your devices and Home Assistant are not affected.")
        }
    }
}

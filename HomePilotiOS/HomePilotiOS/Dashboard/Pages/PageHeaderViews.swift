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
    @ScaledMetric(relativeTo: .subheadline) private var disc: CGFloat = 28

    var body: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: Theme.Space.x8) {
                ForEach(chips, id: \.category) { chip in
                    Button { onSelect(chip.category) } label: { label(for: chip) }
                        .buttonStyle(.plain)
                        .accessibilityLabel("\(chip.title), \(chip.value)")
                        .accessibilityHint("Opens \(chip.title)")
                        .accessibilityIdentifier("statusChip_\(chip.category.name)")
                }
            }
            .padding(.vertical, 2)
        }
        .scrollClipDisabled()
    }

    private func label(for chip: DashboardStatusChipUiState) -> some View {
        let tint = ColorRole(chip.tone.role).colors.glyph
        let filled = chip.tone.filled
        return HStack(spacing: Theme.Space.x8) {
            Image(systemName: chip.category.symbol)
                .font(.hpLabel)
                .foregroundStyle(filled ? Color.hpOnGlyph : tint)
                .frame(width: disc, height: disc)
                .background(filled ? tint : tint.opacity(0.14), in: Circle())
            VStack(alignment: .leading, spacing: 0) {
                Text(chip.title).font(.hpCaption).foregroundStyle(Color.hpTextSecondary)
                Text(chip.temperature.map { "\($0.doubleValue.formatted(.number.precision(.fractionLength(0...1))))°" } ?? chip.value)
                    .font(.hpLabel).monospacedDigit().foregroundStyle(Color.hpText)
            }
            .lineLimit(1)
        }
        .padding(.leading, Theme.Space.x8)
        .padding(.trailing, Theme.Space.x16)
        .frame(minHeight: 44)
        .background(Color.hpCard, in: Capsule())
        .overlay { Capsule().strokeBorder(Color.hpOutline, lineWidth: 0.5) }
    }
}

/// Only shown while something needs action: a leak, smoke, a low battery.
struct AttentionBanner: View {
    let issues: [DashboardOverviewIssue]
    @ScaledMetric(relativeTo: .body) private var disc: CGFloat = 32

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            ForEach(Array(issues.enumerated()), id: \.element.entityId) { index, issue in
                if index > 0 { Divider().padding(.leading, 56) }
                HStack(spacing: Theme.Space.x12) {
                    Image(systemName: symbol(issue.category))
                        .font(.hpBody.weight(.semibold))
                        .foregroundStyle(isSafety(issue.category) ? Color.hpOnGlyph : text)
                        .frame(width: disc, height: disc)
                        .background(isSafety(issue.category) ? Color.hpAttentionGlyph : text.opacity(0.08), in: Circle())
                        .accessibilityHidden(true)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(issue.title).font(Font.hpLabel).lineLimit(2)
                        Text(label(issue.category)).font(.hpFootnote).foregroundStyle(hasSafetyIssue ? text : Color.hpTextSecondary)
                    }
                    Spacer(minLength: 0)
                }
                .padding(.horizontal, Theme.Space.x12)
                .padding(.vertical, 10)
                .accessibilityElement(children: .combine)
            }
        }
        .foregroundStyle(text)
        .background(hasSafetyIssue ? Color.hpAttentionFill : .hpCard, in: RoundedRectangle(cornerRadius: Theme.Radius.lg, style: .continuous))
        .overlay {
            RoundedRectangle(cornerRadius: Theme.Radius.lg, style: .continuous)
                .strokeBorder(hasSafetyIssue ? Color.hpAttentionGlyph.opacity(0.35) : .hpOutline, lineWidth: 1)
        }
        .accessibilityIdentifier("attentionBanner")
    }

    private func symbol(_ category: DashboardAttentionCategory) -> String {
        switch category {
        case .smoke: "smoke.fill"
        case .gas: "aqi.high"
        case .moisture: "drop.fill"
        case .lowbattery: "battery.25percent"
        default: "exclamationmark.triangle.fill"
        }
    }

    /// A low battery is a quiet warning; everything else here is a safety alert.
    private func isSafety(_ category: DashboardAttentionCategory) -> Bool { category != .lowbattery }

    private var hasSafetyIssue: Bool { issues.contains { isSafety($0.category) } }

    private var text: Color { hasSafetyIssue ? .hpAttentionInk : .hpText }

    private func label(_ category: DashboardAttentionCategory) -> String {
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
                    Button { onActivate(scene) } label: {
                        HStack(spacing: Theme.Space.x8) {
                            if scene.isPending {
                                ProgressView().controlSize(.small)
                            } else {
                                Image(systemName: scene.error == nil ? (scene.isScript ? "play.fill" : "sparkles") : "exclamationmark.circle")
                                    .foregroundStyle(scene.error == nil ? Color.accentColor : Color.hpAttentionText)
                            }
                            Text(scene.title).lineLimit(1)
                        }
                        .font(.hpLabel)
                        .padding(.horizontal, Theme.Space.x16)
                        .frame(minHeight: 44)
                        .background(Color.hpCard, in: Capsule())
                        .overlay { Capsule().strokeBorder(Color.hpOutline, lineWidth: 0.5) }
                    }
                    .buttonStyle(.plain)
                    .disabled(!isEnabled || !scene.isAvailable || scene.isPending || scene.isScript)
                    .accessibilityHint(scene.error ?? "Activates scene")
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
            HStack {
                if isUnsupportedFile {
                    Button("Reset Page Layouts", role: .destructive) { confirmReset = true }
                        .buttonStyle(.borderedProminent)
                        .accessibilityIdentifier("layoutErrorReset")
                } else {
                    Button("Dismiss", action: onDismiss)
                        .buttonStyle(.bordered)
                        .accessibilityIdentifier("layoutErrorDismiss")
                }
            }
            .buttonBorderShape(.capsule)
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

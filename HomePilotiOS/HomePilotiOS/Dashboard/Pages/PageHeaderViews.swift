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
            HStack(alignment: .firstTextBaseline, spacing: 6) {
                Text(title)
                    .font(DashboardDesign.display)
                    .foregroundStyle(.primary)
                    .lineLimit(1)
                    .minimumScaleFactor(0.6)
                Image(systemName: "chevron.down")
                    .font(.title3.weight(.bold))
                    .foregroundStyle(.secondary)
                    .accessibilityHidden(true)
            }
            .frame(minHeight: 44, alignment: .leading)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .tint(.primary)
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
            HStack(spacing: DashboardDesign.spaceS) {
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
        let tint = chip.category.tint
        return HStack(spacing: 8) {
            Image(systemName: chip.category.symbol)
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(chip.isActive ? Color.white : tint)
                .frame(width: disc, height: disc)
                .background(chip.isActive ? tint : tint.opacity(0.14), in: Circle())
            VStack(alignment: .leading, spacing: 0) {
                Text(chip.title).font(.caption).foregroundStyle(.secondary)
                Text(chip.temperature.map { "\($0.doubleValue.formatted(.number.precision(.fractionLength(0...1))))°" } ?? chip.value)
                    .font(.subheadline.weight(.semibold)).monospacedDigit().foregroundStyle(.primary)
            }
            .lineLimit(1)
        }
        .padding(.leading, 6)
        .padding(.trailing, 14)
        .frame(minHeight: 44)
        .background(DashboardDesign.surface, in: Capsule())
        .overlay { Capsule().strokeBorder(DashboardDesign.cardOutline, lineWidth: 0.5) }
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
                HStack(spacing: 12) {
                    Image(systemName: symbol(issue.category))
                        .font(.body.weight(.semibold))
                        .foregroundStyle(.white)
                        .frame(width: disc, height: disc)
                        .background(tint(issue.category), in: Circle())
                        .accessibilityHidden(true)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(issue.title).font(DashboardDesign.cardTitle).lineLimit(2)
                        Text(label(issue.category)).font(.footnote).foregroundStyle(.secondary)
                    }
                    Spacer(minLength: 0)
                }
                .padding(.horizontal, 12)
                .padding(.vertical, 10)
                .accessibilityElement(children: .combine)
            }
        }
        .background(tint(issues.first?.category).opacity(0.10), in: RoundedRectangle(cornerRadius: 18, style: .continuous))
        .overlay {
            RoundedRectangle(cornerRadius: 18, style: .continuous)
                .strokeBorder(tint(issues.first?.category).opacity(0.35), lineWidth: 1)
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

    private func tint(_ category: DashboardAttentionCategory?) -> Color {
        category == nil || category == .lowbattery ? .orange : .red
    }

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
            HStack(spacing: DashboardDesign.spaceS) {
                ForEach(scenes, id: \.identity) { scene in
                    Button { onActivate(scene) } label: {
                        HStack(spacing: 8) {
                            if scene.isPending {
                                ProgressView().controlSize(.small)
                            } else {
                                Image(systemName: scene.error == nil ? (scene.isScript ? "play.fill" : "sparkles") : "exclamationmark.circle")
                                    .foregroundStyle(scene.error == nil ? DashboardDesign.accent : Color.red)
                            }
                            Text(scene.title).lineLimit(1)
                        }
                        .font(.subheadline.weight(.semibold))
                        .padding(.horizontal, 16)
                        .frame(minHeight: 44)
                        .background(DashboardDesign.surface, in: Capsule())
                        .overlay { Capsule().strokeBorder(DashboardDesign.cardOutline, lineWidth: 0.5) }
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

    var tint: Color {
        switch self {
        case .lights: Color("CardAmber")
        case .climate: Color("CardTerracotta")
        case .blinds: Color("CardBlue")
        case .security: Color("CardSage")
        default: Color("CardTeal")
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
        VStack(alignment: .leading, spacing: DashboardDesign.spaceS) {
            Label(message, systemImage: "exclamationmark.triangle.fill")
                .font(.subheadline)
                .foregroundStyle(.primary)
                .symbolRenderingMode(.multicolor)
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
        .padding(DashboardDesign.spaceM)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Color.orange.opacity(0.14), in: RoundedRectangle(cornerRadius: 18, style: .continuous))
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("layoutErrorBanner")
        .confirmationDialog("Reset page layouts?", isPresented: $confirmReset, titleVisibility: .visible) {
            Button("Reset Page Layouts", role: .destructive, action: onReset)
        } message: {
            Text("Favourites, page changes, room cards and custom dashboards go back to the defaults for every connection. Your devices and Home Assistant are not affected.")
        }
    }
}

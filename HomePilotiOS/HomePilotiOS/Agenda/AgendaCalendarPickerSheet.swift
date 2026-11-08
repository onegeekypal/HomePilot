import SwiftUI
import EventKit
import shared

// ─────────────────────────────────────────────────────────────────────────────
// AgendaCalendarPickerSheet
//
// Receives plain Swift values from AgendaScreen so there are no KMM type casts.
//   • haCalendarIds   — [String] snapshot of viewModel.calendarEntityIds
//   • hiddenIds       — Binding<Set<String>> so toggles update AgendaScreen state
//   • onToggle        — calls viewModel.toggleCalendarVisibility(id:)
// ─────────────────────────────────────────────────────────────────────────────

struct AgendaCalendarPickerSheet: View {

    // Passed in from AgendaScreen as plain Swift types — no KMM bridging needed here.
    let haCalendarIds: [String]
    @Binding var hiddenIds: Set<String>
    let onToggle: (String) -> Void

    @ObservedObject var appleService: AppleCalendarService
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            List {
                haSection
                appleSection
            }
            .navigationTitle("Calendars")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") { dismiss() }
                }
            }
        }
        .task {
            await appleService.loadCalendarsIfNeeded()
        }
    }

    // ── HA calendars ──────────────────────────────────────────────────────────

    @ViewBuilder private var haSection: some View {
        if !haCalendarIds.isEmpty {
            Section("Home Assistant") {
                ForEach(haCalendarIds, id: \.self) { id in
                    calendarRow(
                        label: friendlyName(forEntityId: id),
                        subtitle: id,
                        color: nil,
                        id: id
                    )
                }
            }
        }
    }

    // ── Apple calendars ───────────────────────────────────────────────────────

    @ViewBuilder private var appleSection: some View {
        Section("On My iPhone") {
            switch appleService.authorizationStatus {
            case .authorized, .fullAccess:
                if appleService.isLoadingCalendars {
                    HStack(spacing: 10) {
                        ProgressView()
                            .controlSize(.small)
                        Text("Loading calendars...")
                            .foregroundStyle(.secondary)
                    }
                } else if appleService.availableCalendars.isEmpty {
                    Text("No calendars found")
                        .foregroundStyle(.secondary)
                } else {
                    Text("iPhone calendars are shown read-only in HomePilot.")
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                    ForEach(appleService.availableCalendars) { cal in
                        calendarRow(
                            label: cal.title,
                            subtitle: "Read-only",
                            color: Color(hex: cal.colorHex),
                            id: cal.id
                        )
                    }
                }
            default:
                Button {
                    Task { _ = await appleService.requestAccess() }
                } label: {
                    Label("Grant Calendar Access", systemImage: "calendar.badge.plus")
                }
            }
        }
    }

    // ── Shared row ────────────────────────────────────────────────────────────

    private func calendarRow(label: String, subtitle: String? = nil, color: Color?, id: String) -> some View {
        HStack(spacing: 12) {
            if let color {
                Circle()
                    .fill(color)
                    .frame(width: 12, height: 12)
            } else {
                Image(systemName: "house")
                    .font(.system(size: 12, weight: .semibold))
                    .foregroundStyle(.secondary)
                    .frame(width: 12, height: 12)
            }
            VStack(alignment: .leading, spacing: 2) {
                Text(label)
                    .font(.body)
                if let subtitle, subtitle != label {
                    Text(subtitle)
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
            }
            Spacer()
            Toggle("", isOn: Binding(
                get: { !hiddenIds.contains(id) },
                set: { _ in
                    onToggle(id)
                    if hiddenIds.contains(id) {
                        hiddenIds.remove(id)
                    } else {
                        hiddenIds.insert(id)
                    }
                }
            ))
            .labelsHidden()
        }
    }

    private func friendlyName(forEntityId id: String) -> String {
        let rawName = id.split(separator: ".", maxSplits: 1).last.map(String.init) ?? id
        return rawName
            .split(separator: "_")
            .map { word in
                word.prefix(1).uppercased() + word.dropFirst()
            }
            .joined(separator: " ")
    }
}

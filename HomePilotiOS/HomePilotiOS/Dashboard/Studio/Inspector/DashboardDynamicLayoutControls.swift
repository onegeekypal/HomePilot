import SwiftUI
import shared

struct DashboardDynamicLayoutControls: View {
    @Binding var definition: DashboardDynamicBlockDefinition

    var body: some View {
        Section("Layout") {
            if definition.source.kind == .rooms {
                Picker("Show rooms as", selection: Binding(get: { definition.presentation }, set: { definition = definition.withPresentation(value: $0) })) {
                    Text("Summary").tag(DashboardDynamicPresentation.roomsummaries)
                    Text("Controls").tag(DashboardDynamicPresentation.roomcontrols)
                    Text("Expanded").tag(DashboardDynamicPresentation.expandedrooms)
                }
                responsiveLayoutControls(
                    title: "Room arrangement",
                    layout: definition.resolvedRoomLayout(),
                    arrangement: { window, value in definition = definition.withRoomLayout(windowClass: window, value: value) },
                    columns: { window, value in definition = definition.withRoomColumns(windowClass: window, value: value) },
                    follow: { window in definition = definition.withRoomLayoutFollowing(windowClass: window) },
                    followArrangement: { window in definition = definition.withRoomArrangementFollowing(windowClass: window) },
                    followColumns: { window in definition = definition.withRoomColumnsFollowing(windowClass: window) }
                )
                if definition.presentation == .roomcontrols {
                    Text("Up to four controls. Favorite devices appear first.")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
                if definition.presentation != .roomsummaries {
                    roomControls
                }
            } else {
                deviceControls
            }
            if definition.source.kind == .room || definition.source.kind == .rooms {
                Picker("Room composition", selection: Binding(get: { definition.roomDesign }, set: { definition = definition.withRoomDesign(value: $0) })) {
                    Text("Ledger").tag(DashboardRoomDesign.ledger)
                    Text("Panels").tag(DashboardRoomDesign.panels)
                    Text("Device grid").tag(DashboardRoomDesign.devicegrid)
                }
                Text("Changes grouping surfaces only. It does not change membership, order, favorites, hidden devices, or card variants.")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
        }
        if definition.source.kind == .category {
            Section("Content") {
                Toggle("Group lights by room", isOn: Binding(get: { definition.groupByRoom }, set: { definition = definition.withGrouping(value: $0) }))
                Text("Grouping changes organization, not which lights are shown.")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
            Section("Behavior") {
                Toggle("Allow All Off", isOn: Binding(get: { definition.aggregateActions }, set: { definition = definition.withAggregateActions(value: $0) }))
                Text("This enables a live light command on the dashboard, not an editor action.")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
        }
    }

    @ViewBuilder private var devicePresentationChoices: some View {
        Text("Compact").tag(DashboardDynamicPresentation.compact)
        Text("Standard").tag(DashboardDynamicPresentation.standard)
        Text("Detailed").tag(DashboardDynamicPresentation.detailed)
        Text("Categories").tag(DashboardDynamicPresentation.categories)
    }

    private var roomControls: some View {
        Group {
            responsiveLayoutControls(
                title: "Device arrangement",
                layout: definition.resolvedDeviceLayout(),
                arrangement: { window, value in definition = definition.withDeviceLayout(windowClass: window, value: value) },
                columns: { window, value in definition = definition.withDeviceColumns(windowClass: window, value: value) },
                follow: { window in definition = definition.withDeviceLayoutFollowing(windowClass: window) },
                followArrangement: { window in definition = definition.withDeviceArrangementFollowing(windowClass: window) },
                followColumns: { window in definition = definition.withDeviceColumnsFollowing(windowClass: window) }
            )
            if definition.presentation == .expandedrooms {
                Picker("Device detail", selection: Binding(get: { definition.roomPresentation }, set: { definition = definition.withRoomPresentation(value: $0) })) { devicePresentationChoices }
            }
            if definition.presentation != .roomsummaries {
                Toggle("Allow individual rooms to collapse", isOn: Binding(get: { definition.roomsCollapsible }, set: { definition = definition.withRoomsCollapsible(value: $0) }))
            }
            advancedDeviceAppearance
        }
    }

    private var deviceControls: some View {
        Group {
            responsiveLayoutControls(
                title: "Device arrangement",
                layout: definition.resolvedDeviceLayout(),
                arrangement: { window, value in definition = definition.withDeviceLayout(windowClass: window, value: value) },
                columns: { window, value in definition = definition.withDeviceColumns(windowClass: window, value: value) },
                follow: { window in definition = definition.withDeviceLayoutFollowing(windowClass: window) },
                followArrangement: { window in definition = definition.withDeviceArrangementFollowing(windowClass: window) },
                followColumns: { window in definition = definition.withDeviceColumnsFollowing(windowClass: window) }
            )
            Picker("Device detail", selection: Binding(get: { definition.presentation }, set: { definition = definition.withPresentation(value: $0) })) { devicePresentationChoices }
            advancedDeviceAppearance
        }
    }

    private var advancedDeviceAppearance: some View {
        DisclosureGroup("Advanced device appearance") {
            Picker("Default card appearance", selection: Binding(get: { definition.cardPresentation }, set: { definition = definition.withCardPresentation(value: $0) })) { cardChoices }
        }
    }

    private func responsiveLayoutControls(
        title: String,
        layout: DashboardResponsiveLayout,
        arrangement: @escaping (DashboardWindowClass, DashboardDynamicLayout) -> Void,
        columns: @escaping (DashboardWindowClass, Int32) -> Void,
        follow: @escaping (DashboardWindowClass) -> Void,
        followArrangement: @escaping (DashboardWindowClass) -> Void,
        followColumns: @escaping (DashboardWindowClass) -> Void
    ) -> some View {
        DashboardDynamicResponsiveLayoutEditor(
            title: title,
            layout: layout,
            arrangement: arrangement,
            columns: columns,
            follow: follow,
            followArrangement: followArrangement,
            followColumns: followColumns
        )
    }

    @ViewBuilder private var cardChoices: some View {
        Text("Automatic").tag(DashboardDynamicCardPresentation.automatic)
        Text("Compact").tag(DashboardDynamicCardPresentation.compact)
        Text("Control").tag(DashboardDynamicCardPresentation.control)
        Text("Detailed").tag(DashboardDynamicCardPresentation.detailed)
    }
}

struct DashboardDynamicRoomOptionsEditor: View {
    @Binding var definition: DashboardDynamicBlockDefinition
    let room: DashboardDynamicRoomOption
    @State private var pendingResetRoomAreaId: String?

    var body: some View {
        DisclosureGroup(overrideTitle) {
            if hasRoomOverride {
                Label("This room overrides block defaults.", systemImage: "slider.horizontal.3")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            } else {
                Text("Changes apply only to \(room.title) in this Rooms block.")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
            Picker("Room composition", selection: Binding(get: { options.roomDesign }, set: { definition = definition.withRoomDesignOverride(areaId: room.areaId, value: $0) })) {
                Text("Ledger").tag(DashboardRoomDesign.ledger)
                Text("Panels").tag(DashboardRoomDesign.panels)
                Text("Device grid").tag(DashboardRoomDesign.devicegrid)
            }
            DashboardDynamicResponsiveLayoutEditor(
                title: "Device arrangement",
                layout: options.deviceLayout,
                followBlockDefaults: hasDeviceLayoutOverride ? { definition = definition.withRoomDeviceLayoutFollowingBlockDefaults(areaId: room.areaId) } : nil,
                arrangement: { window, value in definition = definition.withRoomDeviceLayout(areaId: room.areaId, windowClass: window, value: value) },
                columns: { window, value in definition = definition.withRoomDeviceColumns(areaId: room.areaId, windowClass: window, value: value) },
                follow: { window in definition = definition.withRoomDeviceLayoutFollowing(areaId: room.areaId, windowClass: window) },
                followArrangement: { window in definition = definition.withRoomDeviceArrangementFollowing(areaId: room.areaId, windowClass: window) },
                followColumns: { window in definition = definition.withRoomDeviceColumnsFollowing(areaId: room.areaId, windowClass: window) }
            )
            if definition.presentation != .roomcontrols {
                Picker("Device detail", selection: Binding(get: { options.presentation }, set: { definition = definition.withRoomContentPresentation(areaId: room.areaId, value: $0) })) { presentationChoices }
            }
            DisclosureGroup("Advanced device appearance") {
                Picker("Default card appearance", selection: Binding(get: { options.cardPresentation }, set: { definition = definition.withRoomCardPresentation(areaId: room.areaId, value: $0) })) { cardChoices }
            }
            if definition.presentation != .roomsummaries {
                Toggle("Allow individual rooms to collapse", isOn: Binding(get: { options.collapsible }, set: { definition = definition.withRoomCollapsible(areaId: room.areaId, value: $0) }))
            }
            if hasRoomOverride {
                Text("Resets this room's composition, device arrangement, detail, card appearance, and collapse setting. Individual device variants stay unchanged.")
                    .font(.caption)
                    .foregroundStyle(.secondary)
                Button("Use this block's defaults", systemImage: "arrow.uturn.backward") { pendingResetRoomAreaId = room.areaId }
            }
        }
        .confirmationDialog("Use defaults for \(room.title)?", isPresented: resetConfirmationIsPresented, titleVisibility: .visible) {
            Button("Use defaults for this Rooms block", role: .destructive) {
                if let areaId = pendingResetRoomAreaId { definition = definition.resetRoomOptions(areaId: areaId) }
                pendingResetRoomAreaId = nil
            }
            Button("Cancel", role: .cancel) { pendingResetRoomAreaId = nil }
        } message: {
            Text("This resets only overridden room-level fields: \(overriddenRoomFieldNames.joined(separator: ", ")). Individual device variants stay unchanged.")
        }
    }

    private var options: DashboardDynamicRoomOptions { definition.roomOptions(areaId: room.areaId) }
    private var roomOverride: DashboardDynamicRoomOverride? { definition.overrides.roomOverrides[room.areaId] }
    private var hasRoomOverride: Bool { roomOverride != nil }
    private var hasDeviceLayoutOverride: Bool { roomOverride?.deviceLayout != nil }
    private var overrideTitle: String { hasRoomOverride ? "Advanced options • Overridden" : "Advanced options" }
    private var resetConfirmationIsPresented: Binding<Bool> { Binding(get: { pendingResetRoomAreaId != nil }, set: { if !$0 { pendingResetRoomAreaId = nil } }) }
    private var overriddenRoomFieldNames: [String] {
        guard let override = roomOverride else { return [] }
        var fields: [String] = []
        if override.roomDesign != nil { fields.append("room composition") }
        if override.deviceLayout != nil { fields.append("device arrangement") }
        if override.presentation != nil { fields.append("device detail") }
        if override.cardPresentation != nil { fields.append("default card appearance") }
        if override.collapsible != nil { fields.append("collapse setting") }
        return fields
    }
    @ViewBuilder private var presentationChoices: some View { Text("Compact").tag(DashboardDynamicPresentation.compact); Text("Standard").tag(DashboardDynamicPresentation.standard); Text("Detailed").tag(DashboardDynamicPresentation.detailed); Text("Categories").tag(DashboardDynamicPresentation.categories) }
    @ViewBuilder private var cardChoices: some View { Text("Automatic").tag(DashboardDynamicCardPresentation.automatic); Text("Compact").tag(DashboardDynamicCardPresentation.compact); Text("Control").tag(DashboardDynamicCardPresentation.control); Text("Detailed").tag(DashboardDynamicCardPresentation.detailed) }
}

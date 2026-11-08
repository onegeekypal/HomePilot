@preconcurrency import KMPNativeCoroutinesAsync
import Combine
import KMPObservableViewModelSwiftUI
import SwiftUI
@preconcurrency import shared

/// Reusable List content for dynamic blocks. It deliberately contains no navigation or persistence policy.
struct DashboardDynamicBlockConfigurationContent: View {
    @Binding var definition: DashboardDynamicBlockDefinition
    @StateViewModel var viewModel: DashboardViewModel
    let blockId: String
    var showsPreview = false
    var onDefinitionChanged: () -> Void = {}
    @State private var pendingSource: PendingDynamicSource?

    init(definition: Binding<DashboardDynamicBlockDefinition>, viewModel: DashboardViewModel, blockId: String, showsPreview: Bool = false, onDefinitionChanged: @escaping () -> Void = {}) {
        _definition = definition
        _viewModel = StateViewModel(wrappedValue: viewModel)
        self.blockId = blockId
        self.showsPreview = showsPreview
        self.onDefinitionChanged = onDefinitionChanged
    }

    var body: some View {
        Section("Source") {
            Picker("Show", selection: Binding(get: { definition.source.kind }, set: changeSource)) {
                Text("Room").tag(DashboardDynamicSourceKind.room)
                Text("Rooms").tag(DashboardDynamicSourceKind.rooms)
                Text("Lights").tag(DashboardDynamicSourceKind.category)
                Text("Unassigned devices").tag(DashboardDynamicSourceKind.unassigned)
            }
            if definition.source.kind == .room {
                Text("Devices from one selected room").font(.caption).foregroundStyle(.secondary)
                Picker("Room", selection: Binding(get: { definition.source.areaId ?? "" }, set: { changeSource(kind: .room, areaId: $0) })) {
                    Text("Choose a room").tag("")
                    ForEach(viewModel.editorState.areas, id: \.id) { area in Text(area.name).tag(area.id) }
                }
            } else if definition.source.kind == .rooms {
                Text("A collection of discovered rooms. Hide and order rooms without changing Home Assistant membership.")
                    .font(.caption).foregroundStyle(.secondary)
            } else if definition.source.kind == .unassigned {
                Text("Non-light controls and sensors without a Home Assistant room. Hidden, disabled and diagnostic entries are excluded.")
                    .font(.caption).foregroundStyle(.secondary)
            } else {
                Text("Light controls discovered from Home Assistant.").font(.caption).foregroundStyle(.secondary)
            }
        }
        .confirmationDialog("Changing source resets these settings: \(affectedCustomizations.joined(separator: ", ")).", isPresented: Binding(get: { pendingSource != nil }, set: { if !$0 { pendingSource = nil } }), titleVisibility: .visible) {
            Button("Change Source", role: .destructive) {
                if let pendingSource { applySource(kind: pendingSource.kind, areaId: pendingSource.areaId) }
            }
            Button("Cancel", role: .cancel) { pendingSource = nil }
        }
        DashboardDynamicLayoutControls(definition: trackedDefinition)
        if showsPreview {
            Section("Live Preview") {
                DashboardDynamicBlockView(state: livePreview, widthClass: .narrow, viewModel: viewModel, isPreview: true)
            }
        }
        if definition.source.kind == .unassigned {
            Section("Visibility") {
                DashboardUnassignedSelectionControls(definition: trackedDefinition, viewModel: viewModel, blockId: blockId)
            }
        } else {
        DisclosureGroup(entitySectionTitle) {
            ForEach(livePreview.entities, id: \.identity) { option in
                HStack {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(option.title)
                        Text(option.entityId).font(.caption).foregroundStyle(.secondary)
                    }
                    Spacer()
                    Button(option.favorite ? "Unfavorite" : "Favorite", systemImage: option.favorite ? "star.fill" : "star") {
                        update { $0.withFavorite(identity: option.identity, value: !option.favorite) }
                    }
                    .labelStyle(.iconOnly).frame(minWidth: 44, minHeight: 44)
                    Menu {
                        Button("Automatic") { update { $0.withEntityPresentation(identity: option.identity, variant: nil) } }
                        ForEach(option.variants, id: \.name) { variant in
                            Button(variant.name) { update { $0.withEntityPresentation(identity: option.identity, variant: variant) } }
                        }
                    } label: {
                        Image(systemName: "rectangle.3.group").frame(width: 44, height: 44)
                    }
                    .accessibilityLabel("Card presentation for \(option.title)")
                    Button(option.hidden ? "Restore" : "Hide", systemImage: option.hidden ? "eye" : "eye.slash") {
                        update { $0.withHidden(identity: option.identity, value: !option.hidden) }
                    }
                    .labelStyle(.iconOnly).frame(minWidth: 44, minHeight: 44)
                }
            }
        }
        .buttonStyle(.borderless)
        }
        if definition.source.kind == .rooms {
            DisclosureGroup("Rooms") {
                ForEach(livePreview.rooms, id: \.areaId) { room in
                    HStack {
                        Text(room.title)
                        Spacer()
                        Button(room.hidden ? "Show" : "Hide", systemImage: room.hidden ? "eye" : "eye.slash") {
                            update { $0.withRoomHidden(areaId: room.areaId, value: !room.hidden) }
                        }
                        .labelStyle(.iconOnly).frame(minWidth: 44, minHeight: 44)
                        Button("Earlier", systemImage: "arrow.up") { moveRoom(room.areaId, earlier: true) }
                            .labelStyle(.iconOnly).frame(minWidth: 44, minHeight: 44)
                        Button("Later", systemImage: "arrow.down") { moveRoom(room.areaId, earlier: false) }
                            .labelStyle(.iconOnly).frame(minWidth: 44, minHeight: 44)
                    }
                    DashboardDynamicRoomOptionsEditor(definition: trackedDefinition, room: room)
                }
            }
            .buttonStyle(.borderless)
        }
        if let error = definition.validationError() { Section { Text(error).foregroundStyle(.red) } }
    }

    private var trackedDefinition: Binding<DashboardDynamicBlockDefinition> {
        Binding(get: { definition }, set: { next in update { _ in next } })
    }

    private func update(_ transform: (DashboardDynamicBlockDefinition) -> DashboardDynamicBlockDefinition) {
        definition = transform(definition)
        onDefinitionChanged()
    }

    private func changeSource(_ kind: DashboardDynamicSourceKind) { changeSource(kind: kind, areaId: kind == .room ? definition.source.areaId : nil) }
    private func changeSource(kind: DashboardDynamicSourceKind, areaId: String?) {
        let next = PendingDynamicSource(kind: kind, areaId: kind == .room ? areaId : nil)
        guard next.kind != definition.source.kind || next.areaId != definition.source.areaId else { return }
        let nextPresentation: DashboardDynamicPresentation = kind == .rooms ? .roomsummaries : .standard
        guard !affectedCustomizations.isEmpty || definition.presentation != nextPresentation else {
            applySource(kind: next.kind, areaId: next.areaId)
            return
        }
        pendingSource = next
    }
    private var affectedCustomizations: [String] {
        let overrides = definition.overrides
        var categories: [String] = []
        if !overrides.favoriteEntities.isEmpty { categories.append("Favorite devices") }
        if !overrides.hiddenEntities.isEmpty { categories.append("Hidden devices") }
        if !overrides.entityOrder.isEmpty { categories.append("Device order") }
        if !overrides.hiddenRooms.isEmpty { categories.append("Hidden rooms") }
        if !overrides.roomOrder.isEmpty { categories.append("Room order") }
        if !overrides.presentationOverrides.isEmpty { categories.append("Device card presentations") }
        if !overrides.roomOverrides.isEmpty { categories.append("Individual room customizations") }
        if definition.source.kind == .unassigned { categories.append("Unassigned device selection") }
        if let pendingSource, definition.presentation != (pendingSource.kind == .rooms ? .roomsummaries : .standard) {
            categories.append(pendingSource.kind == .rooms ? "Show rooms as (reset to Summary)" : "Device detail (reset to Standard)")
        }
        return categories
    }
    private func applySource(kind: DashboardDynamicSourceKind, areaId: String?) {
        update { $0.withSource(kind: kind, areaId: areaId) }
        pendingSource = nil
    }
    private var livePreview: DashboardDynamicBlockUiState { viewModel.previewDynamicBlock(blockId: blockId, definition: definition) }
    private func moveRoom(_ areaId: String, earlier: Bool) {
        var order = definition.overrides.roomOrder
        order += livePreview.rooms.map(\.areaId).filter { !order.contains($0) }
        guard let index = order.firstIndex(of: areaId) else { return }
        let next = earlier ? index - 1 : index + 1
        guard order.indices.contains(next) else { return }
        order.swapAt(index, next)
        update { $0.withRoomOrder(areaIds: order) }
    }
    private var entitySectionTitle: String { definition.source.kind == .category ? "Lights" : "Devices" }
}

struct DashboardDynamicBlockInspectorContent: View {
    let blockId: String
    let modelDefinition: DashboardDynamicBlockDefinition
    @StateViewModel var viewModel: DashboardViewModel
    @EnvironmentObject private var drafts: DashboardDynamicDraftCoordinator

    init(blockId: String, modelDefinition: DashboardDynamicBlockDefinition, viewModel: DashboardViewModel) {
        self.blockId = blockId
        self.modelDefinition = modelDefinition
        _viewModel = StateViewModel(wrappedValue: viewModel)
    }

    var body: some View {
        DashboardDynamicSavedConfigurationContent(
            saver: drafts.saver(blockId: blockId, definition: modelDefinition, viewModel: viewModel),
            modelDefinition: modelDefinition,
            viewModel: viewModel,
            blockId: blockId
        )
    }
}

private struct DashboardDynamicSavedConfigurationContent: View {
    @ObservedObject var saver: DashboardDynamicDraftSaver
    let modelDefinition: DashboardDynamicBlockDefinition
    @StateViewModel var viewModel: DashboardViewModel
    let blockId: String

    var body: some View {
        Group {
            DashboardDynamicBlockConfigurationContent(definition: $saver.definition, viewModel: viewModel, blockId: blockId) {
                saver.submit(saver.definition)
            }
            if let error = saver.saveError {
                Section {
                    Label(error, systemImage: "exclamationmark.triangle.fill").foregroundStyle(.red)
                    Button("Retry dynamic block update", systemImage: "arrow.clockwise", action: saver.retry)
                }
            }
        }
        .onAppear { saver.synchronize(modelDefinition) }
        .onChange(of: String(describing: modelDefinition)) { _, _ in
            saver.synchronize(modelDefinition)
        }
    }
}

/// Keeps pending inspector edits alive for the entire Studio session, including selection changes.
@MainActor final class DashboardDynamicDraftCoordinator: ObservableObject {
    private var savers: [String: DashboardDynamicDraftSaver] = [:]
    @Published private(set) var isSaving = false
    @Published private(set) var hasPendingChanges = false
    @Published private(set) var hasFailures = false

    fileprivate func saver(blockId: String, definition: DashboardDynamicBlockDefinition, viewModel: DashboardViewModel) -> DashboardDynamicDraftSaver {
        if let existing = savers[blockId] { return existing }
        let saver = DashboardDynamicDraftSaver(blockId: blockId, definition: definition, viewModel: viewModel) { [weak self] in
            self?.refreshStatus()
        }
        savers[blockId] = saver
        return saver
    }

    func retryFailures() {
        for saver in savers.values where saver.saveError != nil { saver.retry() }
    }

    func retainBlocks(_ ids: [String]) {
        let retained = Set(ids)
        for id in Array(savers.keys) where !retained.contains(id) {
            savers.removeValue(forKey: id)?.cancel()
        }
        refreshStatus()
    }

    func discard() {
        for saver in savers.values { saver.cancel() }
        savers.removeAll()
        refreshStatus()
    }

    private func refreshStatus() {
        isSaving = savers.values.contains { $0.isSaving }
        hasFailures = savers.values.contains { $0.saveError != nil }
        hasPendingChanges = savers.values.contains { $0.hasPendingChanges }
    }
}

@MainActor private final class DashboardDynamicDraftSaver: ObservableObject {
    private let blockId: String
    private let viewModel: DashboardViewModel
    private var pendingDefinition: DashboardDynamicBlockDefinition?
    private var failedDefinition: DashboardDynamicBlockDefinition?
    private var deferredModelDefinition: DashboardDynamicBlockDefinition?
    private var worker: Task<Void, Never>?
    private let onStatusChanged: () -> Void
    @Published var definition: DashboardDynamicBlockDefinition
    @Published private(set) var isSaving = false
    @Published private(set) var saveError: String?
    var hasPendingChanges: Bool { isSaving || pendingDefinition != nil || failedDefinition != nil }

    init(blockId: String, definition: DashboardDynamicBlockDefinition, viewModel: DashboardViewModel, onStatusChanged: @escaping () -> Void) {
        self.blockId = blockId
        self.definition = definition
        self.viewModel = viewModel
        self.onStatusChanged = onStatusChanged
    }

    func synchronize(_ modelDefinition: DashboardDynamicBlockDefinition) {
        if hasPendingChanges {
            deferredModelDefinition = modelDefinition
        } else {
            definition = modelDefinition
            deferredModelDefinition = nil
        }
    }

    func cancel() {
        worker?.cancel()
        pendingDefinition = nil
        failedDefinition = nil
        saveError = nil
        deferredModelDefinition = nil
    }

    func submit(_ definition: DashboardDynamicBlockDefinition) {
        pendingDefinition = definition
        failedDefinition = nil
        saveError = nil
        isSaving = true
        onStatusChanged()
        startWorkerIfNeeded()
    }
    func retry() {
        guard let failedDefinition else { return }
        submit(failedDefinition)
    }
    private func startWorkerIfNeeded() {
        guard worker == nil else { return }
        worker = Task { [weak self] in await self?.drain() }
    }
    private func drain() async {
        while let next = pendingDefinition {
            pendingDefinition = nil
            isSaving = true
            do {
                try Task.checkCancellation()
                let id = try await asyncFunction(for: viewModel.saveDynamicBlock(blockId: blockId, definition: next))
                try Task.checkCancellation()
                if id.isEmpty { throw DynamicSaveError.message(viewModel.editorState.error ?? "Dynamic block could not be updated") }
                if pendingDefinition == nil {
                    failedDefinition = nil
                    saveError = nil
                }
            } catch is CancellationError {
                break
            } catch {
                failedDefinition = next
                if pendingDefinition == nil { saveError = error.localizedDescription }
            }
        }
        isSaving = false
        worker = nil
        if failedDefinition == nil, let deferredModelDefinition {
            definition = deferredModelDefinition
            self.deferredModelDefinition = nil
        }
        onStatusChanged()
        if pendingDefinition != nil { startWorkerIfNeeded() }
    }
}

private enum DynamicSaveError: LocalizedError {
    case message(String)

    var errorDescription: String? {
        switch self {
        case let .message(value): return value
        }
    }
}

private struct PendingDynamicSource {
    let kind: DashboardDynamicSourceKind
    let areaId: String?
}

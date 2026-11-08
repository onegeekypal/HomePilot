@preconcurrency import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
@preconcurrency import shared

struct DashboardCardConfigurationView: View {
    let containerId: String
    var itemId = ""
    @Binding var draft: DashboardCardDraft
    @StateViewModel var viewModel: DashboardViewModel
    let onSaved: (String) -> Void
    @State private var advanced = false
    @State private var isSaving = false
    @State private var saveError: String?

    private var candidates: [DashboardEntityCandidate] {
        viewModel.editorState.catalogCandidates.filter { advanced || !$0.isAdvanced || draft.memberIds.contains($0.entityId) || draft.entityId == $0.entityId }
    }
    private var isSelection: Bool { draft.family == .entitieslist || draft.family == .groupcontrol }
    private var target: DashboardContainerUiState? { viewModel.uiState.allContainers.first { $0.id == containerId } }
    private var error: String? { viewModel.configurationError(draft: draft, itemId: itemId) }

    var body: some View {
        List {
            Section("Source") {
                Toggle("Include diagnostic entities", isOn: $advanced)
                if draft.family == .deviceoverview { devicePicker }
                if isSelection { selectionMode }
                if !isSelection || draft.mode == .homeassistantgroup { entityPicker }
                if draft.mode == .live && isSelection { liveRules }
                if draft.family == .deviceoverview || (isSelection && draft.mode == .fixed) { memberPicker }
            }
            if isSelection && draft.mode == .live { exclusions }
            if draft.family == .entity { variantPicker }
            if draft.family == .gauge { gaugeOptions }
            Section("Display") {
                TextField("Name (optional)", text: textBinding(\.title) { $0.withTitle(value: $1) })
                Toggle("Show name", isOn: Binding(get: { draft.showName }, set: { draft = draft.withShowName(value: $0) }))
                Toggle("Show state", isOn: Binding(get: { draft.showState }, set: { draft = draft.withShowState(value: $0) }))
            }
            Section("Preview") {
                if let preview = viewModel.previewCard(draft: draft), let target {
                    DashboardCardSurfaceView(card: preview, size: target.cardSize) {
                        DashboardCardContentView(card: preview, size: target.cardSize, viewModel: viewModel)
                    }.disabled(true).allowsHitTesting(false)
                    Text("Uses destination block’s \(target.cardSize.displayName) size. Controls disabled.").font(.caption)
                }
                if isSelection {
                    let ids = viewModel.configurationMembers(draft: draft)
                    Text("\(ids.count) matching entities").font(.caption)
                    ForEach(ids, id: \.self) { id in Text(entityTitle(id)).font(.caption) }
                }
                if let error { Text(error).foregroundStyle(.red) }
                if let saveError { Text(saveError).foregroundStyle(.red) }
                if target == nil { Text("Destination block no longer exists").foregroundStyle(.red) }
                else if itemId.isEmpty && target?.isCardCapacityReached == true { Text("Destination block is full").foregroundStyle(.red) }
            }
            Section {
                Button(itemId.isEmpty ? "Add Card" : "Save Card") { save() }
                    .disabled(error != nil || isSaving || target == nil || (itemId.isEmpty && target?.isCardCapacityReached == true))
                    .accessibilityIdentifier("dashboardConfirmAddCard")
            }
        }
        .navigationTitle("Configure & Preview")
        .accessibilityIdentifier("dashboardCardConfiguration")
    }

    private var devicePicker: some View {
        Picker("Device", selection: Binding(get: { draft.deviceId }, set: { id in
            if let device = viewModel.editorState.devices.first(where: { $0.id == id }) {
                draft = draft.choosingDevice(device: device, candidates: viewModel.editorState.catalogCandidates)
            }
        })) {
            Text("Choose device").tag("")
            ForEach(viewModel.editorState.devices, id: \.id) { Text($0.title).tag($0.id) }
        }
    }

    private var entityPicker: some View {
        Picker(draft.family == .deviceoverview ? "Primary entity" : "Entity", selection: Binding(get: { draft.entityId }, set: { id in
            if let candidate = candidates.first(where: { $0.entityId == id }) { draft = draft.choosingEntity(candidate: candidate) }
        })) {
            Text("Choose entity").tag("")
            ForEach(sourceCandidates, id: \.entityId) { Text($0.title).tag($0.entityId) }
            if !draft.entityId.isEmpty && !sourceCandidates.contains(where: { $0.entityId == draft.entityId }) {
                Text("\(draft.entityId) (unavailable)").tag(draft.entityId)
            }
        }
    }

    private var sourceCandidates: [DashboardEntityCandidate] {
        candidates.filter {
            if draft.family == .deviceoverview { return $0.deviceId == draft.deviceId }
            if draft.family == .gauge { return $0.numeric }
            if isSelection && draft.mode == .homeassistantgroup { return $0.isGroup && (draft.family != .groupcontrol || $0.canToggle) }
            return true
        }
    }

    private var selectionMode: some View {
        Picker("Membership", selection: Binding(get: { draft.mode }, set: { draft = draft.withMode(value: $0) })) {
            Text("Fixed members").tag(DashboardSelectionMode.fixed)
            Text("Home Assistant group").tag(DashboardSelectionMode.homeassistantgroup)
            Text("Live selection").tag(DashboardSelectionMode.live)
        }
    }

    private var liveRules: some View {
        Group {
            Text("Live selection automatically includes future matching entities. No Home Assistant helper is created.").font(.caption)
            Picker("Area", selection: textBinding(\.areaId) { $0.withArea(value: $1) }) {
                Text("All areas").tag("")
                ForEach(viewModel.editorState.areas, id: \.id) { Text($0.name).tag($0.id) }
            }
            Picker("Device type", selection: textBinding(\.deviceType) { $0.withDeviceType(value: $1) }) {
                Text("All types").tag("")
                ForEach(DashboardCardCatalog.shared.deviceTypes, id: \.self) { Text($0).tag($0) }
            }
        }
    }

    private var memberPicker: some View {
        Group {
            if !draft.memberIds.isEmpty {
                ForEach(draft.memberIds, id: \.self) { id in
                    HStack {
                        Text(entityTitle(id)).lineLimit(1)
                        Spacer()
                        Button("Earlier", systemImage: "arrow.up") { draft = draft.moveMember(id: id, earlier: true) }
                            .labelStyle(.iconOnly).buttonStyle(.borderless).frame(minWidth: 44, minHeight: 44)
                        Button("Later", systemImage: "arrow.down") { draft = draft.moveMember(id: id, earlier: false) }
                            .labelStyle(.iconOnly).buttonStyle(.borderless).frame(minWidth: 44, minHeight: 44)
                        Button("Remove", systemImage: "minus.circle") { draft = draft.toggleMember(id: id) }
                            .labelStyle(.iconOnly).buttonStyle(.borderless).frame(minWidth: 44, minHeight: 44)
                    }
                }
            }
            ForEach(candidates.filter { candidate in
                !draft.memberIds.contains(candidate.entityId) &&
                (draft.family != .deviceoverview || (candidate.deviceId == draft.deviceId && candidate.entityId != draft.entityId)) &&
                (draft.family != .groupcontrol || candidate.canToggle)
            }, id: \.entityId) { candidate in
                Button { draft = draft.toggleMember(id: candidate.entityId) } label: {
                    Label(candidate.title, systemImage: "plus.circle")
                }
            }
        }
    }

    private var exclusions: some View {
        Section("Exclude from live selection") {
            ForEach(candidates.filter { !$0.isAdvanced && !$0.isGroup && (draft.areaId.isEmpty || $0.areaId == draft.areaId) && (draft.deviceType.isEmpty || $0.deviceType == draft.deviceType) }, id: \.entityId) { candidate in
                Toggle(candidate.title, isOn: Binding(get: { draft.excludedIds.contains(candidate.entityId) }, set: { _ in draft = draft.toggleExclusion(id: candidate.entityId) }))
            }
        }
    }

    private var variantPicker: some View {
        Section("Controls") {
            Picker("Presentation", selection: Binding(get: { draft.variant }, set: { draft = draft.withVariant(value: $0) })) {
                ForEach(viewModel.entityVariants(entityId: draft.entityId), id: \.name) { Text($0.name).tag($0) }
            }
        }
    }

    private var gaugeOptions: some View {
        Section("Gauge range and thresholds") {
            TextField("Minimum", text: textBinding(\.minimum) { $0.withMinimum(value: $1) })
            TextField("Maximum", text: textBinding(\.maximum) { $0.withMaximum(value: $1) })
            TextField("Warning from (optional)", text: textBinding(\.warning) { $0.withWarning(value: $1) })
            TextField("Critical from (optional)", text: textBinding(\.critical) { $0.withCritical(value: $1) })
        }
    }

    private func textBinding(_ key: KeyPath<DashboardCardDraft, String>, change: @escaping (DashboardCardDraft, String) -> DashboardCardDraft) -> Binding<String> {
        Binding(get: { draft[keyPath: key] }, set: { draft = change(draft, $0) })
    }
    private func entityTitle(_ id: String) -> String {
        viewModel.editorState.catalogCandidates.first { $0.entityId == id }?.title ?? "\(id) (unavailable)"
    }
    private func save() {
        isSaving = true
        Task { @MainActor in
            defer { isSaving = false }
            do {
                if let id = try await asyncFunction(for: viewModel.saveConfiguredCard(containerId: containerId, itemId: itemId, draft: draft)) { onSaved(id) }
                else { saveError = viewModel.editorState.error ?? "Card could not be saved" }
            } catch { saveError = error.localizedDescription }
        }
    }
}

@preconcurrency import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
@preconcurrency import shared

struct DashboardTemplateGallery: View {
    @StateViewModel var viewModel: DashboardViewModel
    var onAdded: () -> Void = {}
    @Environment(\.dismiss) private var dismiss
    @State private var draft: DashboardTemplateDraft?
    @State private var name = ""
    @State private var adding = false
    @State private var error: String?
    @State private var widthClass: DashboardWidthClass = .narrow

    private let templates: [DashboardTemplate] = [.homeoverview, .roomsanddevices, .lights, .blank]

    var body: some View {
        NavigationStack {
            Group {
                if let draft {
                    setup(draft)
                } else {
                    List(templates, id: \.name) { template in
                        Button {
                            choose(template)
                        } label: {
                            HStack(spacing: DashboardDesign.spaceM) {
                                Image(systemName: symbol(template))
                                    .font(.title2).frame(width: 36).foregroundStyle(DashboardDesign.accent)
                                VStack(alignment: .leading, spacing: DashboardDesign.spaceXS) {
                                    Text(template.title).font(.headline).foregroundStyle(.primary)
                                    Text(template.subtitle).font(.subheadline).foregroundStyle(.secondary)
                                }
                                Spacer(minLength: 0)
                                Image(systemName: "chevron.right").foregroundStyle(.secondary)
                            }
                            .padding(.vertical, DashboardDesign.spaceS)
                        }
                        .disabled(viewModel.uiState.instanceId == nil)
                        .accessibilityIdentifier("dashboardTemplate-\(template.name)")
                    }
                }
            }
            .navigationTitle(draft?.template_.title ?? "New Dashboard")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }.disabled(adding)
                }
                if draft != nil {
                    ToolbarItem(placement: .topBarLeading) {
                        Button("Templates", systemImage: "chevron.left") { draft = nil; error = nil }.disabled(adding)
                    }
                    ToolbarItem(placement: .confirmationAction) {
                        Button(adding ? "Adding…" : "Add Dashboard", action: add)
                            .bold()
                            .disabled(adding || name.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ||
                                      draft?.connectionId != viewModel.uiState.instanceId)
                            .accessibilityIdentifier("dashboardTemplateAdd")
                    }
                }
            }
            .interactiveDismissDisabled(adding)
        }
        .tint(DashboardDesign.accent)
    }

    private func choose(_ template: DashboardTemplate) {
        draft = viewModel.doNewTemplateDraft(template: template)
        name = draft?.dashboard.name ?? ""
        error = nil
    }

    private func setup(_ draft: DashboardTemplateDraft) -> some View {
        let _ = viewModel.uiState.previewRevision
        let previews = viewModel.previewTemplate(draft: draft)
        return ScrollView {
            VStack(alignment: .leading, spacing: DashboardDesign.spaceL) {
                VStack(alignment: .leading, spacing: DashboardDesign.spaceS) {
                    Text("Dashboard name").font(.headline)
                    TextField("Dashboard name", text: $name)
                        .textFieldStyle(.roundedBorder)
                        .accessibilityIdentifier("dashboardNewName")
                    Text("Creates an editable copy. Your existing dashboards stay unchanged.")
                        .font(.caption).foregroundStyle(.secondary)
                }
                if draft.connectionId != viewModel.uiState.instanceId {
                    Label("The Home Assistant server changed. Choose a template again.", systemImage: "exclamationmark.triangle")
                        .foregroundStyle(.red)
                } else if let notice = viewModel.uiState.discoveryNotice {
                    Label(notice, systemImage: "info.circle").font(.subheadline).foregroundStyle(.secondary)
                }
                if let block = draft.dashboard.containers.first(where: { $0.dynamicDefinition?.source.kind == .unassigned }),
                   let definition = block.dynamicDefinition {
                    VStack(alignment: .leading, spacing: DashboardDesign.spaceS) {
                        Text("Unassigned devices").font(.headline)
                        DashboardUnassignedSelectionControls(
                            definition: Binding(get: {
                                self.draft?.dashboard.containers.first(where: { $0.id == block.id })?.dynamicDefinition ?? definition
                            }, set: { self.draft = self.draft?.withUnassignedDefinition(definition: $0) }),
                            viewModel: viewModel,
                            blockId: "gallery:\(block.id)"
                        )
                        .disabled(draft.connectionId != viewModel.uiState.instanceId)
                    }
                }
                if let error {
                    Text(error).foregroundStyle(.red).accessibilityIdentifier("dashboardManagerCreateError")
                }
                VStack(alignment: .leading, spacing: DashboardDesign.spaceL) {
                    Text("Preview").font(.headline)
                    Text("Device controls are disabled in this preview.").font(.caption).foregroundStyle(.secondary)
                    if draft.template_ == .blank {
                        ContentUnavailableView("Your own layout", systemImage: "rectangle.dashed",
                                               description: Text("Add this blank dashboard, then open the editor to add content."))
                    }
                    ForEach(previews.filter { !$0.definition.isHiddenBySelection }, id: \.blockId) { preview in
                        DashboardDynamicBlockView(state: preview, widthClass: widthClass, viewModel: viewModel, isPreview: true)
                            .disabled(true)
                            .allowsHitTesting(false)
                    }
                }
                .padding(DashboardDesign.spaceM)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(DashboardDesign.canvas, in: RoundedRectangle(cornerRadius: DashboardDesign.cardRadius))
            }
            .padding(DashboardDesign.spaceM)
            .onGeometryChange(for: CGFloat.self) { $0.size.width } action: { _, width in
                widthClass = DashboardWidthClass(width: width - DashboardDesign.spaceM * 2)
            }
        }
        .disabled(adding)
    }

    private func add() {
        guard let draft, !adding else { return }
        adding = true
        error = nil
        Task {
            defer { adding = false }
            do {
                let result = try await asyncFunction(for: viewModel.addTemplateDashboard(draft: draft, name: name))
                if result.succeeded { dismiss(); onAdded() }
                else { error = result.errorMessage ?? "Dashboard could not be added" }
            } catch { self.error = "Dashboard could not be added. Try again." }
        }
    }

    private func symbol(_ template: DashboardTemplate) -> String {
        switch template {
        case .homeoverview: "house"
        case .roomsanddevices: "rectangle.3.group"
        case .lights: "lightbulb"
        default: "rectangle.dashed"
        }
    }
}

/// Visibility only: these controls never send commands to Home Assistant.
struct DashboardUnassignedSelectionControls: View {
    @Binding var definition: DashboardDynamicBlockDefinition
    @StateViewModel var viewModel: DashboardViewModel
    let blockId: String

    var body: some View {
        VStack(alignment: .leading, spacing: DashboardDesign.spaceS) {
            Picker("Show unassigned devices", selection: Binding(get: { definition.unassignedSelection.mode }, set: {
                definition = definition.withSelectionMode(mode: $0)
            })) {
                Text("Show all").tag(DashboardEntitySelectionMode.showall)
                Text("Show none").tag(DashboardEntitySelectionMode.shownone)
                Text("Pick devices").tag(DashboardEntitySelectionMode.pick)
            }
            Text(modeExplanation).font(.caption).foregroundStyle(.secondary)
            HStack {
                Button("Show all") { definition = definition.withSelectionMode(mode: .showall) }
                Button("Hide all") { definition = definition.withSelectionMode(mode: .shownone) }
            }
            .buttonStyle(.bordered)
            DisclosureGroup("Individual controls and sensors") {
                ForEach(viewModel.previewDynamicBlock(blockId: blockId, definition: definition).entities, id: \.identity) { entity in
                    Toggle(isOn: Binding(get: { !entity.hidden }, set: { visible in
                        definition = viewModel.setUnassignedEntityVisible(definition: definition, identity: entity.identity, visible: visible)
                    })) {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(entity.title)
                            Text(entity.entityId).font(.caption).foregroundStyle(.secondary)
                        }
                    }
                    .disabled(!viewModel.uiState.canSelectDynamicEntities)
                    .padding(.vertical, 4)
                }
                if !viewModel.uiState.canSelectDynamicEntities {
                    Text("Connect and wait for room and device information to select individual entries. You can still choose a visibility mode.")
                        .font(.caption).foregroundStyle(.secondary)
                }
            }
        }
    }

    private var modeExplanation: String {
        switch definition.unassignedSelection.mode {
        case .showall: "Show current and newly discovered entries. Changing one switch selects only the remaining current entries."
        case .shownone: "Hide this section. You can restore it here later."
        default: "Show only selected entries. Newly discovered entries stay hidden. Lights are managed in the Lights section."
        }
    }
}

@preconcurrency import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
@preconcurrency import shared

struct DashboardDynamicBlockEditorSheet: View {
    let blockId: String?
    @StateViewModel var viewModel: DashboardViewModel
    var onSaved: ((String) -> Void)?
    @Environment(\.dismiss) private var dismiss
    @State private var definition: DashboardDynamicBlockDefinition
    @State private var isSaving = false
    @State private var saveError: String?

    init(blockId: String?, definition: DashboardDynamicBlockDefinition? = nil, viewModel: DashboardViewModel, onSaved: ((String) -> Void)? = nil) {
        self.blockId = blockId
        _viewModel = StateViewModel(wrappedValue: viewModel)
        _definition = State(initialValue: definition ?? viewModel.doNewDynamicBlock(kind: .rooms, areaId: nil))
        self.onSaved = onSaved
    }

    var body: some View {
        NavigationStack {
            List {
                DashboardDynamicBlockConfigurationContent(definition: $definition, viewModel: viewModel, blockId: blockId ?? "", showsPreview: true)
                if let saveError { Section { Text(saveError).foregroundStyle(.red) } }
            }
            .navigationTitle(blockId == nil ? "Add Dynamic Block" : "Customize Dynamic Block")
            .interactiveDismissDisabled(isSaving)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() }.disabled(isSaving) }
                ToolbarItem(placement: .confirmationAction) { Button(blockId == nil ? "Add" : "Apply", action: save).disabled(isSaving || definition.validationError() != nil) }
            }
        }
    }

    private func save() {
        isSaving = true
        saveError = nil
        Task { @MainActor in
            defer { isSaving = false }
            do {
                let id = try await asyncFunction(for: viewModel.saveDynamicBlock(blockId: blockId, definition: definition))
                guard !id.isEmpty else { saveError = viewModel.editorState.error ?? "Dynamic block could not be saved"; return }
                dismiss()
                onSaved?(id)
            } catch { saveError = error.localizedDescription }
        }
    }
}

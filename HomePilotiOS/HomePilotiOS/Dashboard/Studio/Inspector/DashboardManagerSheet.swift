@preconcurrency import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
@preconcurrency import shared

struct DashboardManagerSheet: View {
    @StateViewModel var viewModel: DashboardViewModel
    let focusNewDashboardName: Bool
    @Environment(\.dismiss) private var dismiss
    @State private var showComposer = false
    @State private var didOpen = false
    @State private var renameTarget: DashboardSummary?
    @State private var renameName = ""
    @State private var renameError: String?
    @State private var deleteTarget: DashboardSummary?
    @State private var busyDashboardId: String?
    @State private var rowErrors: [String: String] = [:]

    var body: some View {
        NavigationStack {
            List {
                newDashboardSection
                Section("Dashboards") {
                    ForEach(viewModel.uiState.dashboards, id: \.id) { dashboard in
                        dashboardRow(dashboard)
                    }
                    .onMove(perform: moveDashboards)
                }
            }
            .navigationTitle("Manage Dashboards")
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Done") { dismiss() } }
                ToolbarItem(placement: .primaryAction) { EditButton() }
            }
            .onAppear {
                if !didOpen {
                    showComposer = focusNewDashboardName
                    didOpen = true
                }
            }
        }
        .sheet(isPresented: $showComposer) {
            DashboardTemplateGallery(viewModel: viewModel, onAdded: { dismiss() })
        }
        .alert("Rename Dashboard", isPresented: Binding(
            get: { renameTarget != nil },
            set: { if !$0 { clearRename() } }
        )) {
            TextField("Dashboard name", text: $renameName)
                .accessibilityIdentifier("dashboardRenameField")
            Button("Cancel", role: .cancel, action: clearRename)
            Button("Rename", action: renameDashboard)
                .disabled(renameName.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty || busyDashboardId != nil)
        } message: {
            if let renameError { Text(renameError) }
        }
        .confirmationDialog(
            "Delete dashboard?",
            isPresented: Binding(get: { deleteTarget != nil }, set: { if !$0 { deleteTarget = nil } }),
            titleVisibility: .visible
        ) {
            Button("Delete", role: .destructive, action: deleteDashboard)
            Button("Cancel", role: .cancel) { deleteTarget = nil }
        } message: {
            Text("This removes \(deleteTarget?.name ?? "the dashboard") and its layout from this device.")
        }
    }

    @ViewBuilder private var newDashboardSection: some View {
        Section {
            Button("New Dashboard", systemImage: "plus") {
                showComposer = true
            }
            .accessibilityIdentifier("dashboardManagerNew")
        } footer: {
            Text("Choose a ready-made dashboard or start blank.")
        }
    }

    @ViewBuilder private func dashboardRow(_ dashboard: DashboardSummary) -> some View {
        VStack(alignment: .leading, spacing: DashboardDesign.spaceXS) {
            HStack(spacing: DashboardDesign.spaceS) {
                Text(dashboard.name).lineLimit(1)
                Spacer()
                if dashboard.id == viewModel.uiState.activeDashboardId {
                    Image(systemName: "checkmark")
                        .foregroundStyle(DashboardDesign.accent)
                        .accessibilityLabel("Selected")
                }
                if busyDashboardId == dashboard.id { ProgressView().controlSize(.small) }
                Menu("Actions for \(dashboard.name)", systemImage: "ellipsis.circle") {
                    Button("Rename", systemImage: "pencil") { beginRename(dashboard) }
                    Button("Delete", systemImage: "trash", role: .destructive) { deleteTarget = dashboard }
                        .disabled(viewModel.uiState.dashboards.count == 1)
                }
                .labelStyle(.iconOnly)
                .disabled(busyDashboardId != nil)
            }
            if let error = rowErrors[dashboard.id] {
                Text(error)
                    .font(.caption)
                    .foregroundStyle(.red)
                    .accessibilityIdentifier("dashboardManagerRowError-\(dashboard.id)")
            }
        }
        .accessibilityIdentifier("dashboardManagerRow-\(dashboard.id)")
        .accessibilityAction(named: "Rename") { beginRename(dashboard) }
        .accessibilityAction(named: "Delete") {
            if viewModel.uiState.dashboards.count > 1 { deleteTarget = dashboard }
        }
    }

    private func beginRename(_ dashboard: DashboardSummary) {
        renameTarget = dashboard
        renameName = dashboard.name
        renameError = nil
    }

    private func renameDashboard() {
        guard let target = renameTarget else { return }
        let trimmedName = renameName.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmedName.isEmpty else { return }
        busyDashboardId = target.id
        renameError = nil
        Task {
            defer { busyDashboardId = nil }
            guard let result = try? await asyncFunction(
                for: viewModel.renameDashboard(dashboardId: target.id, name: trimmedName)
            ) else {
                renameError = "Dashboard could not be renamed"
                return
            }
            if result.succeeded { clearRename() }
            else { renameError = result.errorMessage ?? "Dashboard could not be renamed" }
        }
    }

    private func clearRename() {
        renameTarget = nil
        renameName = ""
        renameError = nil
    }

    private func moveDashboards(from source: IndexSet, to destination: Int) {
        guard let from = source.first, busyDashboardId == nil else { return }
        let dashboard = viewModel.uiState.dashboards[from]
        let remaining = viewModel.uiState.dashboards.filter { $0.id != dashboard.id }
        let insertion = destination > from ? destination - 1 : destination
        let before = insertion < remaining.count ? remaining[insertion].id : nil
        busyDashboardId = dashboard.id
        rowErrors[dashboard.id] = nil
        Task {
            defer { busyDashboardId = nil }
            let result = try? await asyncFunction(
                for: viewModel.moveDashboard(dashboardId: dashboard.id, beforeDashboardId: before)
            )
            if result?.succeeded != true {
                rowErrors[dashboard.id] = result?.errorMessage ?? "Dashboard could not be moved"
            }
        }
    }

    private func deleteDashboard() {
        guard let target = deleteTarget else { return }
        deleteTarget = nil
        busyDashboardId = target.id
        rowErrors[target.id] = nil
        Task {
            defer { busyDashboardId = nil }
            let result = try? await asyncFunction(for: viewModel.deleteDashboard(dashboardId: target.id))
            if result?.succeeded != true {
                rowErrors[target.id] = result?.errorMessage ?? "Dashboard could not be deleted"
            }
        }
    }
}

#Preview("Dashboard manager") {
    DashboardManagerSheet(viewModel: MockDashboardViewModel(), focusNewDashboardName: false)
}

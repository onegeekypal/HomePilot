@preconcurrency import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
@preconcurrency import shared

/// `sheet(item:)` needs an Identifiable value; sections are identified by their ID.
private struct IdentifiedSection: Identifiable {
    let section: DashboardPageSectionUiState
    var id: String { section.id }
}

/// The Dashboard tab: Home, Room, Category and custom pages on one widget grid.
///
/// Home answers "is my home OK?" first (status chips, attention), then gives one-tap scenes,
/// favourites and rooms. Every page is reachable from the title menu; status chips open
/// categories and room cards open rooms.
struct DashboardPagesScreen: View {
    @StateViewModel var dashboardViewModel: DashboardViewModel
    var profileName: String? = nil
    var profileAvatarUrl: URL? = nil
    var connectionState: ConnectionState? = nil
    var onReconnect: (() -> Void)? = nil
    var onShowProfile: (() -> Void)? = nil
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var draggingId: String?
    @State private var addTarget: DashboardPageSectionUiState?
    @State private var isSaving = false
    @State private var showNewDashboard = false
    @State private var renaming: RenameTarget?
    @State private var renameText = ""
    @State private var confirmDeleteDashboard = false

    /// What the rename alert is renaming: the custom dashboard itself or one of its sections.
    private enum RenameTarget: Equatable {
        case dashboard
        case section(String)
    }

    private var page: DashboardPageUiState { dashboardViewModel.pageState }
    private var isHome: Bool { page.route.kind == .home }

    var body: some View {
        ScrollViewReader { proxy in
            ScrollView {
                VStack(alignment: .leading, spacing: DashboardDesign.spaceL) {
                    header.id("top")
                    if page.isLoading && page.sections.allSatisfy({ $0.widgets.isEmpty }) {
                        DashboardLoadingView()
                    } else {
                        content
                    }
                }
                .padding(.horizontal, DashboardDesign.spaceM)
                .padding(.bottom, DashboardDesign.spaceXL)
                .animation(reduceMotion ? nil : .snappy(duration: 0.25), value: page.route)
            }
            .accessibilityIdentifier("dashboardPagesScroll")
            .onChange(of: page.route) { _, _ in proxy.scrollTo("top", anchor: .top) }
        }
        .background(DashboardDesign.canvas.opacity(0.001))
        .tint(DashboardDesign.accent)
        .safeAreaInset(edge: .bottom, spacing: 0) {
            if let connectionState, !(connectionState is ConnectionState.Connected) {
                DashboardConnectionBanner(connectionState: connectionState, reconnect: onReconnect ?? {})
                    .padding(.horizontal, DashboardDesign.spaceM)
                    .padding(.bottom, DashboardDesign.spaceS)
            }
        }
        .toolbar {
            if !page.isEditing && !page.isLoading {
                ToolbarItem(placement: .topBarTrailing) {
                    Button("Edit") { dashboardViewModel.beginPageEditing() }
                        .accessibilityLabel("Edit Page")
                        .accessibilityIdentifier("pageEditToggle")
                }
            }
            if let onShowProfile {
                ToolbarItem(placement: .topBarTrailing) {
                    ProfileAvatarButton(name: profileName, imageUrl: profileAvatarUrl, size: 34, action: onShowProfile)
                }
            }
        }
        .sheet(isPresented: $showNewDashboard) {
            NewDashboardSheet(viewModel: dashboardViewModel)
        }
        .alert(renaming == .dashboard ? "Rename Dashboard" : "Rename Section", isPresented: Binding(
            get: { renaming != nil },
            set: { if !$0 { renaming = nil } }
        )) {
            TextField("Name", text: $renameText)
            Button("Cancel", role: .cancel) {}
            Button("Save") { saveRename() }
        }
        .confirmationDialog("Delete “\(page.title)”?", isPresented: $confirmDeleteDashboard, titleVisibility: .visible) {
            Button("Delete Dashboard", role: .destructive) {
                if let id = page.route.id { dashboardViewModel.deleteCustomDashboard(dashboardId: id) }
            }
        } message: {
            Text("Its layout is removed. Your devices and Home Assistant are not affected.")
        }
        .sheet(item: Binding(
            get: { addTarget.map(IdentifiedSection.init) },
            set: { addTarget = $0?.section }
        )) { target in
            AddWidgetSheet(section: target.section, route: page.route, viewModel: dashboardViewModel)
        }
        .onChange(of: page.isEditing) { _, editing in
            if !editing { draggingId = nil }
        }
        .navigationBarTitleDisplayMode(.inline)
        .onChange(of: page.isMissing) { _, missing in
            if missing { dashboardViewModel.navigate(route: DashboardRoute.companion.home) }
        }
    }

    // MARK: - Header

    private var header: some View {
        VStack(alignment: .leading, spacing: DashboardDesign.spaceM) {
            if page.isEditing { editingBar }
            if let error = page.error {
                LayoutErrorBanner(
                    message: error,
                    isUnsupportedFile: page.layoutUnsupported,
                    onDismiss: { dashboardViewModel.dismissError() },
                    onReset: { Task { try? await asyncFunction(for: dashboardViewModel.resetPageLayouts()) } }
                )
            }
            VStack(alignment: .leading, spacing: 2) {
                if !isHome && !page.isEditing {
                    Button {
                        dashboardViewModel.navigate(route: DashboardRoute.companion.home)
                    } label: {
                        Label("Home", systemImage: "chevron.left")
                            .font(.subheadline.weight(.semibold))
                            .frame(minHeight: 32)
                    }
                    .accessibilityIdentifier("pageBackHome")
                }
                PageTitleMenu(
                    title: page.title,
                    navigation: page.navigation,
                    current: page.route,
                    onSelect: { dashboardViewModel.navigate(route: $0) },
                    onNewDashboard: { showNewDashboard = true }
                )
                .disabled(page.isEditing)
            }
            if !page.chips.isEmpty && !page.isEditing {
                StatusChipsRow(chips: page.chips) { category in
                    dashboardViewModel.navigate(route: DashboardRoute.companion.category(category: category))
                }
            }
            if !page.attention.isEmpty && !page.isEditing {
                AttentionBanner(issues: page.attention)
            }
        }
        .padding(.top, DashboardDesign.spaceS)
    }

    // MARK: - Content

    @ViewBuilder private var content: some View {
        if isHome {
            if !page.scenes.isEmpty && !page.isEditing {
                ScenesRow(scenes: page.scenes, isEnabled: dashboardViewModel.pageState.isConnected) { scene in
                    dashboardViewModel.activateScene(identity: scene.identity)
                }
            }
            ForEach(page.sections, id: \.id) { section in
                PageSectionView(
                    section: section,
                    viewModel: dashboardViewModel,
                    emptyMessage: "Long-press any device and choose Show on Home, or tap Edit Page.",
                    onAdd: { addTarget = $0 },
                    draggingId: $draggingId
                )
            }
            if !page.rooms.isEmpty || (page.isEditing && !page.hiddenRooms.isEmpty) {
                RoomCardsView(rooms: page.rooms, hiddenRooms: page.hiddenRooms, viewModel: dashboardViewModel) { room in
                    dashboardViewModel.navigate(route: DashboardRoute.companion.room(areaId: room.areaId))
                }
            }
            if !page.isEditing {
                dashboardsList
            }
        } else if page.sections.allSatisfy({ $0.widgets.isEmpty }) && !page.isEditing {
            ContentUnavailableView {
                Label("Nothing here yet", systemImage: "square.grid.2x2")
            } description: {
                Text(emptyDescription)
            } actions: {
                if page.route.kind == .custom {
                    Button("Add Devices") { dashboardViewModel.beginPageEditing() }
                        .buttonStyle(.borderedProminent)
                        .accessibilityIdentifier("customDashboardAddDevices")
                }
            }
            .frame(maxWidth: .infinity)
        } else {
            ForEach(page.sections, id: \.id) { section in
                VStack(alignment: .leading, spacing: DashboardDesign.spaceS) {
                    if page.isEditing && section.isUserSection {
                        sectionEditingHeader(section)
                    }
                    PageSectionView(
                        section: section,
                        viewModel: dashboardViewModel,
                        onAdd: { addTarget = $0 },
                        draggingId: $draggingId
                    )
                }
            }
            if page.isEditing && page.route.kind == .custom {
                Button("Add Section", systemImage: "plus.rectangle.on.rectangle") {
                    dashboardViewModel.addCustomSection(title: "New section")
                }
                .buttonStyle(.bordered)
                .buttonBorderShape(.capsule)
                .accessibilityIdentifier("addCustomSection")
            }
        }
    }

    /// Custom dashboards on Home, so they are one tap away and not only in the title menu.
    @ViewBuilder private var dashboardsList: some View {
        let dashboards = page.navigation.filter { $0.route.kind == .custom }
        VStack(alignment: .leading, spacing: DashboardDesign.spaceS + 4) {
            Text("Dashboards").font(DashboardDesign.section)
            VStack(spacing: 0) {
                ForEach(Array(dashboards.enumerated()), id: \.element.route) { index, entry in
                    if index > 0 { Divider().padding(.leading, 56) }
                    Button { dashboardViewModel.navigate(route: entry.route) } label: {
                        HStack(spacing: 12) {
                            Image(systemName: entry.icon ?? "rectangle.grid.2x2")
                                .foregroundStyle(DashboardDesign.accent)
                                .frame(width: 32, height: 32)
                                .background(DashboardDesign.accent.opacity(0.12), in: Circle())
                            Text(entry.title).foregroundStyle(.primary)
                            Spacer()
                            Image(systemName: "chevron.right").font(.footnote.weight(.semibold)).foregroundStyle(.tertiary)
                        }
                        .padding(.horizontal, 14)
                        .frame(minHeight: 52)
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    .accessibilityIdentifier("dashboardLink_\(entry.route.id ?? "")")
                }
                if !dashboards.isEmpty { Divider().padding(.leading, 56) }
                Button { showNewDashboard = true } label: {
                    Label("New Dashboard", systemImage: "plus")
                        .padding(.horizontal, 14)
                        .frame(maxWidth: .infinity, minHeight: 52, alignment: .leading)
                        .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .foregroundStyle(DashboardDesign.accent)
                .accessibilityIdentifier("newDashboardButton")
            }
            .background(DashboardDesign.surface, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
            .overlay {
                RoundedRectangle(cornerRadius: 18, style: .continuous)
                    .strokeBorder(DashboardDesign.cardOutline, lineWidth: 0.5)
            }
        }
    }

    private func sectionEditingHeader(_ section: DashboardPageSectionUiState) -> some View {
        HStack {
            Spacer()
            Menu {
                Button("Rename Section", systemImage: "pencil") {
                    renameText = section.title ?? ""
                    renaming = .section(section.id)
                }
                Button("Delete Section", systemImage: "trash", role: .destructive) {
                    dashboardViewModel.removeCustomSection(sectionId: section.id)
                }
            } label: {
                Label("Section options", systemImage: "ellipsis.circle")
                    .labelStyle(.iconOnly)
                    .font(.title3)
                    .frame(minWidth: 44, minHeight: 44)
            }
            .accessibilityIdentifier("sectionOptions_\(section.id)")
        }
    }

    private func saveRename() {
        switch renaming {
        case .dashboard:
            if let id = page.route.id { dashboardViewModel.renameCustomDashboard(dashboardId: id, name: renameText) }
        case .section(let id):
            dashboardViewModel.renameCustomSection(sectionId: id, title: renameText)
        case nil:
            break
        }
        renaming = nil
    }

    /// Shown while editing: Undo on the left, Done on the right, like the home screen.
    private var editingBar: some View {
        HStack {
            Button("Undo", systemImage: "arrow.uturn.backward") { dashboardViewModel.undoPageEditing() }
                .disabled(!page.canUndo)
                .accessibilityIdentifier("pageEditUndo")
            Spacer()
            if page.route.kind == .custom {
                Menu {
                    Button("Rename Dashboard", systemImage: "pencil") {
                        renameText = page.title
                        renaming = .dashboard
                    }
                    Button("Delete Dashboard", systemImage: "trash", role: .destructive) {
                        confirmDeleteDashboard = true
                    }
                } label: {
                    Label("Dashboard", systemImage: "ellipsis.circle")
                }
                .accessibilityIdentifier("customDashboardOptions")
            } else {
                Text("Drag to arrange")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }
            Spacer()
            Button("Done") {
                isSaving = true
                Task {
                    _ = try? await asyncFunction(for: dashboardViewModel.finishPageEditing())
                    isSaving = false
                }
            }
            .buttonStyle(.borderedProminent)
            .buttonBorderShape(.capsule)
            .disabled(isSaving)
            .accessibilityIdentifier("pageEditDone")
        }
        .font(.subheadline.weight(.semibold))
    }

    private var emptyDescription: String {
        switch page.route.kind {
        case .room: "Devices you assign to this room in Home Assistant appear here."
        case .category: "Matching devices appear here when Home Assistant reports them."
        default: "Add devices to this dashboard to see them here."
        }
    }
}

#Preview("Home") {
    NavigationStack {
        DashboardPagesScreen(dashboardViewModel: MockDashboardViewModel())
    }
}

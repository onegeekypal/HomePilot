@preconcurrency import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
@preconcurrency import shared

struct DashboardScreen: View {
    @StateViewModel var dashboardViewModel: DashboardViewModel
    var profileName: String? = nil
    var profileAvatarUrl: URL? = nil
    var connectionState: ConnectionState? = nil
    var onReconnect: (() -> Void)? = nil
    var onShowProfile: (() -> Void)? = nil
    @State private var showManage = false
    @State private var createDashboardOnOpen = false
    @State private var showStudio = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var chipTop = CGFloat.infinity
    @State private var showFallbackPicker = false
    @State private var scrollPosition = ScrollPosition(edge: .top)
    @State private var widthClass: DashboardWidthClass = .narrow

    var body: some View {
        Group {
            if dashboardViewModel.uiState.isLoading {
                DashboardLoadingView()
            } else {
                ScrollView {
                    VStack(alignment: .leading, spacing: DashboardDesign.spaceXL) {
                        if !dashboardViewModel.uiState.isEditing {
                            DashboardNavigationRow(
                                dashboards: dashboardViewModel.uiState.dashboards,
                                activeDashboardId: dashboardViewModel.uiState.activeDashboardId,
                                onSelect: selectDashboard,
                                onManage: { openManager(create: false) }
                            )
                            .onGeometryChange(for: CGFloat.self) {
                                $0.frame(in: .named("dashboardScrollViewport")).minY
                            } action: { _, top in
                                chipTop = top
                            }
                        }
                        LazyVStack(alignment: .leading, spacing: DashboardDesign.spaceXL) {
                            if let error = dashboardViewModel.uiState.globalError {
                                Text(error)
                                    .foregroundStyle(.red)
                                    .font(.caption)
                                    .accessibilityIdentifier("dashboardError")
                                if dashboardViewModel.uiState.canRetryInitialization {
                                    Button("Retry") { dashboardViewModel.retryDashboardInitialization() }
                                }
                            }
                            if let notice = dashboardViewModel.editorState.sessionNotice {
                                HStack {
                                    Text(notice).font(.caption)
                                    Spacer()
                                    Button("Dismiss") { dashboardViewModel.dismissSessionNotice() }
                                }
                            }
                            if let error = dashboardViewModel.editorState.error,
                               error != dashboardViewModel.uiState.globalError {
                                HStack {
                                    Text(error).font(.caption).foregroundStyle(.red)
                                    Spacer()
                                    Button("Dismiss") { dashboardViewModel.dismissEditingError() }
                                }
                            }
                            if dashboardViewModel.uiState.blocks.isEmpty {
                                ContentUnavailableView {
                                    Label("Build your dashboard", systemImage: "rectangle.3.group")
                                } description: {
                                    Text("Choose a ready-made dashboard or build your own in the editor.")
                                } actions: {
                                    Button("Choose a template") { openManager(create: true) }
                                        .buttonStyle(.borderedProminent)
                                    Button("Edit Dashboard") {
                                        showStudio = true
                                    }.buttonStyle(.bordered)
                                }
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 40)
                            }
                            ForEach(dashboardViewModel.uiState.blocks, id: \.id) { block in
                                DashboardBlockView(
                                    block: block,
                                    widthClass: widthClass,
                                    viewModel: dashboardViewModel,
                                    addCard: { _ in }
                                )
                            }
                        }
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.horizontal, DashboardDesign.spaceM)
                    .padding(.vertical, DashboardDesign.spaceL)
                }
                .accessibilityIdentifier("dashboardScroll")
                .coordinateSpace(name: "dashboardScrollViewport")
                .scrollPosition($scrollPosition)
                .onChange(of: chipTop) { _, top in
                    if top < 0 { setFallbackPickerVisible(true) }
                    else if top >= 8 { setFallbackPickerVisible(false) }
                }
                .onChange(of: dashboardViewModel.uiState.activeDashboardId) { _, _ in
                    scrollToTop()
                }
            }
        }
        .tint(DashboardDesign.accent)
        .safeAreaInset(edge: .bottom, spacing: 0) {
            if let connectionState,
               !(connectionState is ConnectionState.Connected) {
                DashboardConnectionBanner(
                    connectionState: connectionState,
                    reconnect: onReconnect ?? {}
                )
                .padding(.horizontal, DashboardDesign.spaceM)
                .padding(.bottom, DashboardDesign.spaceS)
                .transition(
                    reduceMotion
                        ? .opacity
                        : .move(edge: .bottom).combined(with: .opacity)
                )
            }
        }
        .animation(
            reduceMotion ? .easeOut(duration: 0.12) : .snappy(duration: 0.28),
            value: dashboardViewModel.uiState.isConnected
        )
        .onGeometryChange(for: CGFloat.self) { proxy in proxy.size.width } action: { _, width in
            widthClass = DashboardWidthClass(width: width)
        }
        .navigationBarTitleDisplayMode(.inline)
        .toolbarBackground(.hidden, for: .navigationBar)
        .toolbar { dashboardToolbar }
        .sheet(isPresented: $showManage) {
            DashboardManagerSheet(
                viewModel: dashboardViewModel,
                focusNewDashboardName: createDashboardOnOpen
            )
        }
        .fullScreenCover(isPresented: $showStudio) {
            DashboardStudioScreen(viewModel: dashboardViewModel)
        }
        .alert(
            "Could not complete action",
            isPresented: Binding(
                get: { failedAction != nil },
                set: { presented in
                    if !presented, let card = failedAction {
                        dashboardViewModel.dismissActionError(itemId: card.itemId)
                    }
                }
            ),
            presenting: failedAction
        ) { card in
            Button("Retry") { dashboardViewModel.retryAction(itemId: card.itemId) }
                .disabled(!dashboardViewModel.uiState.isConnected)
            Button("OK", role: .cancel) { dashboardViewModel.dismissActionError(itemId: card.itemId) }
        } message: { card in
            Text(card.actionError ?? "Action failed")
        }
        .onChange(of: dashboardViewModel.uiState.isEditing) { _, editing in
            if !editing { showStudio = false }
        }
    }

    private var failedAction: DashboardCard? {
        dashboardViewModel.uiState.cards.first { $0.actionStatus == .failed && $0.contentType != .entity }
    }

    private var pickerVisible: Bool {
        !dashboardViewModel.uiState.isEditing && !dashboardViewModel.uiState.isLoading
            && showFallbackPicker
    }

    private func openManager(create: Bool) {
        createDashboardOnOpen = create
        showManage = true
    }

    private func scrollToTop() {
        var transaction = Transaction()
        transaction.disablesAnimations = true
        withTransaction(transaction) {
            scrollPosition.scrollTo(edge: .top)
            showFallbackPicker = false
        }
    }

    private func selectDashboard(_ id: String) {
        guard !dashboardViewModel.uiState.isEditing, !dashboardViewModel.uiState.isSaving else { return }
        if id == dashboardViewModel.uiState.activeDashboardId {
            scrollToTop()
        } else {
            Task { try? await asyncFunction(for: dashboardViewModel.selectDashboard(dashboardId: id)) }
        }
    }

    private var dashboardPicker: some View {
        DashboardPickerMenu(
            dashboards: dashboardViewModel.uiState.dashboards,
            activeDashboardId: dashboardViewModel.uiState.activeDashboardId,
            activeDashboardName: dashboardViewModel.uiState.activeDashboardName,
            onSelect: selectDashboard,
            onManage: { openManager(create: $0) }
        )
        .opacity(pickerVisible ? 1 : 0)
        .allowsHitTesting(pickerVisible)
        .accessibilityHidden(!pickerVisible)
        .animation(reduceMotion ? nil : .easeInOut(duration: 0.15), value: pickerVisible)
    }

    private func setFallbackPickerVisible(_ visible: Bool) {
        guard showFallbackPicker != visible else { return }
        showFallbackPicker = visible
    }

    @ToolbarContentBuilder
    private var dashboardToolbar: some ToolbarContent {
        if pickerVisible {
            ToolbarItem(placement: .topBarLeading) {
                dashboardPicker
            }
        }
        if !showStudio {
            ToolbarItemGroup(placement: .topBarTrailing) {
                Button("Edit Dashboard", systemImage: "pencil") {
                    showStudio = true
                    announce("Dashboard editing started")
                }
                    .labelStyle(.iconOnly)
                    .keyboardShortcut("e", modifiers: .command)
                    .accessibilityIdentifier("dashboardEditToggle")
                if let onShowProfile {
                    ProfileAvatarButton(
                        name: profileName,
                        imageUrl: profileAvatarUrl,
                        size: 34,
                        action: onShowProfile
                    )
                }
            }
        }
    }

    private func announce(_ message: String) {
        AccessibilityNotification.Announcement(message).post()
    }
}

#Preview("Dashboard") {
    NavigationStack {
        DashboardScreen(dashboardViewModel: MockDashboardViewModel())
    }
}

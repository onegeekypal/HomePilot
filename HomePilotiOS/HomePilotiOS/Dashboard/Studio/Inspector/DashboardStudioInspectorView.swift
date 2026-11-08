@preconcurrency import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
@preconcurrency import shared

struct DashboardStudioInspectorView: View {
    let container: DashboardContainerUiState
    @StateViewModel var viewModel: DashboardViewModel
    let onSelectContainer: (String) -> Void
    let onSelectCard: (String) -> Void
    let onMoveCard: (String, String, String?) -> Bool
    let onAddSectionBlock: (String) -> Void
    let onCardDragStart: (String) -> Void
    let onCardDragEnd: () -> Void
    let onDuplicate: () -> Void
    let onDelete: () -> Void
    let onBack: () -> Void
    let canManageTopLevel: Bool
    let widthClass: DashboardWidthClass
    let isMovingCard: Bool

    @State private var addedCardId: String?
    @State private var title = ""
    @State private var subtitle = ""
    @State private var rows: Int32 = 1
    @State private var columns: Int32 = 2
    @State private var gridCapacity: Int32 = 2
    @State private var visibleRows: Int32 = 2
    @State private var flow = DashboardCollectionFlow.expand
    @State private var cardSize = DashboardCardSize.small
    @State private var headingSize = DashboardHeadingSize.medium
    @State private var sectionAxis = DashboardSectionAxis.vertical
    @State private var sectionHorizontalMode = DashboardSectionHorizontalMode.scroll
    @State private var sectionFixedBlockCount: Int32 = 2
    @State private var sectionNarrowLayout = DashboardSectionNarrowLayout.stack
    @State private var textUpdateTask: Task<Void, Never>?
    @State private var cardPendingDeletion: DashboardCard?
    @State private var isReorderingCards = false
    @State private var showAddCards = false
    @State private var showPreview = false
    @State private var updateError: String?
    @State private var isLoadingInspectorState = false

    var body: some View {
        List {
            Section {
                inspectorHeader
                    .listRowInsets(EdgeInsets())
                    .listRowBackground(DashboardDesign.surface)
                    .listRowSeparator(.hidden)
            }
            Section("Content") {
                TextField(
                    container.blockType == .heading ? "Title" : "Optional title",
                    text: $title
                )
                    .onChange(of: title) { _, _ in if !isLoadingInspectorState { scheduleTextUpdate() } }
                if container.isCollapsible && title.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                    Text("Section title is required")
                        .font(.caption)
                        .foregroundStyle(.red)
                }
                TextField("Optional subtitle", text: $subtitle, axis: .vertical)
                    .onChange(of: subtitle) { _, _ in if !isLoadingInspectorState { scheduleTextUpdate() } }
                Text("Header controls stay beside the title and subtitle. Two items stay inline; up to five total appear in the header's More menu.")
                    .font(.caption)
                    .foregroundStyle(.secondary)
                DashboardHeaderItemsEditor(container: container, viewModel: viewModel)
                if let updateError {
                    Label(updateError, systemImage: "exclamationmark.triangle.fill")
                        .font(.caption)
                        .foregroundStyle(.red)
                }
            }
            .listRowBackground(DashboardDesign.surface)
            .listRowSeparatorTint(DashboardDesign.editorSeparator)

            if container.overviewKind != nil {
                DashboardOverviewInspector(container: container, viewModel: viewModel)
            } else if let definition = container.dynamicBlock?.definition {
                DashboardDynamicBlockInspectorContent(blockId: container.id, modelDefinition: definition, viewModel: viewModel)
                    .id(container.id)
                    .listRowBackground(DashboardDesign.surface)
                    .listRowSeparatorTint(DashboardDesign.editorSeparator)
            } else if container.blockType.acceptsCards {
                Section {
                    VStack(alignment: .leading, spacing: DashboardDesign.spaceS) {
                        contentHeaderSummary
                        contentHeaderControls
                    }

                    if !container.cards.isEmpty {
                        ForEach(container.cards, id: \.itemId) { card in
                            cardRow(card)
                        }
                        .reorderable()
                    }
                } header: { Text("Cards") }
                .listRowBackground(DashboardDesign.surface)
                .listRowSeparatorTint(DashboardDesign.editorSeparator)
            } else if container.blockType.isSection {
                Section("Child blocks") {
                    if container.children.isEmpty {
                        Text("Add child blocks here. Add cards inside those blocks.")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    } else {
                        ForEach(container.children, id: \.id) { child in
                            Button {
                                onSelectContainer(child.id)
                            } label: {
                                Label(child.title?.isEmpty == false ? child.title! : child.blockType.displayName, systemImage: child.blockType.inspectorIcon)
                            }
                        }
                    }
                    Button("Add Child Block", systemImage: "plus") { onAddSectionBlock(container.id) }
                        .disabled(container.isSectionChildCapacityReached)
                    if container.isSectionChildCapacityReached {
                        Text("This section has reached its child block limit.")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                }
                .listRowBackground(DashboardDesign.surface)
                .listRowSeparatorTint(DashboardDesign.editorSeparator)
            }

            if container.blockType == .heading {
                Section("Layout") {
                    Picker("Heading size", selection: $headingSize) {
                        Text("Small").tag(DashboardHeadingSize.small)
                        Text("Medium").tag(DashboardHeadingSize.medium)
                        Text("Large").tag(DashboardHeadingSize.large)
                    }
                    .onChange(of: headingSize) { _, _ in if !isLoadingInspectorState { commitSettings() } }
                }
                .listRowBackground(DashboardDesign.surface)
                .listRowSeparatorTint(DashboardDesign.editorSeparator)
            } else if container.dynamicBlock == nil && (container.blockType == .cardgrid || container.blockType == .cardcollection || container.blockType == .featurecard) {
                Section("Layout") { layoutControls }
                    .listRowBackground(DashboardDesign.surface)
                    .listRowSeparatorTint(DashboardDesign.editorSeparator)
            }

            if supportsResponsiveLayout {
                Section("Screen Layouts") {
                    DashboardResponsiveLayoutInspector(container: container, viewModel: viewModel)
                }
                .listRowBackground(DashboardDesign.surface)
                .listRowSeparatorTint(DashboardDesign.editorSeparator)
            }

            if container.blockType != .heading {
                Section("Behavior") {
                    Toggle("Collapse this block", isOn: Binding(
                        get: { container.isCollapsible },
                        set: updateCollapsible
                    ))
                    .disabled(title.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                    if title.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                        Text("Add a title before this block can collapse.")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                }
                .listRowBackground(DashboardDesign.surface)
                .listRowSeparatorTint(DashboardDesign.editorSeparator)
            }

            Section("More") {
                Button("Preview Block", systemImage: "eye") { showPreview = true }
                    .accessibilityIdentifier("dashboardInspectorPreview")
                if canManageTopLevel {
                    Button("Duplicate Layout", systemImage: "plus.square.on.square", action: onDuplicate)
                    Button(role: .destructive, action: onDelete) {
                        Label("Remove from Dashboard", systemImage: "trash")
                            .foregroundStyle(.red)
                    }
                }
            }
            .listRowBackground(DashboardDesign.surface)
            .listRowSeparatorTint(DashboardDesign.editorSeparator)
        }
        .listStyle(.insetGrouped)
        .listSectionSpacing(.compact)
        .headerProminence(.increased)
        .scrollContentBackground(.hidden)
        .scrollEdgeEffectHidden(true, for: .top)
        .contentMargins(.horizontal, DashboardDesign.spaceM, for: .scrollContent)
        .background(DashboardDesign.canvas)
        .reorderContainer(
            for: DashboardCard.self,
            itemID: \.itemId,
            isEnabled: isReorderingCards && !viewModel.uiState.isSaving && !isMovingCard,
            move: reorderCards
        )
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        .onAppear(perform: load)
        .onChange(of: container.id) { _, _ in
            isReorderingCards = false
            showAddCards = false
        }
        .onChange(of: inspectorStateKey) { _, _ in load() }
        .onDisappear {
            textUpdateTask?.cancel()
        }
        .sheet(isPresented: $showPreview) {
            NavigationStack {
                ScrollView {
                    DashboardBlockContentView(
                        container: container,
                        widthClass: widthClass,
                        viewModel: viewModel,
                        addCard: { _ in },
                        headerLaneHeight: nil,
                        isPreview: true
                    )
                    .padding(DashboardDesign.spaceM)
                }
                .navigationTitle("Preview Block")
                .navigationBarTitleDisplayMode(.inline)
                .toolbar {
                    ToolbarItem(placement: .confirmationAction) {
                        Button("Done") { showPreview = false }
                    }
                }
            }
            .accessibilityIdentifier("dashboardBlockPreview")
        }
        .alert(
            "Remove \(cardPendingDeletion?.title ?? "card")?",
            isPresented: Binding(
                get: { cardPendingDeletion != nil },
                set: { if !$0 { cardPendingDeletion = nil } }
            ),
            presenting: cardPendingDeletion
        ) { card in
            Button("Remove", role: .destructive) {
                Task { try? await asyncFunction(for: viewModel.removeItem(itemId: card.itemId)) }
                cardPendingDeletion = nil
            }
            Button("Cancel", role: .cancel) { cardPendingDeletion = nil }
        } message: { _ in
            Text("This removes the card from the unsaved dashboard draft.")
        }
        .accessibilityIdentifier("dashboardStudioInspector")
    }

    @ViewBuilder private var layoutControls: some View {
        if container.blockType == .cardgrid {
            Stepper("Card capacity: \(gridCapacity)", value: $gridCapacity, in: 1...9)
                .onChange(of: gridCapacity) { _, _ in if !isLoadingInspectorState { commitGridCapacity() } }
                .accessibilityIdentifier("dashboardGridCapacityStepper")
            LabeledContent("Card height", value: "Small (fixed)")
            Text("Capacity stays fixed while cards wrap differently at each screen size.")
                .font(.caption)
                .foregroundStyle(.secondary)
            LabeledContent("Capacity") {
                Text("\(configuredGridCapacity) cards")
                    .foregroundStyle(.secondary)
            }
            LabeledContent("Empty slots") {
                Text("\(max(0, configuredGridCapacity - container.cards.count))")
                    .foregroundStyle(.secondary)
            }
            if gridOverflowCount > 0 {
                Label {
                    VStack(alignment: .leading, spacing: DashboardDesign.spaceXS) {
                        Text(gridOverflowTitle)
                            .font(.subheadline.bold())
                        Text("Cards are kept in this draft. Remove or move cards, or increase capacity before saving.")
                            .font(.caption)
                    }
                } icon: {
                    Image(systemName: "exclamationmark.triangle.fill")
                }
                .foregroundStyle(.orange)
                .accessibilityIdentifier("dashboardGridOverflowWarning")
            }
        }
        if container.blockType == .cardcollection {
            Picker("Card height", selection: $cardSize) {
                Text("Small").tag(DashboardCardSize.small)
                Text("Medium").tag(DashboardCardSize.medium)
                Text("Large").tag(DashboardCardSize.large)
            }
            .onChange(of: cardSize) { _, _ in if !isLoadingInspectorState { commitSettings() } }
            .accessibilityIdentifier("dashboardCardHeightPicker")
            Text(cardHeightMatchingHelp)
                .font(.caption)
                .foregroundStyle(.secondary)
            if hasVerticalScrollLayout {
                Stepper("Rows visible before scrolling: \(visibleRows)", value: $visibleRows, in: 1...3)
                    .onChange(of: visibleRows) { _, _ in if !isLoadingInspectorState { commitSettings() } }
            }
        }
        if container.blockType == .featurecard {
            Picker("Card height", selection: $cardSize) {
                Text("Small").tag(DashboardCardSize.small)
                Text("Medium").tag(DashboardCardSize.medium)
                Text("Large").tag(DashboardCardSize.large)
            }
            .onChange(of: cardSize) { _, _ in if !isLoadingInspectorState { commitSettings() } }
            .accessibilityIdentifier("dashboardCardHeightPicker")
            Text(cardHeightMatchingHelp)
                .font(.caption)
                .foregroundStyle(.secondary)
        }
    }

    private var cardHeightMatchingHelp: String {
        switch cardSize {
        case .small: "Small matches a 1-row Control Grid."
        case .medium: "Medium matches a 2-row Control Grid."
        case .large: "Large matches a 3-row Control Grid."
        default: "Card height follows the dashboard height lattice."
        }
    }

    private var supportsResponsiveLayout: Bool {
        container.dynamicBlock == nil && (container.blockType == .cardgrid || container.blockType == .cardcollection || container.blockType.isSection)
    }

    private var hasVerticalScrollLayout: Bool {
        [.narrow, .regular, .wide].contains {
            container.responsiveLayout.resolved(windowClass: $0).flow == .verticalscroll
        }
    }

    private var dynamicContentTitle: String {
        switch container.dynamicBlock?.definition.source.kind {
        case .room: "Devices"
        case .rooms: "Rooms"
        case .category: "Lights"
        case .unassigned: "Unassigned devices"
        default: "Generated content"
        }
    }

    private var dynamicContentHelp: String {
        switch container.dynamicBlock?.definition.source.kind {
        case .room: "Devices are discovered from one selected Home Assistant room. Customize their display preferences without editing Home Assistant membership."
        case .rooms: "Rooms are discovered from Home Assistant. Customize displayed rooms and their order without changing Home Assistant membership."
        case .category: "Lights are discovered from Home Assistant. Customize their display preferences without editing Home Assistant membership."
        case .unassigned: "Choose which non-light controls and sensors without a room appear here. Visibility settings never change device power."
        default: "Generated content is managed by its source configuration."
        }
    }

    @ViewBuilder private var contentAddControl: some View {
        if container.isCardCapacityReached {
            Button("Full", systemImage: "rectangle.fill.badge.xmark") {}
                .buttonStyle(.bordered)
                .controlSize(.regular)
                .frame(minHeight: 44)
                .disabled(true)
                .accessibilityLabel(capacityStatusText)
                .accessibilityIdentifier("dashboardBlockCapacity_\(container.id)")
        } else {
            Button("Add Device or Card", systemImage: "plus") { showAddCards = true }
                .buttonStyle(.bordered)
                .controlSize(.regular)
                .frame(minHeight: 44)
                .accessibilityLabel("Add device or card to this block")
                .accessibilityIdentifier("dashboardInspectorAddCards")
                .sheet(isPresented: $showAddCards, onDismiss: {
                    if let id = addedCardId { addedCardId = nil; onSelectCard(id) }
                }) {
                    AddDashboardCardSheet(
                        containerId: container.id,
                        fragmentType: nil,
                        dismissAfterAdd: true,
                        viewModel: viewModel,
                        onAdded: { addedCardId = $0 }
                    )
                }
        }
    }

    private var contentHeaderSummary: some View {
        VStack(alignment: .leading, spacing: DashboardDesign.spaceXS) {
            Label(contentSummary, systemImage: "rectangle.stack")
                .font(.subheadline.bold())
            Text(contentGuidance)
                .font(.caption)
                .foregroundStyle(.secondary)
        }
        .accessibilityIdentifier("dashboardInspectorContentSummary")
    }

    private var contentGuidance: String {
        if container.cards.isEmpty { return "Add a card to get started" }
        return isReorderingCards ? "Drag cards to arrange them" : "Use the handle to move cards to another block"
    }

    private func cardRow(_ card: DashboardCard) -> some View {
        HStack(spacing: DashboardDesign.spaceS) {
            Button {
                onSelectCard(card.itemId)
            } label: {
                HStack(spacing: DashboardDesign.spaceS) {
                    Image(systemName: card.dashboardIconName)
                        .foregroundStyle(.secondary)
                        .frame(width: DashboardDesign.editorIconSize, height: DashboardDesign.editorIconSize)
                        .background(DashboardDesign.canvas, in: RoundedRectangle(cornerRadius: DashboardDesign.spaceS))
                    Text(card.title)
                        .lineLimit(2)
                    Spacer(minLength: 0)
                }
            }
            .buttonStyle(.plain)
            Image(systemName: "line.3.horizontal")
                .foregroundStyle(.secondary)
                .frame(width: 44, height: 44)
                .contentShape(Rectangle())
                .draggable(DashboardStudioCardDragPayload.self) {
                    return DashboardStudioCardDragPayload(itemId: card.itemId)
                }
                .allowsHitTesting(!isReorderingCards && !viewModel.uiState.isSaving && !isMovingCard)
                .onDragSessionUpdated { session in
                    switch session.phase {
                    case .active: onCardDragStart(card.itemId)
                    case .ended, .dataTransferCompleted: onCardDragEnd()
                    default: break
                    }
                }
                .accessibilityLabel("Drag \(card.title) to another block")
        }
        .swipeActions(edge: .trailing, allowsFullSwipe: true) {
            Button("Delete", systemImage: "trash", role: .destructive) {
                cardPendingDeletion = card
            }
        }
        .accessibilityAction(named: "Move Earlier") { moveCardEarlier(card) }
        .accessibilityAction(named: "Move Later") { moveCardLater(card) }
        .accessibilityIdentifier("dashboardInspectorCard_\(card.itemId)")
    }

    @ViewBuilder private var contentHeaderControls: some View {
        HStack(spacing: DashboardDesign.spaceS) {
            contentAddControl
            if !container.cards.isEmpty, container.blockType != .featurecard {
                Button(
                    isReorderingCards ? "Done" : "Reorder",
                    systemImage: isReorderingCards ? "checkmark" : "arrow.up.arrow.down"
                ) {
                    isReorderingCards.toggle()
                }
                .buttonStyle(.bordered)
                .frame(minHeight: 44)
                .disabled(viewModel.uiState.isSaving || isMovingCard)
                .accessibilityIdentifier("dashboardInspectorReorderCards")
            }
        }
    }

    private var inspectorHeader: some View {
        HStack(alignment: .top, spacing: DashboardDesign.spaceM) {
            Image(systemName: container.blockType.inspectorIcon)
                .font(.headline)
                .foregroundStyle(DashboardDesign.accent)
                .frame(width: DashboardDesign.editorIconSize, height: DashboardDesign.editorIconSize)
                .background(
                    DashboardDesign.activeSurface,
                    in: RoundedRectangle(cornerRadius: DashboardDesign.spaceS)
                )
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: DashboardDesign.spaceXS) {
                if widthClass != .narrow {
                    Text(container.blockType.displayName)
                        .font(.caption.bold())
                        .foregroundStyle(DashboardDesign.accent)
                }
                Text(inspectorTitle)
                    .font(DashboardDesign.section)
                    .fixedSize(horizontal: false, vertical: true)
                Text(capabilityExplanation)
                    .font(.caption)
                    .foregroundStyle(.secondary)
                    .fixedSize(horizontal: false, vertical: true)
                VStack(alignment: .leading, spacing: DashboardDesign.spaceXS) {
                    Text(layoutSummary)
                        .font(.caption)
                        .foregroundStyle(.secondary)
                        .fixedSize(horizontal: false, vertical: true)
                    if let capacitySummary {
                        Text(capacitySummary)
                            .font(.caption.bold())
                            .padding(.horizontal, DashboardDesign.spaceS)
                            .padding(.vertical, DashboardDesign.spaceXS)
                            .background(DashboardDesign.activeSurface, in: Capsule())
                    }
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.horizontal, DashboardDesign.spaceM)
        .padding(.vertical, DashboardDesign.spaceS)
        .background(DashboardDesign.surface)
        .overlay(alignment: .bottom) {
            Rectangle()
                .fill(DashboardDesign.editorSeparator)
                .frame(height: 1)
        }
        .accessibilityIdentifier("dashboardInspectorHeader")
    }

    private var inspectorTitle: String {
        guard let title = container.title, !title.isEmpty else { return "Untitled" }
        return title
    }

    private var capabilityExplanation: String {
        if container.dynamicBlock != nil { return dynamicContentHelp }
        switch container.blockType {
        case .heading: return "A text heading. It does not contain cards or blocks."
        case .cardgrid: return "A fixed-capacity group of cards, arranged in rows."
        case .cardcollection: return "A flexible collection of cards that can wrap or scroll."
        case .featurecard: return "One card with more space for its content."
        case .blockgroup, .verticalsection, .horizontalsection, .collapsibleheadersection: return "A group of child blocks. Add cards inside those blocks."
        default: return container.blockType.displayName
        }
    }

    private var contentSummary: String {
        if let capacity = container.cardCapacity?.intValue {
            return "\(container.cards.count) of \(capacity) cards"
        }
        return "\(container.cards.count) \(container.cards.count == 1 ? "card" : "cards")"
    }

    private var capacitySummary: String? {
        guard let capacity = container.cardCapacity?.intValue else { return nil }
        return "\(container.cards.count) / \(capacity) cards"
    }

    private var layoutSummary: String {
        switch container.blockType {
        case .cardgrid:
            return "\(container.gridCapacity) cards • responsive wrap"
        case .cardcollection:
            return "Responsive • \(container.cardSize.displayName)"
        case .featurecard:
            return container.cardSize.displayName
        case .blockgroup:
            return "\(container.children.count) blocks"
        case .verticalsection, .horizontalsection, .collapsibleheadersection:
            return "\(container.children.count) blocks"
        case .heading:
            return container.headingSize.displayName
        default:
            return container.blockType.displayName
        }
    }

    private var capacityStatusText: String {
        let capacity = container.cardCapacity?.intValue ?? container.cards.count
        return "\(container.blockType.displayName) full (\(container.cards.count)/\(capacity))"
    }

    private var configuredGridCapacity: Int {
        Int(gridCapacity)
    }

    private var inspectorStateKey: String {
        [
            container.id,
            container.title ?? "",
            container.subtitle ?? "",
            "\(container.gridRows)",
            "\(container.gridColumns)",
            "\(container.gridCapacity)",
            container.responsiveLayout.description(),
            container.collectionFlow.name,
            container.cardSize.name,
            "\(container.visibleRows)",
            container.headingSize.name,
            container.sectionAxis.name,
            container.sectionHorizontalMode.name,
            "\(container.sectionFixedBlockCount)",
            container.sectionNarrowLayout.name,
        ].joined(separator: "|")
    }

    private var gridOverflowCount: Int {
        guard container.blockType == .cardgrid else { return 0 }
        return max(container.cards.count - configuredGridCapacity, 0)
    }

    private var gridOverflowTitle: String {
        let cardLabel = gridOverflowCount == 1 ? "card" : "cards"
        return "\(gridOverflowCount) \(cardLabel) will not fit in this grid"
    }

    private func load() {
        isLoadingInspectorState = true
        title = container.title ?? ""
        subtitle = container.subtitle ?? ""
        rows = container.gridRows
        columns = container.gridColumns
        gridCapacity = container.gridCapacity
        visibleRows = container.visibleRows
        flow = container.collectionFlow
        cardSize = container.cardSize
        headingSize = container.headingSize
        sectionAxis = container.sectionAxis
        sectionHorizontalMode = container.sectionHorizontalMode
        sectionFixedBlockCount = container.sectionFixedBlockCount
        sectionNarrowLayout = container.sectionNarrowLayout
        Task { @MainActor in
            await Task.yield()
            isLoadingInspectorState = false
        }
    }

    private func scheduleTextUpdate() {
        textUpdateTask?.cancel()
        textUpdateTask = Task {
            try? await Task.sleep(for: .milliseconds(350))
            guard !Task.isCancelled else { return }
            commitSettings()
        }
    }

    private func commitSettings() {
        updateError = nil
        Task {
            do {
                let didUpdate = try await asyncFunction(for: viewModel.updateBlockSettings(
                    blockId: container.id,
                    title: title.isEmpty ? nil : title,
                    subtitle: subtitle.isEmpty ? nil : subtitle,
                    rows: rows,
                    columns: columns,
                    flow: flow,
                    cardSize: cardSize,
                    visibleRows: visibleRows,
                    headingSize: headingSize
                )).boolValue
                if !didUpdate {
                    updateError = viewModel.editorState.error ?? "This change could not be applied. Keep the current setting and try again."
                }
            } catch {
                updateError = error.localizedDescription
            }
        }
    }

    private func commitSectionLayout() {
        Task {
            let didUpdate = (try? await asyncFunction(for: viewModel.updateSectionLayout(
                blockId: container.id,
                axis: sectionAxis,
                horizontalMode: sectionHorizontalMode,
                fixedBlockCount: sectionFixedBlockCount,
                narrowLayout: sectionNarrowLayout
            )))?.boolValue ?? false
            if !didUpdate { load() }
        }
    }

    private func commitGridCapacity() {
        updateError = nil
        Task {
            do {
                let didUpdate = try await asyncFunction(for: viewModel.updateGridCapacity(blockId: container.id, capacity: gridCapacity)).boolValue
                if !didUpdate {
                    gridCapacity = container.gridCapacity
                    updateError = viewModel.editorState.error ?? "This capacity could not be applied."
                }
            } catch {
                gridCapacity = container.gridCapacity
                updateError = error.localizedDescription
            }
        }
    }

    private func updateCollapsible(_ enabled: Bool) {
        updateError = nil
        Task {
            do {
                try await asyncFunction(for: viewModel.updateBlockCollapsible(blockId: container.id, enabled: enabled))
            } catch {
                updateError = error.localizedDescription
            }
        }
    }

    private func reorderCards(_ difference: ReorderDifference<String, ReorderableSingleCollectionIdentifier>) {
        guard !viewModel.uiState.isSaving, !isMovingCard, difference.sources.count == 1,
              let cardId = difference.sources.first,
              container.cards.contains(where: { $0.itemId == cardId }) else { return }
        let beforeItemId: String?
        switch difference.destination.position {
        case .before(let id):
            guard container.cards.contains(where: { $0.itemId == id }), cardId != id else { return }
            beforeItemId = id
        case .end:
            beforeItemId = nil
        }
        _ = onMoveCard(cardId, container.id, beforeItemId)
    }

    private func moveCardEarlier(_ card: DashboardCard) {
        guard let index = container.cards.firstIndex(where: { $0.itemId == card.itemId }), index > 0 else { return }
        _ = onMoveCard(card.itemId, container.id, container.cards[index - 1].itemId)
    }

    private func moveCardLater(_ card: DashboardCard) {
        guard let index = container.cards.firstIndex(where: { $0.itemId == card.itemId }),
              index < container.cards.count - 1 else { return }
        let beforeId = index + 2 < container.cards.count ? container.cards[index + 2].itemId : nil
        _ = onMoveCard(card.itemId, container.id, beforeId)
    }

}

private struct DashboardOverviewInspector: View {
    let container: DashboardContainerUiState
    @StateViewModel var viewModel: DashboardViewModel
    @State private var threshold = ""
    @State private var contact = ""
    @State private var cover = ""
    @State private var pendingCategory: DashboardAttentionCategory?
    @State private var pendingEntity: String?
    @State private var showConfirmation = false

    private var prefs: DashboardOverviewPreferences { viewModel.uiState.overviewPreferences }
    private var candidates: [DashboardEntityCandidate] { viewModel.editorState.catalogCandidates }

    var body: some View {
        Group {
            if container.overviewKind == DashboardOverviewKind.favourites {
                Section("Favourites") {
                    ForEach(Array(prefs.favourites.enumerated()), id: \.element.identity) { index, ref in
                        VStack(alignment: .leading) {
                            Text(ref.entityId)
                            HStack {
                                Button("Up") { Task { try? await asyncFunction(for: viewModel.moveOverviewFavourite(identity: ref.identity, direction: -1)) } }.disabled(index == 0)
                                Button("Down") { Task { try? await asyncFunction(for: viewModel.moveOverviewFavourite(identity: ref.identity, direction: 1)) } }.disabled(index == prefs.favourites.count - 1)
                                Button("Remove", role: .destructive) { Task { try? await asyncFunction(for: viewModel.removeOverviewFavourite(identity: ref.identity)) } }
                            }.buttonStyle(.borderless)
                        }
                    }
                    Menu("Add an entity or routine") {
                        ForEach(candidates.filter { ["light", "switch", "input_boolean", "fan", "cover", "climate", "lock", "sensor", "binary_sensor", "scene", "script"].contains($0.domain) }, id: \.entityId) { candidate in
                            Button(candidate.title) { Task { try? await asyncFunction(for: viewModel.addOverviewFavourite(entityId: candidate.entityId)) } }
                        }
                    }
                }
            } else if container.overviewKind == DashboardOverviewKind.needsattention {
                Section("Alert settings") {
                    TextField("Low battery threshold (%)", text: $threshold).keyboardType(.decimalPad)
                    Button("Set threshold") {
                        if let value = Double(threshold), value.isFinite, (0...100).contains(value) {
                            Task { try? await asyncFunction(for: viewModel.setOverviewBatteryThreshold(value: value)) }
                        }
                    }
                    ForEach([DashboardAttentionCategory.smoke, .gas, .moisture, .safety, .lowbattery], id: \.name) { category in
                        Toggle("Exclude \(category.name)", isOn: Binding(
                            get: { prefs.attention.excludedCategories.contains(category) },
                            set: { excluded in
                                if excluded && category != DashboardAttentionCategory.lowbattery { pendingCategory = category; showConfirmation = true }
                                else { Task { try? await asyncFunction(for: viewModel.setOverviewAttentionCategoryExcluded(category: category, excluded: excluded, confirmed: false)) } }
                            }
                        ))
                    }
                    ForEach(candidates.filter { ["smoke", "gas", "moisture", "safety", "battery"].contains($0.deviceClass ?? "") }, id: \.entityId) { candidate in
                        Toggle(candidate.title, isOn: Binding(
                            get: { prefs.attention.excludedEntities.contains { $0.identity == candidate.identity } },
                            set: { excluded in
                                if excluded { pendingEntity = candidate.entityId; showConfirmation = true }
                                else { Task { try? await asyncFunction(for: viewModel.setOverviewAttentionEntityExcluded(entityId: candidate.entityId, excluded: false, confirmed: false)) } }
                            }
                        ))
                    }
                    ForEach(prefs.attention.excludedEntities.filter { ref in !candidates.contains { $0.identity == ref.identity } }, id: \.identity) { ref in
                        Button("Remove unavailable exclusion: \(ref.entityId)") { Task { try? await asyncFunction(for: viewModel.removeOverviewEntityExclusion(identity: ref.identity, attention: true)) } }
                    }
                }
            } else if container.overviewKind == DashboardOverviewKind.homeataglance {
                Section("Glance settings") {
                    Button("Refresh temperature units") { viewModel.refreshOverviewTemperatureUnits() }
                    ForEach([DashboardGlanceCategory.lights, .openings, .temperatures], id: \.name) { category in
                        Toggle("Exclude \(category.name)", isOn: Binding(
                            get: { prefs.glance.excludedCategories.contains(category) },
                            set: { excluded in Task { try? await asyncFunction(for: viewModel.setOverviewGlanceCategoryExcluded(category: category, excluded: excluded)) } }
                        ))
                    }
                    ForEach(viewModel.editorState.areas, id: \.id) { area in
                        Menu("\(area.name) temperature source") {
                            Button("Automatic") { Task { try? await asyncFunction(for: viewModel.setOverviewTemperatureSource(areaId: area.id, entityId: nil)) } }
                            ForEach(candidates.filter { $0.areaId == area.id && ($0.deviceClass == "temperature" || $0.domain == "climate") }, id: \.entityId) { candidate in
                                Button(candidate.title) { Task { try? await asyncFunction(for: viewModel.setOverviewTemperatureSource(areaId: area.id, entityId: candidate.entityId)) } }
                            }
                        }
                        if let ref = prefs.glance.temperatureSourcesByArea[area.id] { Text("Selected: \(ref.entityId)") }
                    }
                    ForEach(prefs.glance.temperatureSourcesByArea.keys.filter { id in !viewModel.editorState.areas.contains { $0.id == id } }.sorted(), id: \.self) { areaId in
                        Button("Use automatic source for \(areaId)") { Task { try? await asyncFunction(for: viewModel.setOverviewTemperatureSource(areaId: areaId, entityId: nil)) } }
                    }
                    ForEach(prefs.glance.openingPairs, id: \.id) { pair in
                        HStack {
                            Text("\(pair.contact.entityId) + \(pair.cover.entityId)")
                            Button("Remove") { Task { try? await asyncFunction(for: viewModel.removeOverviewOpeningPair(pairId: pair.id)) } }
                        }
                    }
                    TextField("Contact entity ID", text: $contact).textInputAutocapitalization(.never)
                    TextField("Cover entity ID", text: $cover).textInputAutocapitalization(.never)
                    Button("Pair opening") { Task { try? await asyncFunction(for: viewModel.addOverviewOpeningPair(contactId: contact, coverId: cover)) } }
                        .disabled(contact.isEmpty || cover.isEmpty)
                    ForEach(candidates.filter { ["light", "cover", "binary_sensor", "sensor", "climate"].contains($0.domain) }, id: \.entityId) { candidate in
                        Toggle(candidate.title, isOn: Binding(
                            get: { prefs.glance.excludedEntities.contains { $0.identity == candidate.identity } },
                            set: { excluded in Task { try? await asyncFunction(for: viewModel.setOverviewGlanceEntityExcluded(entityId: candidate.entityId, excluded: excluded)) } }
                        ))
                    }
                    ForEach(prefs.glance.excludedEntities.filter { ref in !candidates.contains { $0.identity == ref.identity } }, id: \.identity) { ref in
                        Button("Remove unavailable exclusion: \(ref.entityId)") { Task { try? await asyncFunction(for: viewModel.removeOverviewEntityExclusion(identity: ref.identity, attention: false)) } }
                    }
                }
            }
        }
        .onAppear { threshold = String(prefs.attention.lowBatteryThresholdPercent) }
        .onChange(of: prefs.attention.lowBatteryThresholdPercent) { _, value in threshold = String(value) }
        .alert("Exclude alerts?", isPresented: $showConfirmation) {
            Button("Cancel", role: .cancel) { pendingCategory = nil; pendingEntity = nil }
            Button("Exclude alerts", role: .destructive) {
                if let category = pendingCategory { Task { try? await asyncFunction(for: viewModel.setOverviewAttentionCategoryExcluded(category: category, excluded: true, confirmed: true)) } }
                if let entity = pendingEntity { Task { try? await asyncFunction(for: viewModel.setOverviewAttentionEntityExcluded(entityId: entity, excluded: true, confirmed: true)) } }
                pendingCategory = nil; pendingEntity = nil
            }
        } message: { Text("Excluded safety alerts will not appear on this dashboard. This is not a replacement for safety alarms.") }
    }
}

#Preview("Dashboard inspector") {
    let viewModel = MockDashboardViewModel()
    DashboardStudioInspectorView(
        container: viewModel.uiState.allContainers[0],
        viewModel: viewModel,
        onSelectContainer: { _ in },
        onSelectCard: { _ in },
        onMoveCard: { _, _, _ in true },
        onAddSectionBlock: { _ in },
        onCardDragStart: { _ in },
        onCardDragEnd: {},
        onDuplicate: {},
        onDelete: {},
        onBack: {},
        canManageTopLevel: true,
        widthClass: .narrow,
        isMovingCard: false
    )
}

@preconcurrency import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
@preconcurrency import shared

struct AddDashboardCardSheet: View {
    let containerId: String
    var fragmentType: DashboardFragmentType? = nil
    var dismissAfterAdd = false
    @StateViewModel var viewModel: DashboardViewModel
    var onAdded: ((String) -> Void)? = nil

    @Environment(\.dismiss) private var dismiss
    @State private var route = "picker"
    @State private var search = ""
    @State private var includeDiagnostics = false
    @State private var selectedEntityIds = Set<String>()
    @State private var selectedEntry: DashboardCardRecipe?
    @State private var selectedCandidate: DashboardEntityCandidate?
    @State private var selectedRecommendation: DashboardCardRecommendation?
    @State private var selectedRoom: String?
    @State private var draft = DashboardCardCatalog.shared.doNewDraft(family: .entity)
    @State private var configuring = false
    @State private var hasPendingConfiguration = false
    @State private var isSaving = false
    @State private var saveError: String?

    private var target: DashboardContainerUiState? {
        viewModel.uiState.allContainers.first { $0.id == containerId }
    }

    private var candidates: [DashboardEntityCandidate] {
        viewModel.editorState.catalogCandidates.filter { candidate in
            (includeDiagnostics || !candidate.isAdvanced) &&
            (search.isEmpty ||
                candidate.title.localizedStandardContains(search) ||
                candidate.entityId.localizedStandardContains(search) ||
                (candidate.deviceName?.localizedStandardContains(search) ?? false) ||
                (candidate.areaName?.localizedStandardContains(search) ?? false))
        }
    }

    private var roomNames: [String] {
        Array(Set(candidates.map { $0.areaName ?? "Unassigned" })).sorted {
            if $0 == "Unassigned" { return false }
            if $1 == "Unassigned" { return true }
            return $0.localizedStandardCompare($1) == .orderedAscending
        }
    }

    var body: some View {
        NavigationStack {
            Group {
                if configuring {
                    DashboardCardConfigurationView(
                        containerId: containerId,
                        draft: $draft,
                        viewModel: viewModel,
                        onSaved: finish
                    )
                } else {
                    catalog
                }
            }
            .navigationTitle(configuring ? "Customize Card" : title)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel", action: dismiss.callAsFunction)
                }
                if configuring || route != "picker" {
                    ToolbarItem(placement: .topBarLeading) {
                        Button("Back", action: goBack)
                    }
                }
            }
        }
        .onChange(of: configuring) { _, active in
            if active { hasPendingConfiguration = true }
        }
        .accessibilityIdentifier("dashboardCardCatalog")
    }

    private var title: String {
        switch route {
        case "home": selectedRoom ?? "Your Home"
        case "presentation": selectedCandidate?.title ?? "Choose Presentation"
        case "gallery", "gallerySources", "galleryDevices": "Card Gallery"
        default: "Add Cards"
        }
    }

    private var catalog: some View {
        List {
            if viewModel.editorState.registryLoading {
                ProgressView("Refreshing sources")
            }
            if let error = viewModel.editorState.registryError {
                Text(error).foregroundStyle(.orange)
                Button("Retry refresh", action: viewModel.refreshCardSources)
            }
            if route == "picker" {
                addToDashboard
            } else if route == "home" {
                yourHome
            } else if route == "gallery" {
                gallery
            } else if route == "galleryDevices" {
                galleryDevices
            } else if route == "presentation" {
                presentationPicker
            } else {
                gallerySources
            }
            if let saveError {
                Section { Text(saveError).foregroundStyle(.red) }
            }
            if hasPendingConfiguration {
                Section { Button("Resume Customization") { configuring = true } }
            }
        }
        .searchable(text: $search, prompt: route == "gallery" ? "Search card types" : "Search your home")
    }

    @ViewBuilder private var addToDashboard: some View {
        Section("Suggested") {
            ForEach(roomNames.prefix(5), id: \.self) { room in
                Button(room, systemImage: "house") { openRoom(room) }
            }
        }
        Section("Your Home") {
            if roomNames.isEmpty && !viewModel.editorState.registryLoading {
                ContentUnavailableView("No dashboard devices yet", systemImage: "house", description: Text("Connect Home Assistant, then refresh your home."))
            }
            ForEach(roomNames, id: \.self) { room in
                let count = candidates.filter { ($0.areaName ?? "Unassigned") == room && !$0.isGroup }.count
                Button {
                    openRoom(room)
                } label: {
                    HStack {
                        Label(room, systemImage: "rectangle.3.group")
                        Spacer()
                        Text("\(count) devices").foregroundStyle(.secondary)
                    }
                }
            }
        }
        Section {
            Button("Browse Cards & Blocks", systemImage: "rectangle.grid.2x2") {
                route = "gallery"
            }
            .accessibilityIdentifier("dashboardCatalogRoute_gallery")
            Text("Choose a presentation first, then connect it to your home.")
                .font(.caption)
                .foregroundStyle(.secondary)
        }
    }

    @ViewBuilder private var yourHome: some View {
        Section {
            Toggle("Include diagnostic entities", isOn: $includeDiagnostics)
        }

        let roomCandidates = candidates.filter { ($0.areaName ?? "Unassigned") == selectedRoom && !$0.isGroup }
        if roomCandidates.isEmpty && !viewModel.editorState.registryLoading {
            ContentUnavailableView("No compatible devices", systemImage: "square.dashed", description: Text("HomePilot cannot find dashboard devices in this room yet."))
        } else {
            Section("Suggested") {
                Text("Choose a device. HomePilot will recommend ways to display it.")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
            Section("Individual Devices") {
                ForEach(roomCandidates, id: \.entityId) { candidate in
                    Button { openPresentations(for: candidate) } label: {
                        VStack(alignment: .leading, spacing: 3) {
                            Text(candidate.title)
                            Text(candidate.domain.capitalized + (candidate.isAvailable ? "" : " · Unavailable"))
                                .font(.caption).foregroundStyle(.secondary)
                        }
                    }
                }
            }
        }
    }

    @ViewBuilder private var presentationPicker: some View {
        if let candidate = selectedCandidate {
            let recommendations = DashboardCardComposer.shared.recommendations(candidate: candidate)
            if recommendations.isEmpty {
                ContentUnavailableView("Not supported yet", systemImage: "square.slash", description: Text("HomePilot has no compatible presentation for \(candidate.title)."))
            } else {
                Section("Recommended for this device") {
                    Text(candidate.isAvailable ? "Live state shown below." : "Device is unavailable. Preview may be stale.")
                        .font(.caption).foregroundStyle(.secondary)
                }
                ForEach(recommendations, id: \.title) { recommendation in
                    let previewDraft = DashboardCardComposer.shared.draftFor(recommendation: recommendation, candidate: candidate)
                    Section {
                        Button {
                            selectedRecommendation = recommendation
                            draft = previewDraft
                        } label: {
                            VStack(alignment: .leading, spacing: 10) {
                                if let preview = viewModel.previewCard(draft: previewDraft), let target {
                                    DashboardCardSurfaceView(card: preview, size: target.cardSize) {
                                        DashboardCardContentView(card: preview, size: target.cardSize, viewModel: viewModel)
                                    }
                                    .disabled(true).allowsHitTesting(false)
                                }
                                HStack {
                                    VStack(alignment: .leading, spacing: 2) {
                                        Text(recommendation.title).font(.headline)
                                        Text(recommendation.description_).font(.caption).foregroundStyle(.secondary)
                                    }
                                    Spacer()
                                    if selectedRecommendation?.title == recommendation.title { Image(systemName: "checkmark.circle.fill").foregroundStyle(DashboardDesign.accent) }
                                }
                            }
                        }
                        .buttonStyle(.plain)
                    } header: {
                        if recommendation.priority >= 100 { Text("Recommended") }
                        else { Text("Other layouts") }
                    }
                }
                Section {
                    Button("Add to Dashboard", action: addPresentation)
                        .disabled(selectedRecommendation == nil || isSaving || target == nil || target?.isCardCapacityReached == true)
                        .accessibilityIdentifier("dashboardConfirmAddCard")
                    Button("Customize presentation") { configuring = true }
                        .disabled(selectedRecommendation == nil)
                }
            }
        } else {
            ContentUnavailableView("Choose a device", systemImage: "square.dashed")
        }
    }

    private var gallery: some View {
        ForEach(DashboardCardCatalog.shared.archetypes, id: \.name) { archetype in
            let recipes = DashboardCardCatalog.shared.recipes.filter {
                $0.archetype == archetype && entryMatchesSearch($0)
            }
            if !recipes.isEmpty {
                Section {
                    ForEach(recipes, id: \.id) { recipe in
                        Button {
                            selectedEntry = recipe
                            switch recipe.family {
                            case .deviceoverview:
                                route = "galleryDevices"
                            case .entitieslist, .groupcontrol:
                                draft = DashboardCardComposer.shared.draftFor(recipe: recipe, candidate: nil)
                                configuring = true
                            default:
                                route = "gallerySources"
                            }
                            search = ""
                        } label: {
                            VStack(alignment: .leading, spacing: 3) {
                                Text(recipe.title).font(.headline)
                                Text(recipe.description_).font(.caption).foregroundStyle(.secondary)
                            }
                        }
                        .accessibilityIdentifier("dashboardCatalog_\(recipe.id)")
                    }
                } header: {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(archetype.title)
                        Text(archetype.description_).textCase(nil)
                    }
                }
            }
        }
    }

    private var gallerySources: some View {
        Group {
            Toggle("Include diagnostic entities", isOn: $includeDiagnostics)
            if let entry = selectedEntry {
                ForEach(candidates.filter { DashboardCardComposer.shared.compatible(recipe: entry, candidate: $0) }, id: \.entityId) { candidate in
                    Button {
                        draft = DashboardCardComposer.shared.draftFor(recipe: entry, candidate: candidate)
                        configuring = true
                    } label: {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(candidate.title)
                            Text("\(candidate.entityId) · \(candidate.areaName ?? "Unassigned")")
                                .font(.caption)
                                .foregroundStyle(.secondary)
                        }
                    }
                }
            }
        }
    }

    private var galleryDevices: some View {
        ForEach(viewModel.editorState.devices.filter(deviceMatchesSearch), id: \.id) { device in
            Button {
                draft = DashboardCardCatalog.shared.doNewDraft(family: .deviceoverview)
                    .choosingDevice(device: device, candidates: viewModel.editorState.catalogCandidates)
                configuring = true
            } label: {
                Label(device.title, systemImage: "sensor")
            }
        }
    }

    private func entityRow(_ candidate: DashboardEntityCandidate) -> some View {
        let recommendation = DashboardCardComposer.shared.recommendations(candidate: candidate).first
        return HStack(spacing: 8) {
            Button {
                if selectedEntityIds.contains(candidate.entityId) {
                    selectedEntityIds.remove(candidate.entityId)
                } else {
                    selectedEntityIds.insert(candidate.entityId)
                }
            } label: {
                Label {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(candidate.title)
                        HStack(spacing: 4) {
                            Text(candidate.entityId)
                            if viewModel.editorState.usedEntityIds.contains(candidate.entityId) {
                                Text("· On dashboard")
                            }
                            if !candidate.isAvailable {
                                Text("· Unavailable")
                            }
                        }
                        .font(.caption)
                        .foregroundStyle(.secondary)
                        if let recommendation {
                            Text("Recommended: \(recommendation.recipe.title) · \(recommendation.reason)")
                                .font(.caption)
                                .foregroundStyle(.secondary)
                        }
                    }
                } icon: {
                    Image(systemName: selectedEntityIds.contains(candidate.entityId) ? "checkmark.circle.fill" : "circle")
                }
            }
            .buttonStyle(.plain)
            Spacer(minLength: 0)
            Button("Customize") {
                let recipe = DashboardCardComposer.shared.recommended(candidate: candidate)
                draft = DashboardCardComposer.shared.draftFor(recipe: recipe, candidate: candidate)
                configuring = true
            }
            .buttonStyle(.borderless)
        }
    }

    private func openRoom(_ room: String) {
        selectedRoom = room
        route = "home"
        search = ""
    }

    private func openPresentations(for candidate: DashboardEntityCandidate) {
        selectedCandidate = candidate
        let recommendation = DashboardCardComposer.shared.recommendations(candidate: candidate).first
        selectedRecommendation = recommendation
        if let recommendation { draft = DashboardCardComposer.shared.draftFor(recommendation: recommendation, candidate: candidate) }
        route = "presentation"
        search = ""
    }

    private func addPresentation() {
        guard let target, let selectedRecommendation, let selectedCandidate else { return }
        let cardDraft = DashboardCardComposer.shared.draftFor(recommendation: selectedRecommendation, candidate: selectedCandidate)
        isSaving = true
        saveError = nil
        Task { @MainActor in
            defer { isSaving = false }
            do {
                if let id = try await asyncFunction(for: viewModel.saveConfiguredCard(containerId: target.id, itemId: "", draft: cardDraft)) {
                    finish(id)
                } else {
                    saveError = viewModel.editorState.error ?? "Card could not be added"
                }
            } catch { saveError = error.localizedDescription }
        }
    }

    private var hasRoomForSelection: Bool {
        guard let target, let capacity = target.cardCapacity?.intValue else { return target != nil }
        return target.cards.count + selectedEntityIds.count <= capacity
    }

    private func deviceMatchesSearch(_ device: DashboardDeviceCandidate) -> Bool {
        search.isEmpty || device.title.localizedStandardContains(search)
    }

    private func entryMatchesSearch(_ entry: DashboardCardRecipe) -> Bool {
        search.isEmpty || entry.title.localizedStandardContains(search) || entry.keywords.contains { $0.localizedStandardContains(search) }
    }

    private func customizeSelected() {
        guard let id = selectedEntityIds.first,
              let candidate = viewModel.editorState.catalogCandidates.first(where: { $0.entityId == id }) else { return }
        let recipe = DashboardCardComposer.shared.recommended(candidate: candidate)
        draft = DashboardCardComposer.shared.draftFor(recipe: recipe, candidate: candidate)
        configuring = true
    }

    private func addSelected() {
        let selected = viewModel.editorState.catalogCandidates.filter { selectedEntityIds.contains($0.entityId) }
        let drafts = selected.map { candidate in
            DashboardCardComposer.shared.draftFor(
                recipe: DashboardCardComposer.shared.recommended(candidate: candidate),
                candidate: candidate
            )
        }
        isSaving = true
        saveError = nil
        Task { @MainActor in
            defer { isSaving = false }
            do {
                if let ids = try await asyncFunction(for: viewModel.saveConfiguredCards(containerId: containerId, drafts: drafts)),
                   let first = ids.first {
                    finish(first)
                } else {
                    saveError = viewModel.editorState.error ?? "Cards could not be added"
                }
            } catch {
                saveError = error.localizedDescription
            }
        }
    }

    private func finish(_ id: String) {
        dismiss()
        onAdded?(id)
    }

    private func goBack() {
        if configuring {
            configuring = false
            return
        }
        if route == "gallerySources" || route == "galleryDevices" {
            route = "gallery"
            selectedEntry = nil
        } else if route == "presentation" {
            route = "home"
            selectedCandidate = nil
            selectedRecommendation = nil
        } else {
            route = "picker"
            selectedEntityIds.removeAll()
        }
        search = ""
    }
}

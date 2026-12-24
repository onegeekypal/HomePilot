@preconcurrency import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
@preconcurrency import shared

/// New dashboard in three choices: a name, an icon, and what to start from.
/// Starting from a room or category copies its devices; the result is edited like any page.
struct NewDashboardSheet: View {
    @StateViewModel var viewModel: DashboardViewModel
    @Environment(\.dismiss) private var dismiss
    @State private var name = ""
    @State private var icon = Self.icons[0]
    @State private var start: Start = .empty
    @State private var roomId: String?
    @State private var categoryId: String?
    @State private var isCreating = false
    @FocusState private var nameFocused: Bool

    enum Start: String, CaseIterable, Identifiable {
        case empty = "Empty", room = "A room", category = "A category"
        var id: String { rawValue }
    }

    static let icons = [
        "rectangle.grid.2x2", "sun.max", "moon", "sofa", "bed.double", "fork.knife",
        "tv", "car", "leaf", "bolt", "shield", "figure.child",
    ]

    private var rooms: [DashboardNavigationEntryUiState] {
        viewModel.pageState.navigation.filter { $0.route.kind == .room }
    }

    private var categories: [DashboardNavigationEntryUiState] {
        viewModel.pageState.navigation.filter { $0.route.kind == .category }
    }

    private var startRoute: DashboardRoute? {
        switch start {
        case .empty: return nil
        case .room: return roomId.map { DashboardRoute.companion.room(areaId: $0) }
        case .category: return categories.first { $0.route.id == categoryId }?.route
        }
    }

    private var canCreate: Bool {
        !name.trimmingCharacters(in: .whitespaces).isEmpty && !isCreating && (start == .empty || startRoute != nil)
    }

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    TextField("Name", text: $name, prompt: Text("Evening, Kids' rooms, Garden…"))
                        .focused($nameFocused)
                        .submitLabel(.done)
                        .accessibilityIdentifier("newDashboardName")
                }
                Section("Icon") {
                    LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 10), count: 6), spacing: 10) {
                        ForEach(Self.icons, id: \.self) { symbol in
                            Button { icon = symbol } label: {
                                Image(systemName: symbol)
                                    .font(.title3)
                                    .frame(width: 44, height: 44)
                                    .foregroundStyle(icon == symbol ? Color.hpOnAccent : Color.accentColor)
                                    .background(icon == symbol ? Color.accentColor : Color.accentColor.opacity(0.12), in: Circle())
                            }
                            .buttonStyle(.plain)
                            .accessibilityLabel(symbol.replacingOccurrences(of: ".", with: " "))
                            .accessibilityAddTraits(icon == symbol ? .isSelected : [])
                        }
                    }
                    .padding(.vertical, Theme.Space.x4)
                }
                Section {
                    Picker("Start from", selection: $start) {
                        ForEach(Start.allCases) { Text($0.rawValue).tag($0) }
                    }
                    .pickerStyle(.segmented)
                    if start == .room {
                        Picker("Room", selection: $roomId) {
                            Text("Choose…").tag(String?.none)
                            ForEach(rooms, id: \.route) { Text($0.title).tag($0.route.id) }
                        }
                    } else if start == .category {
                        Picker("Category", selection: $categoryId) {
                            Text("Choose…").tag(String?.none)
                            ForEach(categories, id: \.route) { Text($0.title).tag($0.route.id) }
                        }
                    }
                } footer: {
                    Text(start == .empty
                         ? "Add devices with Edit after creating it."
                         : "Its devices are copied in; you can rearrange or remove them afterwards.")
                }
            }
            .navigationTitle("New Dashboard")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel", action: dismiss.callAsFunction)
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Create", action: create)
                        .disabled(!canCreate)
                        .accessibilityIdentifier("newDashboardCreate")
                }
            }
            .onAppear { nameFocused = true }
        }
        .accessibilityIdentifier("newDashboardSheet")
    }

    private func create() {
        isCreating = true
        let route = startRoute
        Task {
            let created = (try? await asyncFunction(for: viewModel.createCustomDashboard(name: name, icon: icon, startFrom: route))) ?? nil
            isCreating = false
            if created != nil { dismiss() }
        }
    }
}

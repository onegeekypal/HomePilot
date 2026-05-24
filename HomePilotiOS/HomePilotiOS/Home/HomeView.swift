import KMPNativeCoroutinesAsync
// Area chips subview: displays horizontal chips with all areas and filters devices by selected area.
import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct HomeView: View {
    @StateViewModel var homeViewModel: HomeViewModel
    @State private var isPresentingAddDeviceSheet: Bool = false
    @State private var isFetchingRegistries = false
    let columns = [GridItem(.flexible()), GridItem(.flexible())]

    @State private var selectedAreaId: String? = nil

    // Display devices based on selected area:
    // - If no area selected (nil): show favourite devices
    // - If area selected: show ALL devices in that area (not just favourites)
    private var displayedDevices: [DeviceRegistryEntry] {
        guard let selectedAreaId else { return homeViewModel.favouriteDevices }
        return homeViewModel.devices.filter { device in
            device.areaId == selectedAreaId
        }
    }

    struct AreaChipsView: View {
        let areas: [AreaInfo]
        @Binding var selectedAreaId: String?

        var body: some View {
            if !areas.isEmpty {
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        // "Favourites" chip
                        ChipView(title: "Favourites", isSelected: selectedAreaId == nil) {
                            selectedAreaId = nil
                        }
                        ForEach(areas) { area in
                            ChipView(title: area.name, isSelected: selectedAreaId == area.id) {
                                selectedAreaId = area.id
                            }
                        }
                    }
                    .padding(.horizontal)
                    .padding(.vertical, 4)
                }
            }
        }
    }

    struct ChipView: View {
        let title: String
        let isSelected: Bool
        let action: () -> Void

        var body: some View {
            Button(action: action) {
                Text(title)
                    .font(.subheadline)
                    .padding(.horizontal, 12)
                    .padding(.vertical, 6)
                    .background(isSelected ? Color.accentColor.opacity(0.15) : Color.secondary.opacity(0.12))
                    .foregroundStyle(isSelected ? Color.accentColor : Color.primary)
                    .clipShape(Capsule())
                    .overlay(
                        Capsule()
                            .stroke(isSelected ? Color.accentColor : Color.secondary.opacity(0.4), lineWidth: isSelected ? 1.5 : 1)
                    )
            }
            .buttonStyle(.plain)
        }
    }

    // Extracted header (buttons + chips) so we can reuse and center it when there are no devices
    private var headerView: some View {
        VStack(spacing: 8) {
            HStack {
                Button(action: {
                    isPresentingAddDeviceSheet = true
                }) {
                    Label("Add Favourite", systemImage: "plus")
                }
                .accessibilityIdentifier("addFavouriteButton")
                Spacer()
            }
            .padding(.horizontal)

            AreaChipsView(areas: homeViewModel.areas, selectedAreaId: $selectedAreaId)
        }
    }

    var body: some View {
        if homeViewModel.isConfigured {
            configuredBody
        } else {
            NotConfiguredView()
        }
    }

    private var configuredBody: some View {
        VStack(alignment: .leading, spacing: 0) {
            headerView

            if displayedDevices.isEmpty {
                Text(selectedAreaId == nil ? "No favourites yet" : "No devices in this area")
                    .foregroundStyle(.secondary)
                    .padding(.top, 16)
                    .frame(maxWidth: .infinity, alignment: .center)
            } else {
                ScrollView {
                    LazyVStack(spacing: 16) {
                        ForEach(displayedDevices) { device in
                            DeviceCard(device: device, homeViewModel: homeViewModel)
                        }
                    }
                    .padding()
                }
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
        .sheet(isPresented: $isPresentingAddDeviceSheet) {
            AddDashboardDeviceSheet(homeViewModel: homeViewModel)
        }
        .onAppear {
            if homeViewModel.connectionState is ConnectionState.Disconnected {
                Task {
                    do {
                        let _ = try await asyncFunction(for: homeViewModel.startDashboard())
                    } catch {
                        print("Failed with error: \(error)")
                    }
                }
            }

            // Fetch areas for the chips filter if not already loaded
            if homeViewModel.areas.isEmpty && !isFetchingRegistries {
                isFetchingRegistries = true
                Task {
                    do {
                        let _ = try await asyncFunction(for: homeViewModel.fetchRegistries())
                    } catch {
                        print("Failed to fetch registries: \(error)")
                    }
                    isFetchingRegistries = false
                }
            }
        }

    }
}

struct DeviceCard: View {
    let device: DeviceRegistryEntry
    @StateViewModel var homeViewModel: HomeViewModel
    let columns = [GridItem(.flexible()), GridItem(.flexible())]

    private var deviceName: String {
        device.nameByUser ?? device.name ?? "Unnamed Device"
    }

    private var deviceEntities: [EntityState] {
        homeViewModel.getEntityStatesForDevice(device: device)
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            // Device header
            HStack {
                VStack(alignment: .leading) {
                    Text(deviceName)
                        .font(.headline)
                    if let manufacturer = device.manufacturer, let model = device.model {
                        Text("\(manufacturer) \(model)")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                }
                Spacer()
                if device.disabled {
                    Image(systemName: "exclamationmark.triangle")
                        .foregroundStyle(.orange)
                }
            }

            // Entities grid
            if !deviceEntities.isEmpty {
                LazyVGrid(columns: columns, spacing: 8) {
                    ForEach(deviceEntities) { entityState in
                        GenericEntityCard(model: entityState.asCardModel) {
                        }
                        .equatable()
                    }
                }
            } else {
                Text("No entities available")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
        }
        .padding()
        .background(Color.secondary.opacity(0.1))
        .clipShape(RoundedRectangle(cornerRadius: 12))
    }
}

extension EntityState: @retroactive Identifiable {
    public var id: String {
        return entityId
    }
}

extension EntityState {
    var asCardModel: EntityStateCardModel {
        EntityStateCardModel(
            entityId: entityId,
            state: state,
            attributes: getAttributes()
        )
    }
}

#Preview("Connected Preview") {
    HomeView(homeViewModel: MockHomeViewModel())
}
//
//#Preview ("Disconnected Preview"){
//    HomeView(homeAssistantWS: MockHomeAssistantWSViewModel(state: ConnectionState.Disconnected()))
//}
//
//#Preview ("Loading Preview"){
//    HomeView(homeAssistantWS: MockHomeAssistantWSViewModel(state: ConnectionState.Connecting()))
//}

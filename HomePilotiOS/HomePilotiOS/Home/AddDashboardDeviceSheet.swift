//
//  AddDashboardDeviceSheet.swift
//  Home Pilot
//
//  Created by onegeekypal on 07/12/2025.
//  Copyright © 2025 orgName. All rights reserved.
//

import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct AddDashboardDeviceSheet: View {
    @StateViewModel var homeViewModel: HomeViewModel
    var body: some View {
        NavigationStack {
            switch homeViewModel.connectionState {
            case is ConnectionState.DataLoading, is ConnectionState.Connecting:
                ProgressView("Loading…")
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .center)
            case is ConnectionState.Connected:
                List {
                    ForEach(homeViewModel.devices, id: \.id) { (device: DeviceRegistryEntry) in
                        HStack {
                            VStack(alignment: .leading, spacing: 4) {
                                Text(device.nameByUser ?? device.name ?? "Unnamed Device")
                                    .font(.headline)
                                    .lineLimit(1)

                                if let manufacturer = device.manufacturer, let model = device.model {
                                    Text("\(manufacturer) \(model)")
                                        .font(.subheadline)
                                        .foregroundStyle(.secondary)
                                        .lineLimit(1)
                                }
                            }

                            Spacer()

                            if homeViewModel.favouriteDevices.contains(where: { $0.id == device.id }) {
                                Button("Remove") {
                                    Task {
                                        do {
                                            let _ = try await asyncFunction(for: homeViewModel.removeFavourite(deviceId: device.id))
                                        } catch {
                                            print("Failed with error: \(error)")
                                        }
                                    }
                                }
                                .buttonStyle(.bordered)
                                .controlSize(.small)
                            } else {
                                Button("Add") {
                                    Task {
                                        do {
                                            let _ = try await asyncFunction(for: homeViewModel.addFavourite(deviceId: device.id))
                                        } catch {
                                            print("Failed with error: \(error)")
                                        }
                                    }
                                }
                                .buttonStyle(.borderedProminent)
                                .controlSize(.small)
                            }
                        }
                    }
                }
            case is ConnectionState.Error:
                VStack(spacing: 12) {
                    Text("Something went wrong")
                    Button("Retry") {
                        Task {
                            do {
                                let _ = try await asyncFunction(for: homeViewModel.startDashboard())
                                let _ = try await asyncFunction(for: homeViewModel.fetchRegistries())
                            } catch {
                                print("Failed with error: \(error)")
                            }
                        }
                    }
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .center)
            default:
                VStack(spacing: 12) {
                    Text("Load devices for your dashboard")
                    Button("Get Devices") {
                        Task {
                            do {
                                let _ = try await asyncFunction(for: homeViewModel.startDashboard())
                                let _ = try await asyncFunction(for: homeViewModel.fetchRegistries())
                            } catch {
                                print("Failed with error: \(error)")
                            }
                        }
                    }
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .center)
            }

        }
        .onAppear {
            // Fetch devices and entity registries if not already loaded
            if homeViewModel.devices.isEmpty {
                Task {
                    do {
                        let _ = try await asyncFunction(for: homeViewModel.fetchRegistries())
                    } catch {
                        print("Failed to fetch registries: \(error)")
                    }
                }
            }
        }
    }
}


#Preview {
    AddDashboardDeviceSheet(homeViewModel: MockHomeViewModel())
}

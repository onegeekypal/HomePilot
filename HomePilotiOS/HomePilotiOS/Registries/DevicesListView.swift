//
//  DevicesListView.swift
//  Home Pilot
//
//  Created by GitHub Copilot on 11/01/2026.
//  Copyright © 2026 orgName. All rights reserved.
//

@preconcurrency import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
@preconcurrency import shared

extension DeviceRegistryEntry: @retroactive Identifiable {
    public var id: String {
        //        return self.id_
        return (self as AnyObject).value(forKey: "id") as? String ?? ""
    }
}

struct DevicesListView: View {
    @StateViewModel var homeAssistantViewModel: HomeAssistantViewModel
    @State private var isLoading = false
    @State private var searchText = ""
    @State private var errorMessage: String?
    
    private var filteredDevices: [DeviceRegistryEntry] {
        if searchText.isEmpty {
            return homeAssistantViewModel.devices
        }
        return homeAssistantViewModel.devices.filter { device in
            device.name?.localizedCaseInsensitiveContains(searchText) ?? false ||
            device.manufacturer?.localizedCaseInsensitiveContains(searchText) ?? false ||
            device.model?.localizedCaseInsensitiveContains(searchText) ?? false
        }
    }
    
    var body: some View {
        NavigationStack {
            Group {
                if homeAssistantViewModel.devices.isEmpty {
                    if isLoading {
                        ProgressView("Loading devices...")
                            .frame(maxWidth: .infinity, maxHeight: .infinity)
                    } else {
                        VStack(spacing: 16) {
                            Image(systemName: "app.connected.to.app.below.fill")
                                .font(.system(size: 64))
                                .foregroundStyle(.secondary)
                            Text("No Devices")
                                .font(.title2)
                                .fontWeight(.semibold)
                            Text("Tap the button below to load devices from Home Assistant")
                                .font(.subheadline)
                                .foregroundStyle(.secondary)
                                .multilineTextAlignment(.center)
                                .padding(.horizontal)
                            
                            if let error = errorMessage {
                                Text(error)
                                    .font(.caption)
                                    .foregroundStyle(.red)
                                    .padding(.horizontal)
                                    .multilineTextAlignment(.center)
                            }
                            
                            Button("Load Devices") {
                                Task {
                                    isLoading = true
                                    errorMessage = nil
                                    do {
                                        let _ = try await asyncFunction(for: homeAssistantViewModel.fetchRegistries())
                                        if homeAssistantViewModel.devices.isEmpty {
                                            errorMessage = "No devices found or connection failed"
                                        }
                                    } catch {
                                        Logger.shared.e(tag: "HomePilot", message: "Registry request failed")
                                        errorMessage = "Failed to connect to Home Assistant"
                                    }
                                    isLoading = false
                                }
                            }
                            .buttonStyle(.borderedProminent)
                        }
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                    }
                } else {
                    List {
                        ForEach(filteredDevices) { (device: DeviceRegistryEntry) in
                            NavigationLink {
                                DeviceDetailView(device: device, homeAssistantViewModel: homeAssistantViewModel)
                            } label: {
                                VStack(alignment: .leading, spacing: 8) {
                                    HStack {
                                        VStack(alignment: .leading, spacing: 4) {
                                            Text(device.nameByUser ?? device.name ?? "Unknown Device")
                                                .font(.headline)
                                            
                                            if let manufacturer = device.manufacturer, let model = device.model {
                                                Text("\(manufacturer) · \(model)")
                                                    .font(.subheadline)
                                                    .foregroundStyle(.secondary)
                                            }
                                        }
                                        
                                        Spacer()
                                        
                                        if device.disabled {
                                            Image(systemName: "exclamationmark.triangle")
                                                .foregroundStyle(.orange)
                                        }
                                    }
                                    
                                    if let areaId = device.areaId {
                                        HStack(spacing: 4) {
                                            Image(systemName: "location")
                                                .font(.caption)
                                            Text(areaName(for: areaId))
                                                .font(.caption)
                                        }
                                        .foregroundStyle(.secondary)
                                    }
                                    
                                    // Use the Identifiable computed `id` (reads underlying ObjC/Swift `id`)
                                    Text(device.id)
                                        .font(.caption2)
                                        .foregroundStyle(.tertiary)
                                }
                                .padding(.vertical, 4)
                            }
                        }
                    }
                    .scrollContentBackground(.hidden)
                    .searchable(text: $searchText, prompt: "Search devices")
                }
            }
            .navigationTitle("Devices")
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button {
                        Task {
                            isLoading = true
                            errorMessage = nil
                            do {
                                let _ = try await asyncFunction(for: homeAssistantViewModel.fetchRegistries())
                                if homeAssistantViewModel.devices.isEmpty {
                                    errorMessage = "No devices found or connection failed"
                                }
                            } catch {
                                Logger.shared.e(tag: "HomePilot", message: "Registry request failed")
                                errorMessage = "Failed to connect to Home Assistant"
                            }
                            isLoading = false
                        }
                    } label: {
                        Image(systemName: "arrow.clockwise")
                    }
                    .disabled(isLoading)
                }
            }
        }
    }
    
    private func areaName(for areaId: String) -> String {
        homeAssistantViewModel.areas.first(where: { $0.id == areaId })?.name ?? areaId
    }
}

#Preview {
    DevicesListView(homeAssistantViewModel: MockHomeAssistantViewModel())
}

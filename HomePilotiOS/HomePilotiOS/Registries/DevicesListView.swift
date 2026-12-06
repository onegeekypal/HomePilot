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
    @ScaledMetric(relativeTo: .largeTitle) private var placeholderIconSize: CGFloat = 64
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
                        VStack(spacing: Theme.Space.x16) {
                            Image(systemName: "app.connected.to.app.below.fill")
                                .font(.system(size: placeholderIconSize))
                                .foregroundStyle(Color.hpTextSecondary)
                            Text("No Devices")
                                .font(.title2)
                                .fontWeight(.semibold)
                            Text("Tap the button below to load devices from Home Assistant")
                                .font(.subheadline)
                                .foregroundStyle(Color.hpTextSecondary)
                                .multilineTextAlignment(.center)
                                .padding(.horizontal)
                            
                            if let error = errorMessage {
                                Text(error)
                                    .font(.hpCaption)
                                    .foregroundStyle(Color.hpAttentionText)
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
                            .prominentAccentButton()
                        }
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                    }
                } else {
                    List {
                        ForEach(filteredDevices) { (device: DeviceRegistryEntry) in
                            NavigationLink {
                                DeviceDetailView(device: device, homeAssistantViewModel: homeAssistantViewModel)
                            } label: {
                                VStack(alignment: .leading, spacing: Theme.Space.x8) {
                                    HStack {
                                        VStack(alignment: .leading, spacing: Theme.Space.x4) {
                                            Text(device.nameByUser ?? device.name ?? "Unknown Device")
                                                .font(.hpHeadline)
                                            
                                            if let manufacturer = device.manufacturer, let model = device.model {
                                                Text("\(manufacturer) · \(model)")
                                                    .font(.subheadline)
                                                    .foregroundStyle(Color.hpTextSecondary)
                                            }
                                        }
                                        
                                        Spacer()
                                        
                                        if device.disabled {
                                            Image(systemName: "exclamationmark.triangle")
                                                .foregroundStyle(Color.hpTextSecondary)
                                        }
                                    }
                                    
                                    if let areaId = device.areaId {
                                        HStack(spacing: Theme.Space.x4) {
                                            Image(systemName: "location")
                                                .font(.hpCaption)
                                            Text(areaName(for: areaId))
                                                .font(.hpCaption)
                                        }
                                        .foregroundStyle(Color.hpTextSecondary)
                                    }
                                    
                                    // Use the Identifiable computed `id` (reads underlying ObjC/Swift `id`)
                                    Text(device.id)
                                        .font(.hpCaption2)
                                        .foregroundStyle(.tertiary)
                                }
                                .padding(.vertical, Theme.Space.x4)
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

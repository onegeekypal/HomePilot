//
//  DeviceDetailView.swift
//  Home Pilot
//
//  Created by GitHub Copilot on 12/01/2026.
//  Copyright © 2026 orgName. All rights reserved.
//

import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct DeviceDetailView: View {
    let device: DeviceRegistryEntry
    @StateViewModel var homeAssistantViewModel: HomeAssistantViewModel
    
    private var entitiesForDevice: [EntityRegistryEntry] {
        homeAssistantViewModel.entities.filter { entity in
            entity.deviceId == device.id
        }
    }
    
    var body: some View {
        List {
            Section("Device Information") {
                LabeledContent("Name", value: device.nameByUser ?? device.name ?? "Unknown Device")
                
                if let manufacturer = device.manufacturer {
                    LabeledContent("Manufacturer", value: manufacturer)
                }
                
                if let model = device.model {
                    LabeledContent("Model", value: model)
                }
                
                if let areaId = device.areaId {
                    LabeledContent("Area") {
                        Text(areaName(for: areaId))
                            .foregroundStyle(.secondary)
                    }
                }
                
                LabeledContent("ID", value: device.id)
            }
            
            if let swVersion = device.swVersion {
                Section("Software") {
                    LabeledContent("Version", value: swVersion)
                }
            }
            
            if let hwVersion = device.hwVersion {
                Section("Hardware") {
                    LabeledContent("Version", value: hwVersion)
                }
            }
            
            Section("Status") {
                LabeledContent("Disabled") {
                    if device.disabled {
                        HStack {
                            Text("Yes")
                            if let disabledBy = device.disabledBy {
                                Text("(\(disabledBy))")
                                    .foregroundStyle(.secondary)
                            }
                        }
                    } else {
                        Text("No")
                    }
                }
            }
            
            Section {
                if entitiesForDevice.isEmpty {
                    HStack {
                        Spacer()
                        VStack(spacing: 12) {
                            Image(systemName: "list.bullet.rectangle")
                                .font(.system(size: 48))
                                .foregroundStyle(.secondary)
                            Text("No entities for this device")
                                .font(.subheadline)
                                .foregroundStyle(.secondary)
                        }
                        .padding(.vertical, 32)
                        Spacer()
                    }
                    .listRowBackground(Color.clear)
                } else {
                    ForEach(entitiesForDevice) { entity in
                        NavigationLink {
                            EntityDetailView(entity: entity, homeAssistantViewModel: homeAssistantViewModel)
                        } label: {
                            VStack(alignment: .leading, spacing: 6) {
                                HStack {
                                    VStack(alignment: .leading, spacing: 4) {
                                        Text(entity.name ?? entity.originalName ?? shortEntityId(entity.entityId))
                                            .font(.headline)
                                        
                                        Text(entity.platform.capitalized)
                                            .font(.subheadline)
                                            .foregroundStyle(.secondary)
                                    }
                                    
                                    Spacer()
                                    
                                    if entity.disabled {
                                        Image(systemName: "exclamationmark.triangle")
                                            .foregroundStyle(.orange)
                                    }
                                }
                                
                                Text(entity.entityId)
                                    .font(.caption2)
                                    .foregroundStyle(.tertiary)
                            }
                            .padding(.vertical, 4)
                        }
                    }
                }
            } header: {
                Text("Entities (\(entitiesForDevice.count))")
            }
        }
        .scrollContentBackground(.hidden)
        .navigationTitle(device.nameByUser ?? device.name ?? "Device")
        .navigationBarTitleDisplayMode(.inline)
    }
    
    private func areaName(for areaId: String) -> String {
        homeAssistantViewModel.areas.first(where: { $0.id == areaId })?.name ?? areaId
    }
}

#Preview {
    NavigationStack {
        DeviceDetailView(
            device: MockPreviewData.shared.sampleDevice,
            homeAssistantViewModel: MockHomeAssistantViewModel()
        )
    }
}

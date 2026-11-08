//
//  AreaDetailView.swift
//  Home Pilot
//
//  Created by GitHub Copilot on 12/01/2026.
//  Copyright © 2026 orgName. All rights reserved.
//

import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct AreaDetailView: View {
    let area: AreaInfo
    @StateViewModel var homeAssistantViewModel: HomeAssistantViewModel
    
    private var devicesInArea: [DeviceRegistryEntry] {
        homeAssistantViewModel.devices.filter { device in
            device.areaId == area.id
        }
    }
    
    var body: some View {
        List {
            Section("Area Information") {
                LabeledContent("Name", value: area.name)
                LabeledContent("ID", value: area.id)
                
                if let icon = area.icon {
                    LabeledContent("Icon", value: icon)
                }
                
                if !area.aliases.isEmpty {
                    LabeledContent("Aliases") {
                        Text(area.aliases.joined(separator: ", "))
                            .foregroundStyle(.secondary)
                    }
                }
            }
            
            Section {
                if devicesInArea.isEmpty {
                    HStack {
                        Spacer()
                        VStack(spacing: 12) {
                            Image(systemName: "app.connected.to.app.below.fill")
                                .font(.system(size: 48))
                                .foregroundStyle(.secondary)
                            Text("No devices in this area")
                                .font(.subheadline)
                                .foregroundStyle(.secondary)
                        }
                        .padding(.vertical, 32)
                        Spacer()
                    }
                    .listRowBackground(Color.clear)
                } else {
                    ForEach(devicesInArea) { device in
                        NavigationLink {
                            DeviceDetailView(device: device, homeAssistantViewModel: homeAssistantViewModel)
                        } label: {
                            VStack(alignment: .leading, spacing: 6) {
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
                                
                                Text(device.id)
                                    .font(.caption2)
                                    .foregroundStyle(.tertiary)
                            }
                            .padding(.vertical, 4)
                        }
                    }
                }
            } header: {
                Text("Devices (\(devicesInArea.count))")
            }
        }
        .scrollContentBackground(.hidden)
        .navigationTitle(area.name)
        .navigationBarTitleDisplayMode(.inline)
    }
}

#Preview {
    NavigationStack {
        AreaDetailView(
            area: MockPreviewData.shared.sampleArea,
            homeAssistantViewModel: MockHomeAssistantViewModel()
        )
    }
}

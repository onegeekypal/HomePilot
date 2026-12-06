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
    @ScaledMetric(relativeTo: .largeTitle) private var placeholderIconSize: CGFloat = 48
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
                            .foregroundStyle(Color.hpTextSecondary)
                    }
                }
            }
            
            Section {
                if devicesInArea.isEmpty {
                    HStack {
                        Spacer()
                        VStack(spacing: Theme.Space.x12) {
                            Image(systemName: "app.connected.to.app.below.fill")
                                .font(.system(size: placeholderIconSize))
                                .foregroundStyle(Color.hpTextSecondary)
                            Text("No devices in this area")
                                .font(.subheadline)
                                .foregroundStyle(Color.hpTextSecondary)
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
                                
                                Text(device.id)
                                    .font(.hpCaption2)
                                    .foregroundStyle(.tertiary)
                            }
                            .padding(.vertical, Theme.Space.x4)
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

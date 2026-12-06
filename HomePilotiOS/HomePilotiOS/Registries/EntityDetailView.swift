//
//  EntityDetailView.swift
//  Home Pilot
//
//  Created by GitHub Copilot on 11/01/2026.
//  Copyright © 2026 orgName. All rights reserved.
//

import SwiftUI
import shared
import KMPObservableViewModelSwiftUI

// Helper function to shorten entity IDs
func shortEntityId(_ entityId: String) -> String {
    entityId.split(separator: ".").last.map(String.init) ?? entityId
}

struct EntityDetailView: View {
    let entity: EntityRegistryEntry
    @StateViewModel var homeAssistantViewModel: HomeAssistantViewModel
    
    var body: some View {
        List {
            Section("Basic Information") {
                LabeledContent("Entity ID", value: entity.entityId)
                LabeledContent("Unique ID", value: entity.uniqueId)
                LabeledContent("Platform", value: entity.platform.capitalized)
                
                if let name = entity.name {
                    LabeledContent("Name", value: name)
                }
                
                if let originalName = entity.originalName {
                    LabeledContent("Original Name", value: originalName)
                }
            }
            
            Section("Associations") {
                if let areaId = entity.areaId {
                    LabeledContent("Area") {
                        Text(areaName(for: areaId))
                            .foregroundStyle(Color.hpTextSecondary)
                    }
                }
                
                if let deviceId = entity.deviceId {
                    LabeledContent("Device") {
                        Text(deviceName(for: deviceId))
                            .foregroundStyle(Color.hpTextSecondary)
                    }
                }
                
                if let configEntryId = entity.configEntryId {
                    LabeledContent("Config Entry", value: configEntryId)
                        .font(.hpCaption)
                }
            }
            
            Section("Status") {
                LabeledContent("Disabled") {
                    if entity.disabled {
                        HStack {
                            Text("Yes")
                            if let disabledBy = entity.disabledBy {
                                Text("(\(disabledBy))")
                                    .foregroundStyle(Color.hpTextSecondary)
                            }
                        }
                    } else {
                        Text("No")
                    }
                }
                
                if let hiddenBy = entity.hiddenBy {
                    LabeledContent("Hidden By", value: hiddenBy)
                }
                
                if let entityCategory = entity.entityCategory {
                    LabeledContent("Category", value: entityCategory.capitalized)
                }
            }
            
            if let icon = entity.icon ?? entity.originalIcon {
                Section("Appearance") {
                    LabeledContent("Icon", value: icon)
                }
            }
        }
        .scrollContentBackground(.hidden)
        .navigationTitle(entity.name ?? shortEntityId(entity.entityId))
        .navigationBarTitleDisplayMode(.inline)
    }
    
    private func areaName(for areaId: String) -> String {
        if let area = homeAssistantViewModel.areas.first(where: { $0.id == areaId }) {
            return area.name
        }
        return areaId
    }
    
    private func deviceName(for deviceId: String) -> String {
        if let device = homeAssistantViewModel.devices.first(where: { $0.id == deviceId }) {
            return device.name ?? deviceId
        }
        return deviceId
    }
}

#Preview {
    NavigationStack {
        EntityDetailView(
            entity: MockPreviewData.shared.sampleEntity,
            homeAssistantViewModel: MockHomeAssistantViewModel()
        )
    }
}

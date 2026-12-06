//
//  EntitiesListView.swift
//  Home Pilot
//
//  Created by GitHub Copilot on 11/01/2026.
//  Copyright © 2026 orgName. All rights reserved.
//

@preconcurrency import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
@preconcurrency import shared

extension EntityRegistryEntry: @retroactive Identifiable {
    public var id: String {
        return entityId
    }
}

struct EntitiesListView: View {
    @ScaledMetric(relativeTo: .largeTitle) private var placeholderIconSize: CGFloat = 64
    @StateViewModel var homeAssistantViewModel: HomeAssistantViewModel
    @State private var isLoading = false
    @State private var searchText = ""
    @State private var filterByArea: String? = nil
    @State private var errorMessage: String?
    
    private var filteredEntities: [EntityRegistryEntry] {
        var filtered = homeAssistantViewModel.entities
        
        if !searchText.isEmpty {
            filtered = filtered.filter { entity in
                entity.entityId.localizedCaseInsensitiveContains(searchText) ||
                entity.name?.localizedCaseInsensitiveContains(searchText) ?? false ||
                entity.platform.localizedCaseInsensitiveContains(searchText)
            }
        }
        
        return filtered
    }
    
    var body: some View {
        NavigationStack {
            Group {
                if homeAssistantViewModel.entities.isEmpty {
                    if isLoading {
                        ProgressView("Loading entities...")
                            .frame(maxWidth: .infinity, maxHeight: .infinity)
                    } else {
                        VStack(spacing: Theme.Space.x16) {
                            Image(systemName: "list.bullet.rectangle")
                                .font(.system(size: placeholderIconSize))
                                .foregroundStyle(Color.hpTextSecondary)
                            Text("No Entities")
                                .font(.title2)
                                .fontWeight(.semibold)
                            Text("Tap the button below to load entities from Home Assistant")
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
                            
                            Button("Load Entities") {
                                Task {
                                    isLoading = true
                                    errorMessage = nil
                                    do {
                                        let _ = try await asyncFunction(for: homeAssistantViewModel.fetchRegistries())
                                        if homeAssistantViewModel.entities.isEmpty {
                                            errorMessage = "No entities found or connection failed"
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
                        ForEach(filteredEntities) { entity in
                            NavigationLink {
                                EntityDetailView(entity: entity, homeAssistantViewModel: homeAssistantViewModel)
                            } label: {
                                VStack(alignment: .leading, spacing: Theme.Space.x8) {
                                    HStack {
                                        VStack(alignment: .leading, spacing: Theme.Space.x4) {
                                            Text(entity.name ?? entity.originalName ?? shortEntityId(entity.entityId))
                                                .font(.hpHeadline)
                                            
                                            Text(entity.platform.capitalized)
                                                .font(.subheadline)
                                                .foregroundStyle(Color.hpTextSecondary)
                                        }
                                        
                                        Spacer()
                                        
                                        if entity.disabled {
                                            Image(systemName: "exclamationmark.triangle")
                                                .foregroundStyle(Color.hpTextSecondary)
                                        }
                                    }
                                    
                                    HStack(spacing: Theme.Space.x12) {
                                        if let areaId = entity.areaId {
                                            Label(areaName(for: areaId), systemImage: "location")
                                                .font(.hpCaption)
                                                .foregroundStyle(Color.hpTextSecondary)
                                        }
                                        
                                        if let deviceId = entity.deviceId {
                                            Label(deviceName(for: deviceId), systemImage: "app.connected.to.app.below.fill")
                                                .font(.hpCaption)
                                                .foregroundStyle(Color.hpTextSecondary)
                                        }
                                    }
                                    
                                    HStack(spacing: Theme.Space.x12) {
                                        Label(entity.platform, systemImage: "cube.box")
                                            .font(.hpCaption)
                                            .foregroundStyle(Color.hpTextSecondary)
                                        
                                        if entity.disabled {
                                            Label("Disabled", systemImage: "xmark.circle")
                                                .font(.hpCaption)
                                                .foregroundStyle(Color.hpTextSecondary)
                                        }
                                    }
                                    
                                    Text(entity.entityId)
                                        .font(.hpCaption2)
                                        .foregroundStyle(.tertiary)
                                }
                                .padding(.vertical, Theme.Space.x4)
                            }
                        }
                    }
                    .scrollContentBackground(.hidden)
                    .searchable(text: $searchText, prompt: "Search entities")
                }
            }
            .navigationTitle("Entities")
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button {
                        Task {
                            isLoading = true
                            errorMessage = nil
                            do {
                                let _ = try await asyncFunction(for: homeAssistantViewModel.fetchRegistries())
                                if homeAssistantViewModel.entities.isEmpty {
                                    errorMessage = "No entities found or connection failed"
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
        // AreaInfo implements Identifiable via computed `id`, so use that
        homeAssistantViewModel.areas.first(where: { $0.id == areaId })?.name ?? areaId
    }
    
    private func deviceName(for deviceId: String) -> String {
        // Device registry entries expose `id_` as the underlying identifier
        homeAssistantViewModel.devices.first(where: { $0.id == deviceId })?.name ?? deviceId
    }
}

#Preview {
    EntitiesListView(homeAssistantViewModel: MockHomeAssistantViewModel())
}

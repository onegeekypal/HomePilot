//
//  EntitiesListView.swift
//  Home Pilot
//
//  Created by GitHub Copilot on 11/01/2026.
//  Copyright © 2026 orgName. All rights reserved.
//

import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

extension EntityRegistryEntry: @retroactive Identifiable {
    public var id: String {
        return entityId
    }
}

struct EntitiesListView: View {
    @StateViewModel var homeViewModel: HomeViewModel
    @State private var isLoading = false
    @State private var searchText = ""
    @State private var filterByArea: String? = nil
    @State private var errorMessage: String?
    
    private var filteredEntities: [EntityRegistryEntry] {
        var filtered = homeViewModel.entities
        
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
                if homeViewModel.entities.isEmpty {
                    if isLoading {
                        ProgressView("Loading entities...")
                            .frame(maxWidth: .infinity, maxHeight: .infinity)
                    } else {
                        VStack(spacing: 16) {
                            Image(systemName: "list.bullet.rectangle")
                                .font(.system(size: 64))
                                .foregroundStyle(.secondary)
                            Text("No Entities")
                                .font(.title2)
                                .fontWeight(.semibold)
                            Text("Tap the button below to load entities from Home Assistant")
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
                            
                            Button("Load Entities") {
                                Task {
                                    isLoading = true
                                    errorMessage = nil
                                    do {
                                        let _ = try await asyncFunction(for: homeViewModel.fetchRegistries())
                                        if homeViewModel.entities.isEmpty {
                                            errorMessage = "No entities found or connection failed"
                                        }
                                    } catch {
                                        print("Failed to fetch registries: \(error)")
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
                        ForEach(filteredEntities) { entity in
                            NavigationLink {
                                EntityDetailView(entity: entity, homeViewModel: homeViewModel)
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
                                    
                                    HStack(spacing: 12) {
                                        if let areaId = entity.areaId {
                                            Label(areaName(for: areaId), systemImage: "location")
                                                .font(.caption)
                                                .foregroundStyle(.secondary)
                                        }
                                        
                                        if let deviceId = entity.deviceId {
                                            Label(deviceName(for: deviceId), systemImage: "app.connected.to.app.below.fill")
                                                .font(.caption)
                                                .foregroundStyle(.secondary)
                                        }
                                    }
                                    
                                    HStack(spacing: 12) {
                                        Label(entity.platform, systemImage: "cube.box")
                                            .font(.caption)
                                            .foregroundStyle(.secondary)
                                        
                                        if entity.disabled {
                                            Label("Disabled", systemImage: "xmark.circle")
                                                .font(.caption)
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
                                let _ = try await asyncFunction(for: homeViewModel.fetchRegistries())
                                if homeViewModel.entities.isEmpty {
                                    errorMessage = "No entities found or connection failed"
                                }
                            } catch {
                                print("Failed to fetch registries: \(error)")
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
        homeViewModel.areas.first(where: { $0.id == areaId })?.name ?? areaId
    }
    
    private func deviceName(for deviceId: String) -> String {
        // Device registry entries expose `id_` as the underlying identifier
        homeViewModel.devices.first(where: { $0.id == deviceId })?.name ?? deviceId
    }
}

#Preview {
    EntitiesListView(homeViewModel: MockHomeViewModel())
}

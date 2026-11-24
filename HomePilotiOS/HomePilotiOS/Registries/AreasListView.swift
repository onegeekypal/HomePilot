//
//  AreasListView.swift
//  Home Pilot
//
//  Created by GitHub Copilot on 11/01/2026.
//  Copyright © 2026 orgName. All rights reserved.
//

@preconcurrency import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
@preconcurrency import shared

extension AreaInfo: @retroactive Identifiable {
    public var id: String {
        // AreaInfo's generated ObjC/Swift property is named `id` (conflicts with this computed property),
        // so access the underlying value via KVC to avoid recursion.
        return (self as AnyObject).value(forKey: "id") as? String ?? ""
    }
}

struct AreasListView: View {
    @StateViewModel var homeAssistantViewModel: HomeAssistantViewModel
    @State private var isLoading = false
    @State private var errorMessage: String?
    
    var body: some View {
        NavigationStack {
            Group {
                if homeAssistantViewModel.areas.isEmpty {
                    if isLoading {
                        ProgressView("Loading areas...")
                            .frame(maxWidth: .infinity, maxHeight: .infinity)
                    } else {
                        VStack(spacing: 16) {
                            Image(systemName: "square.grid.2x2")
                                .font(.system(size: 64))
                                .foregroundStyle(.secondary)
                            Text("No Areas")
                                .font(.title2)
                                .fontWeight(.semibold)
                            Text("Tap the button below to load areas from Home Assistant")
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
                            
                            Button("Load Areas") {
                                Task {
                                    isLoading = true
                                    errorMessage = nil
                                    do {
                                        let _ = try await asyncFunction(for: homeAssistantViewModel.fetchRegistries())
                                        if homeAssistantViewModel.areas.isEmpty {
                                            errorMessage = "No areas found or connection failed"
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
                        ForEach(homeAssistantViewModel.areas) { (area: AreaInfo) in
                            NavigationLink {
                                AreaDetailView(area: area, homeAssistantViewModel: homeAssistantViewModel)
                            } label: {
                                HStack(spacing: 12) {
                                    if let icon = area.icon {
                                        Image(systemName: mapMaterialDesignToSF(icon))
                                            .font(.title2)
                                            .foregroundStyle(.tint)
                                            .frame(width: 40)
                                    } else {
                                        Image(systemName: "square.dashed")
                                            .font(.title2)
                                            .foregroundStyle(.secondary)
                                            .frame(width: 40)
                                    }
                                    
                                    VStack(alignment: .leading, spacing: 4) {
                                        Text(area.name)
                                            .font(.headline)
                                        
                                        if !area.aliases.isEmpty {
                                            Text("Aliases: \(area.aliases.joined(separator: ", "))")
                                                .font(.caption)
                                                .foregroundStyle(.secondary)
                                        }
                                        
                                        // Use the Identifiable `id` computed property (reads underlying `id` value)
                                        Text(area.id)
                                            .font(.caption2)
                                            .foregroundStyle(.tertiary)
                                    }
                                }
                                .padding(.vertical, 4)
                            }
                        }
                    }
                    .scrollContentBackground(.hidden)
                }
            }
            .navigationTitle("Areas")
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button {
                        Task {
                            isLoading = true
                            errorMessage = nil
                            do {
                                let _ = try await asyncFunction(for: homeAssistantViewModel.fetchRegistries())
                                if homeAssistantViewModel.areas.isEmpty {
                                    errorMessage = "No areas found or connection failed"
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
    
    // Helper to map Material Design Icons to SF Symbols
    private func mapMaterialDesignToSF(_ mdiIcon: String) -> String {
        // Remove "mdi:" prefix if present
        let icon = mdiIcon.replacingOccurrences(of: "mdi:", with: "")
        
        // Map common MDI icons to SF Symbols
        switch icon {
        case "sofa": return "sofa"
        case "bed": return "bed.double"
        case "silverware-fork-knife": return "fork.knife"
        case "stove": return "oven"
        case "shower": return "shower"
        case "toilet": return "toilet"
        case "car": return "car"
        case "home": return "house"
        case "office-building": return "building.2"
        case "tree": return "tree"
        default: return "square.dashed"
        }
    }
}

#Preview {
    AreasListView(homeAssistantViewModel: MockHomeAssistantViewModel())
}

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
    @ScaledMetric(relativeTo: .title2) private var rowIconWidth: CGFloat = 40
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
                        EmptyStateView(
                            systemImage: "square.grid.2x2",
                            title: "No Areas",
                            message: "Tap the button below to load areas from Home Assistant",
                            errorText: errorMessage
                        ) {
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
                            .prominentAccentButton()
                        }
                    }
                } else {
                    List {
                        ForEach(homeAssistantViewModel.areas) { (area: AreaInfo) in
                            NavigationLink {
                                AreaDetailView(area: area, homeAssistantViewModel: homeAssistantViewModel)
                            } label: {
                                HStack(spacing: Theme.Space.x12) {
                                    if let icon = area.icon {
                                        Image(systemName: mapMaterialDesignToSF(icon))
                                            .font(.hpTitle)
                                            .foregroundStyle(.tint)
                                            .frame(width: rowIconWidth)
                                    } else {
                                        Image(systemName: "square.dashed")
                                            .font(.hpTitle)
                                            .foregroundStyle(Color.hpTextSecondary)
                                            .frame(width: rowIconWidth)
                                    }
                                    
                                    VStack(alignment: .leading, spacing: Theme.Space.x4) {
                                        Text(area.name)
                                            .font(.hpHeadline)
                                        
                                        if !area.aliases.isEmpty {
                                            Text("Aliases: \(area.aliases.joined(separator: ", "))")
                                                .font(.hpCaption)
                                                .foregroundStyle(Color.hpTextSecondary)
                                        }
                                        
                                        // Use the Identifiable `id` computed property (reads underlying `id` value)
                                        Text(area.id)
                                            .font(.hpCaption2)
                                            .foregroundStyle(.tertiary)
                                    }
                                }
                                .padding(.vertical, Theme.Space.x4)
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

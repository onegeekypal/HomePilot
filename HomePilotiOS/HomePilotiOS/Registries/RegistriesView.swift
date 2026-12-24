//
//  RegistriesView.swift
//  Home Pilot
//
//  Created by GitHub Copilot on 11/01/2026.
//

import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct RegistriesView: View {
    @StateViewModel var homeAssistantViewModel: HomeAssistantViewModel
    @State private var selectedSegment = 0

    var body: some View {
        if homeAssistantViewModel.isConfigured {
            VStack(spacing: Theme.Space.x12) {
                Picker("Registry", selection: $selectedSegment) {
                    Text("Areas").tag(0)
                    Text("Devices").tag(1)
                    Text("Entities").tag(2)
                }
                .pickerStyle(.segmented)
                .padding(.horizontal, Theme.Space.x16)
                .accessibilityIdentifier("registriesPicker")

                Group {
                    switch selectedSegment {
                    case 0:
                        AreasListView(homeAssistantViewModel: homeAssistantViewModel)
                    case 1:
                        DevicesListView(homeAssistantViewModel: homeAssistantViewModel)
                    default:
                        EntitiesListView(homeAssistantViewModel: homeAssistantViewModel)
                    }
                }
            }
        } else {
            NotConfiguredView()
        }
    }
}

#Preview {
    RegistriesView(homeAssistantViewModel: MockHomeAssistantViewModel())
}

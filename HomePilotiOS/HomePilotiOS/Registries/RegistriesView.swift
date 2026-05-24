//
//  RegistriesView.swift
//  Home Pilot
//
//  Created by GitHub Copilot on 11/01/2026.
//  Copyright © 2026 orgName. All rights reserved.
//

import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct RegistriesView: View {
    @StateViewModel var homeViewModel: HomeViewModel
    @State private var selectedSegment = 0

    var body: some View {
        if homeViewModel.isConfigured {
            VStack(spacing: 12) {
                Picker("Registry", selection: $selectedSegment) {
                    Text("Areas").tag(0)
                    Text("Devices").tag(1)
                    Text("Entities").tag(2)
                }
                .pickerStyle(.segmented)
                .padding(.horizontal)
                .accessibilityIdentifier("registriesPicker")

                Group {
                    switch selectedSegment {
                    case 0:
                        AreasListView(homeViewModel: homeViewModel)
                    case 1:
                        DevicesListView(homeViewModel: homeViewModel)
                    default:
                        EntitiesListView(homeViewModel: homeViewModel)
                    }
                }
            }
        } else {
            NotConfiguredView()
        }
    }
}

#Preview {
    RegistriesView(homeViewModel: MockHomeViewModel())
}

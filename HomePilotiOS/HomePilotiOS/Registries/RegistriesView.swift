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
    @State private var selectedTab = 0
    
    var body: some View {
        TabView(selection: $selectedTab) {
            AreasListView(homeViewModel: homeViewModel)
                .tabItem {
                    Label("Areas", systemImage: "square.grid.2x2")
                }
                .tag(0)
            
            DevicesListView(homeViewModel: homeViewModel)
                .tabItem {
                    Label("Devices", systemImage: "app.connected.to.app.below.fill")
                }
                .tag(1)
            
            EntitiesListView(homeViewModel: homeViewModel)
                .tabItem {
                    Label("Entities", systemImage: "list.bullet.rectangle")
                }
                .tag(2)
        }
    }
}

#Preview {
    RegistriesView(homeViewModel: HomeViewModel())
}

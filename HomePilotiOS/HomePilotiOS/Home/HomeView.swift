import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

extension DeviceState: @retroactive Identifiable {
    public var id: String {
        return entityId
    }
}

extension DeviceState {
    var asCardModel: DeviceStateCardModel {
        DeviceStateCardModel(
            entityId: entityId,
            state: state,
            attributes: getAttributes()
        )
    }
}

struct HomeView: View {
    @StateViewModel var homeViewModel: HomeViewModel
    @EnvironmentViewModel var loginViewModel: LoginViewModel
    @State private var isPresentingAddDeviceSheet: Bool = false
    let columns = [GridItem(.flexible()), GridItem(.flexible())]

    var body: some View {

        VStack {
            HStack {
                Button(action: {
                    isPresentingAddDeviceSheet = true
                }) {
                    Label("Add Device", systemImage: "plus")
                }
                Spacer()
                Button(action: {
                    loginViewModel.signOut()
                }) {
                    HStack {
                        Image(systemName: "lock")
                        Text("Logout")
                    }
                }
            }
            .padding(.horizontal)

            if !homeViewModel.favouriteDevices.isEmpty {
                ScrollView {
                    LazyVGrid(columns: columns, spacing: 12) {
                        ForEach(homeViewModel.favouriteDevices.map {
                            $0.asCardModel
                        }, id: \.entityId) { model in
                            GenericEntityCard(model: model) {
                            }
                            .equatable()
                        }
                    }
                    .padding()
                }
            } else {
                Text("list is empty")
            }
        }
        .sheet(isPresented: $isPresentingAddDeviceSheet) {
            AddDashboardDeviceSheet(homeViewModel: homeViewModel)
        }
        .onAppear {
            if homeViewModel.connectionState is ConnectionState.Disconnected {
                Task {
                    do {
                        let _ = try await asyncFunction(for: homeViewModel.startDashboard())
                    } catch {
                        print("Failed with error: \(error)")
                    }
                }
            }
        }

    }
}

#Preview("Connected Preview") {
    HomeView(homeViewModel: MockHomeViewModel())
}
//
//#Preview ("Disconnected Preview"){
//    HomeView(homeAssistantWS: MockHomeAssistantWSViewModel(state: ConnectionState.Disconnected()))
//}
//
//#Preview ("Loading Preview"){
//    HomeView(homeAssistantWS: MockHomeAssistantWSViewModel(state: ConnectionState.Connecting()))
//}


import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

extension DeviceState: @retroactive Identifiable {
    public var id: String {
        return entityId
    }
}

struct HomeView: View {
    @StateViewModel var homeViewModel: HomeViewModel
    @EnvironmentViewModel var loginViewModel: LoginViewModel

    var body: some View {
        VStack {
            Button(action: {
                loginViewModel.signOut()
            }) {
                HStack {
                    Image(systemName: "lock")
                    Text("Logout")
                }
            }
            switch homeViewModel.connectionState {
            case is ConnectionState.Connected:
                Text("Connected")
                    .font(.title)
                    .foregroundColor(.green)
                Text("States: \(homeViewModel.deviceStates.count)")
                    .font(.headline)
               
                List {
                    ForEach(homeViewModel.deviceStates.compactMap { $0.value })
                    { (state: DeviceState) in
                        let attributes = state.getAttributes()

                        VStack {
                            HStack {
                                Text(attributes["friendly_name"] ?? "Unknown")
                                Divider()
                                Text(state.state)
                            }
                            if let jsonData = try? JSONSerialization.data(
                                withJSONObject: attributes,
                                options: .prettyPrinted
                            ) {
                                if let jsonString = String(
                                    data: jsonData,
                                    encoding: .utf8
                                ) {
                                    Text(jsonString)
                                        .font(.caption)
                                        .lineLimit(nil)

                                }

                            }
                            Text(
                                state.lastChanged?.epochSeconds.formatted()
                                    ?? "Error"
                            )
                            Text(
                                state.lastUpdated?.epochSeconds.formatted()
                                    ?? "Error"
                            )

                        }
                    }
                }

            case is ConnectionState.Disconnected, is ConnectionState.Error:
                VStack(spacing: 10) {
                    Text("Connection Error")
                        .font(.title)
                        .foregroundColor(.red)
                    Button(action: {
                        homeViewModel.reconnect()
                    }) {
                        HStack {
                            Image(systemName: "arrow.clockwise")
                            Text("Retry")
                        }
                        .font(.headline)
                        .foregroundColor(.blue)
                    }
                    .buttonStyle(PlainButtonStyle())
                }

            case is ConnectionState.Connecting, is ConnectionState.DataLoading:
                VStack {
                    ProgressView()
                        .progressViewStyle(CircularProgressViewStyle())
                    Text("Loading...")
                        .font(.headline)
                        .padding(.top, 10)
                }

            default:
                Text("Unknown state")
                    .foregroundColor(.gray)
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

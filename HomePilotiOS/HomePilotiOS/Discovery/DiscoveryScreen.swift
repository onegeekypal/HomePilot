import SwiftUI
import KMPObservableViewModelSwiftUI
import shared

struct DiscoveryScreen: View {
    @StateViewModel var viewModel: DiscoveryViewModel
    @State private var showError = false

    var body: some View {
        NavigationStack {
            Group {
                if viewModel.uiState.servers.isEmpty && !viewModel.uiState.isScanning {
                    VStack {
                        Spacer()
                        Text("No servers found")
                            .foregroundStyle(.secondary)
                        Spacer()
                    }
                } else {
                    List(viewModel.uiState.servers, id: \.id) { server in
                        DiscoveryRowView(server: server)
                    }
                    .listStyle(.plain)
                }
            }
            .navigationTitle("Discover Servers")
            .toolbar {
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button("Discover") {
                        viewModel.startScan()
                    }
                    .disabled(viewModel.uiState.isScanning)
                }
            }
            .overlay {
                if viewModel.uiState.isScanning {
                    ProgressView()
                }
            }
            .refreshable {
                viewModel.startScan()
            }
            .alert("Error", isPresented: $showError, presenting: viewModel.uiState.error) { _ in
                Button("OK", role: .cancel) { showError = false }
            } message: { error in
                Text(error)
            }
            .onChange(of: viewModel.uiState.error) { newValue in
                showError = newValue != nil
            }
        }
    }
}

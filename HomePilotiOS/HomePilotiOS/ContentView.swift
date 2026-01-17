import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct ContentView: View {
    @StateViewModel private var viewModel = LoginViewModel()

    var body: some View {
        VStack {
            MainPageView(selectedTab: .home)
                .environmentViewModel(viewModel)
        }
        .alert("Login Error", isPresented: $viewModel.showAlert) {}
    }
}
#Preview("Login View") {
    ContentView()
        .environmentViewModel(LoginViewModel())
}

import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct ContentView: View {
    @StateViewModel private var viewModel = LoginViewModel()

    var body: some View {
        VStack {
            switch viewModel.loginState {
            case is LoginState.Loading:
                ProgressView("Logging in...")
            case is LoginState.Success:
                MainPageView()
                    .environmentViewModel(viewModel)
            case is LoginState.SignedOut:
                NavigationView {
                    LoginView(viewModel: viewModel)
                }
                .navigationViewStyle(StackNavigationViewStyle())
            default:
                EmptyView()
            }
        }.alert("Login Error", isPresented: $viewModel.showAlert) {}
    }
}

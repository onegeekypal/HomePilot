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
            case is LoginState.SignedOut:
                LoginView(viewModel: viewModel)
            default:
                EmptyView()
            }
        }.alert("Login Error", isPresented: $viewModel.showAlert) {}
    }
}

import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct ContentView: View {
    @StateViewModel private var viewModel = LoginViewModel()

    var body: some View {
        VStack {
            HomeView(
                homeViewModel: HomeViewModel()
            ).environmentViewModel(viewModel)
//            switch viewModel.loginState {
//            case _ as LoginState.Loading:
//                ProgressView("Logging in...")
//            case _ as LoginState.Success:
//                MainPageView(selectedTab: .home)
//                    .environmentViewModel(viewModel)
//            case _ as LoginState.SignedOut:
//                NavigationView {
//                    LoginView(viewModel: viewModel)
//                }
//                .navigationViewStyle(StackNavigationViewStyle())
//            default:
//                EmptyView()
//            }
        }
        .alert("Login Error", isPresented: $viewModel.showAlert) {}
    }
}
#Preview("Login View") {
    ContentView()
        .environmentViewModel(LoginViewModel())
}

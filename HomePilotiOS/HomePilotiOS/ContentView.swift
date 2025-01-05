import KMPObservableViewModelSwiftUI
import shared
import SwiftUI

struct ContentView: View {
    @StateViewModel private var viewModel = LoginViewModel()

    var body: some View {
        VStack {
            switch viewModel.loginState {
            case is LoginState.Loading:
                ProgressView("Logging in...")
            case is LoginState.Success:
                VStack {
                    Text("Welcome!")
                        .font(.title)
                        .foregroundColor(.green)

                    Button(action: {
                        viewModel.signOut()
                    }) {
                        Text("Logout")
                            .padding()
                            .background(Color.red)
                            .foregroundColor(.white)
                            .cornerRadius(8)
                    }
                    .padding(.top, 20)
                }
            case is LoginState.SignedOut:
                LoginView(viewModel: viewModel)
            default:
                EmptyView()
            }
        }.alert("Login Error", isPresented: $viewModel.showAlert) {}
    }
}

struct ContentView_Previews: PreviewProvider {
    static var previews: some View {
        ContentView()
    }
}

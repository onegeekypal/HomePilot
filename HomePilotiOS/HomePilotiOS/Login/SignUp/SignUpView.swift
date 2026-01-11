import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct SignUpView: View {
    @StateViewModel var viewModel: SignUpViewModel
    @State var showAlert = false
    @Environment(\.dismiss) private var dismiss
    

    var body: some View {
        VStack {
            switch viewModel.signUpState {
            case is SignUpState.Loading:
                ProgressView("Creating account...")
            case is SignUpState.Success:
                SignUpSuccessView(action: {
                    dismiss()
                })
            default:
                SignUpForm(viewModel: viewModel)
            }
        }
        .onChange(of: viewModel.signUpState) {
            if case is SignUpState.Error = viewModel.signUpState {
                showAlert = true
            }
        }.alert(isPresented: $showAlert) {
            Alert(
                title: Text("Sign Up Error"),
                message: Text("An error occurred while signing up"),
                dismissButton: .default(Text("OK"))
            )
        }
    }
}

#Preview("Valid Data") {
    SignUpView(viewModel: ValidMockSignUpViewModel())
}

#Preview("Invalid Data with Errors") {
    SignUpView(viewModel: InvalidMockSignUpViewModel())
}

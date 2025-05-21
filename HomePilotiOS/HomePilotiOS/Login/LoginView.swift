import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct LoginView: View {
    @StateViewModel var viewModel: LoginViewModel

    @FocusState private var focusedField: FormFocusableField?
    @State var showTitle = false

    var body: some View {
        let validationState = viewModel.loginValidationState
        
        VStack(spacing: 4) {
            Spacer()

            // MARK: Welcome message

            AnimatedTitleView(mainTitle: "Welcome to your", subtitle: "Home Pilot",animationDuration:1 ,delayBetweenTitles: 0.3, spacing: 0)
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(.bottom, 32)

            // MARK: Email field

            FormTextField(
                title: "Email",
                text: $viewModel.email,
                error: validationState.emailError,
                keyboardType: .emailAddress,
                focused: $focusedField,
                thisField: .email,
                nextField: .password
            )

            // MARK: Password field


            FormSecureField(
                title: "Password",
                text: $viewModel.password,
                error: validationState.passwordError,
                focused: $focusedField,
                thisField: .password,
                nextField: nil,
            )

            // MARK: Login Button

            VStack(spacing: 12) {
                Button(action: {
                    viewModel.signIn()
                }) {
                    Text("Login")
                        .padding(10)
                        .frame(maxWidth: .infinity)
                        .background(Color.blue)
                        .foregroundColor(.white)
                        .cornerRadius(8)
                }

                NavigationLink(destination: SignUpView(viewModel: SignUpViewModel())) {
                    Text("Don't have an account? Sign up")
                        .font(.footnote)
                        .foregroundColor(.blue)
                }
            }
            Spacer()
        }
        .padding()
    }
}

// MARK: Preview
#Preview("Valid Data") {
    LoginView(viewModel: ValidMockLoginViewModel())
}

#Preview("Invalid Data with Errors") {
    LoginView(viewModel: InvalidMockLoginViewModel())
}

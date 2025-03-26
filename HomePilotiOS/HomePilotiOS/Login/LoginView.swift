import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct LoginView: View {
    @StateViewModel var viewModel: LoginViewModel

    enum FocusableField: Hashable {
        case email, password
    }

    @FocusState private var focusedField: FocusableField?
    @State var showTitle = false

    var body: some View {
        let signedOutState = viewModel.loginState as? LoginState.SignedOut

        VStack(spacing: 4) {
            Spacer()

            // MARK: Welcome message

            VStack(alignment: .leading) {
                TypingAnimationView(
                    textToType: "Welcome to your",
                    onCompletion: {
                        DispatchQueue.main.asyncAfter(deadline: .now() + 0.5) {
                            showTitle = true
                        }
                    }
                )
                .font(.largeTitle)
                .fontWeight(.light)

                if showTitle {
                    TypingAnimationView(textToType: "Home Pilot")
                        .font(.largeTitle)
                        .fontWeight(.bold)
                        .foregroundStyle(Color.blue)
                }

            }.frame(
                maxWidth: .infinity,
                minHeight: 80,
                maxHeight: 80,
                alignment: .topLeading
            )
            .padding(.bottom, 32)

            // MARK: Email field

            let emailError = signedOutState?.validationState.emailError

            VStack(alignment: .leading, spacing: 0) {
                Text("Email")
                    .font(.subheadline)
                    .foregroundColor(emailError != nil ? Color.red : Color.blue)
                    .padding(.leading, 4)
                    .padding(.bottom, 4)

                TextField("Email", text: $viewModel.email)
                    .onSubmit {
                        focusedField = .password
                    }
                    .padding(8)
                    .background(
                        RoundedRectangle(cornerRadius: 8).fill(.gray).opacity(
                            0.1
                        )
                    )
                    .autocapitalization(.none)
                    .keyboardType(.emailAddress)
                    .overlay(
                        RoundedRectangle(cornerRadius: 4)
                            .stroke(
                                emailError != nil ? Color.red : Color.clear,
                                lineWidth: 2
                            )
                            .opacity(0.5)
                    )

                Text(emailError ?? "")
                    .padding(.leading, 4)
                    .foregroundColor(.red)
                    .font(.caption)
            }

            // MARK: Password field

            let passwordError = signedOutState?.validationState.passwordError

            VStack(alignment: .leading, spacing: 0) {
                Text("Password")
                    .font(.subheadline)
                    .foregroundColor(
                        passwordError != nil ? Color.red : Color.blue
                    )
                    .padding(.leading, 4)
                    .padding(.bottom, 4)

                SecureField("Password", text: $viewModel.password)
                    .onSubmit {
                        viewModel.signIn()
                    }
                    .focused($focusedField, equals: .password)
                    .padding(8)
                    .background(
                        RoundedRectangle(cornerRadius: 8).fill(.gray).opacity(
                            0.1
                        )
                    )
                    .overlay(
                        RoundedRectangle(cornerRadius: 4)
                            .stroke(
                                passwordError != nil ? Color.red : Color.clear,
                                lineWidth: 2
                            )
                            .opacity(0.5)
                    )

                Text(passwordError ?? "")
                    .padding(.leading, 4)
                    .foregroundColor(.red)
                    .font(.caption)
            }

            // MARK: Login Button

            Button(action: {
                viewModel.signIn()

            }) {
                Text("Login")
                    .padding(10)
                    .background(Color.blue)
                    .foregroundColor(.white)
                    .cornerRadius(8)
            }
            Spacer()
        }
        .padding()
    }
}

// MARK: Preview

struct LoginView_Previews: PreviewProvider {
    static var previews: some View {
        ZStack {
            LoginView(viewModel: LoginViewModel())
        }
    }
}

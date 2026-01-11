import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct SignUpForm: View {
    @StateViewModel var viewModel: SignUpViewModel

    @FocusState private var focusedField: FormFocusableField?
    @State var showTitle = false

    var body: some View {

        VStack(spacing: 4) {
            Spacer()

            // MARK: Welcome message

            AnimatedTitleView(mainTitle: "Create your account", subtitle: "with Home Pilot",animationDuration:1 ,delayBetweenTitles: 0.3, spacing: 0)
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(.bottom, 32)

            // MARK: First Name Field
            let validationState = viewModel.signUpValidationState

            HStack (alignment: .top) {
                FormTextField(
                    title: "First Name",
                    text: $viewModel.firstName,
                    error: validationState.firstNameError,
                    keyboardType: .default,
                    focused: $focusedField,
                    thisField: .firstName,
                    nextField: .lastName
                )
                .animation(
                    .easeInOut(duration: 0.6),
                    value: validationState.lastNameError
                )

                // MARK: Last Name Field

                FormTextField(
                    title: "Last Name",
                    text: $viewModel.lastName,
                    error: validationState.lastNameError,
                    keyboardType: .default,
                    focused: $focusedField,
                    thisField: .lastName,
                    nextField: .email
                )
                .animation(
                    .easeInOut(duration: 0.6),
                    value: validationState.firstNameError
                )
            }

            // MARK: Email Field

            FormTextField(
                title: "Email",
                text: $viewModel.email,
                error: validationState.emailError,
                keyboardType: .emailAddress,
                focused: $focusedField,
                thisField: .email,
                nextField: .password
            )

            // MARK: Password Field

            FormTextField(
                title: "Password",
                text: $viewModel.password,
                error: validationState.passwordError,
                focused: $focusedField,
                thisField: .password,
                nextField: .confirmPassword,
                isSecure: true
            )

            // MARK: Confirm Password Field

            FormTextField(
                title: "Confirm Password",
                text: $viewModel.confirmPassword,
                error: validationState.confirmPasswordError,
                focused: $focusedField,
                thisField: .confirmPassword,
                nextField: nil,
                isSecure: true
            )

            // MARK: Sign Up Button

            Button(action: {
                viewModel.signUp()
            }) {
                Text("Sign Up")
                    .padding(10)
                    .background(Asset.appPrimary.swiftUIColor)
                    .foregroundColor(.white)
                    .cornerRadius(8)
            }

            Spacer()
        }
        .padding()
       

    }
}

#Preview("Valid Data") {
    SignUpForm(viewModel: ValidMockSignUpViewModel())
}

#Preview("Invalid Data with Errors") {
    SignUpForm(viewModel: InvalidMockSignUpViewModel())
}


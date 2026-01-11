import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct LoginView: View {
	@StateViewModel var viewModel: LoginViewModel

	@FocusState private var focusedField: FormFocusableField?
	@State var showTitle = false
	@State private var animateIn = false

	var body: some View {
		let validationState = viewModel.loginValidationState

		VStack(spacing: 4) {
			// MARK: Welcome message
//				Image("Home Pilot Horizontal")
//					.resizable()
//					.aspectRatio(contentMode: .fit)
//					.frame(minWidth: 200, maxWidth: 400, minHeight: 100)
//					.padding()
//					.shadow(radius: 1)
//					.opacity(animateIn ? 1 : 0)
//					.offset(y: animateIn ? 0 : -40)
//					.animation(.easeOut(duration: 0.5), value: animateIn)
			Spacer()

			// MARK: Login Form
			VStack(spacing: 8) {
				AnimatedTitleView(mainTitle: "Welcome to Home Pilot", subtitle: "login below",animationDuration:1 ,delayBetweenTitles: 0.3, spacing: 0)
					.frame(maxWidth: .infinity, alignment: .leading)
					.padding(.bottom, 32)

				// MARK: Email field

				VStack {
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

                    FormTextField(
						title: "Password",
						text: $viewModel.password,
                        error: validationState.passwordError,
						focused: $focusedField,
						thisField: .password,
						nextField: nil,
                        isSecure: true
					)
				}

				// MARK: Login Button

				VStack(spacing: 12) {
					Button(action: {
						viewModel.signIn()
					}) {
						Text("Login")
							.padding(10)
							.frame(maxWidth: .infinity)
							.background(
								Asset.appPrimary.swiftUIColor
									.glassSurfaceBackground(
										cornerRadius: 8,
										interactive: false,
										tintColor: Asset.appPrimary.swiftUIColor,
										tintOpacity: 0.9
									)
							)
							.foregroundColor(.white)
							.cornerRadius(8)
					}

					NavigationLink(
						destination: SignUpView(
							viewModel: SignUpViewModel()
						)
					) {
						Text("Don't have an account? Sign up")
							.font(.footnote)
							.foregroundColor(Asset.appPrimary.swiftUIColor)
					}
				}
			}
			.frame(maxWidth: 400)
			.padding(16)
			.opacity(animateIn ? 1 : 0)
			.offset(y: animateIn ? 0 : 40)
			.animation(.easeOut(duration: 0.5), value: animateIn)
			.onAppear { animateIn = true }

			Spacer()
		}

	}
}

// MARK: Preview
#Preview("Valid Data") {
	LoginView(viewModel: ValidMockLoginViewModel())
}

#Preview("Invalid Data with Errors") {
	LoginView(viewModel: InvalidMockLoginViewModel())
}


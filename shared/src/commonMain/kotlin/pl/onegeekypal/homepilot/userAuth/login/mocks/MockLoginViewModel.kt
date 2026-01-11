package pl.onegeekypal.homepilot.userAuth.login.mocks

import kotlinx.coroutines.FlowPreview
import pl.onegeekypal.homepilot.userAuth.login.LoginViewModel
import pl.onegeekypal.homepilot.userAuth.login.state.LoginState
import pl.onegeekypal.homepilot.userAuth.login.state.LoginValidationState


@OptIn(FlowPreview::class)
class ValidMockLoginViewModel : LoginViewModel() {
    init {
        email.value = "valid@example.com"
        password.value = "StrongPassword123"
        loginValidationState.value = LoginValidationState()
        internalLoginState.value = LoginState.SignedOut
    }


    override fun signIn() {
        internalLoginState.value = LoginState.Success
    }

    override fun signOut() {
        internalLoginState.value = LoginState.SignedOut
    }
}

@OptIn(FlowPreview::class)
class InvalidMockLoginViewModel : LoginViewModel() {
    init {
        email.value = "invalid-email"
        password.value = "123"
        loginValidationState.value = LoginValidationState(
            emailError = "Invalid email format",
            passwordError = "Password must be at least 8 characters"
        )
        internalLoginState.value = LoginState.SignedOut
    }

    override fun signIn() {

        internalLoginState.value = LoginState.SignedOut
    }

    override fun signOut() {
        internalLoginState.value = LoginState.SignedOut
    }
}
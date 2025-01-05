package pl.onegeekypal.homepilot.login.State

sealed class LoginState {
    data object Idle : LoginState()
    data object Loading : LoginState()
    data object Success : LoginState()
    data class SignedOut(val validationState: ValidationState) : LoginState()
}
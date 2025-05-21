package pl.onegeekypal.homepilot.userAuth.signUp.state

sealed class SignUpState {
    data object Idle : SignUpState()
    data object Loading : SignUpState()
    data object Success : SignUpState()
    data class Error(val error: String) : SignUpState()
}
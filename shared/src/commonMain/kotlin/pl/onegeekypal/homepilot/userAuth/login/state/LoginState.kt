package pl.onegeekypal.homepilot.userAuth.login.state

sealed class LoginState {
    data object Idle : LoginState()
    data object Loading : LoginState()
    data object Success : LoginState()
    data object SignedOut : LoginState()
}
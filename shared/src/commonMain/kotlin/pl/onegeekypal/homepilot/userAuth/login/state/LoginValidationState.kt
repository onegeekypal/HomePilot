package pl.onegeekypal.homepilot.userAuth.login.state

data class LoginValidationState(
    var emailError: String? = null,
    var passwordError: String? = null,
) {
    fun isValid(): Boolean {
        return emailError == null && passwordError == null
    }
}
package pl.onegeekypal.homepilot.userAuth.signUp.state

data class SignUpValidationState(
    var emailError: String? = null,
    var firstNameError: String? = null,
    var lastNameError: String? = null,
    var passwordError: String? = null,
    var confirmPasswordError: String? = null,
) {
    fun isValid(): Boolean {
        return emailError == null &&
                firstNameError == null &&
                lastNameError == null &&
                passwordError == null &&
                confirmPasswordError == null
    }
}

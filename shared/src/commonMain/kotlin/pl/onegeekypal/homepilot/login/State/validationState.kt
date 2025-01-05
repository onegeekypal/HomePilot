package pl.onegeekypal.homepilot.login.State

data class ValidationState(
    var emailError: String? = null,
    var passwordError: String? = null,
)
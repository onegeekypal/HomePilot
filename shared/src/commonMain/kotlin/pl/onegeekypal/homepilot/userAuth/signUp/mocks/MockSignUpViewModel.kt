package pl.onegeekypal.homepilot.userAuth.signUp.mocks

import pl.onegeekypal.homepilot.userAuth.signUp.SignUpViewModel
import pl.onegeekypal.homepilot.userAuth.signUp.state.SignUpState
import pl.onegeekypal.homepilot.userAuth.signUp.state.SignUpValidationState

class ValidMockSignUpViewModel : SignUpViewModel() {
    init {
        email.value = "valid@example.com"
        firstName.value = "John"
        lastName.value = "Doe"
        password.value = "StrongPass123!"
        confirmPassword.value = "StrongPass123!"
        signUpValidationState.value = SignUpValidationState()
        internalSignUpState.value = SignUpState.Idle
    }

    override fun validate(): Boolean = true

    override fun signUp() {
        internalSignUpState.value = SignUpState.Success
    }
}

class InvalidMockSignUpViewModel : SignUpViewModel() {
    init {
        email.value = "invalid-email"
        firstName.value = "$$$"
        lastName.value = "$$$"
        password.value = "123"
        confirmPassword.value = "456"
        signUpValidationState.value = SignUpValidationState(
            emailError = "Invalid email",
            firstNameError = "Invalid characters",
            lastNameError = "Invalid characters",
            passwordError = "Password too weak",
            confirmPasswordError = "Passwords do not match"
        )
        internalSignUpState.value = SignUpState.Idle
    }

    override fun validate(): Boolean = false

    override fun signUp() {
        internalSignUpState.value = SignUpState.Error("Validation failed")
    }
}
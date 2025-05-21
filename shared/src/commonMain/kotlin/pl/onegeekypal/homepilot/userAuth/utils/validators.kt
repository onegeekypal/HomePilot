package pl.onegeekypal.homepilot.userAuth.utils

fun validatePassword(it: String, allowEmpty: Boolean = false): String? {
    val passwordMessage = it.let {
        if (it.isEmpty()) {
            if (allowEmpty) null else "Password is required"
        } else if (it.length < 8) {
            "Password is too short"
        } else {
            null
        }
    }
    return passwordMessage
}

fun validateSignUpPassword(password: String, allowEmpty: Boolean = false): String? {
    val minPasswordLength = 8
    val maxPasswordLength = 32
    val trimmedPassword = password.trim()

    if (allowEmpty && trimmedPassword.isEmpty()) {
        return null
    }

    return when {
        trimmedPassword.isEmpty() -> "Password cannot be empty"
        trimmedPassword.length < minPasswordLength -> "Password is too short (minimum $minPasswordLength characters required)"
        trimmedPassword.length > maxPasswordLength -> "Password is too long (maximum $maxPasswordLength characters allowed)"
        trimmedPassword.none { it.isUpperCase() } -> "Password needs at least one uppercase letter"
        trimmedPassword.none { it.isLowerCase() } -> "Password needs at least one lowercase letter"
        trimmedPassword.none { it.isDigit() } -> "Password needs at least one digit"
        trimmedPassword.none { !it.isLetterOrDigit() } -> "Password needs at least one special character"
        else -> null
    }
}

fun validateSignUpConfirmPassword(password: String, confirmPassword: String): String? {
    val trimmedPassword = password.trim()
    val trimmedConfirmPassword = confirmPassword.trim()

    return when {
        trimmedConfirmPassword.isEmpty() -> "Confirm password cannot be empty"
        trimmedPassword != trimmedConfirmPassword -> "Passwords do not match"
        else -> null
    }

}

fun validateEmail(email: String, allowEmpty: Boolean = false): String? {
    val emailRegex = "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"
    val maxLength = 100  // Maximum allowed characters for an email address
    val trimmedEmail = email.trim()

    if (allowEmpty && trimmedEmail.isEmpty()) {
        return null
    }

    return trimmedEmail.let {
        when {
            it.isEmpty() -> "Email cannot be empty"
            it.length > maxLength -> "Email must not exceed $maxLength characters"
            !it.matches(emailRegex.toRegex()) -> "Invalid email format"
            else -> null
        }
    }
}

fun validateName(name: String, allowEmpty: Boolean = false): String? {
    val nameRegex = "^[A-Za-z\\s]+$" // Allow only letters and spaces
    val maxSymbols = 50            // Maximum allowed characters

    if (allowEmpty && name.isEmpty()) {
        return null
    }

    return name.let {
        when {
            it.isEmpty() -> "Cannot be empty"
            it.length > maxSymbols -> "Max characters"
            !it.matches(nameRegex.toRegex()) -> "Invalid characters"
            else -> null
        }
    }
}


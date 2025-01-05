package pl.onegeekypal.homepilot.login

import com.rickclephas.kmp.nativecoroutines.NativeCoroutinesState
import com.rickclephas.kmp.observableviewmodel.MutableStateFlow
import com.rickclephas.kmp.observableviewmodel.ViewModel
import com.rickclephas.kmp.observableviewmodel.launch
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import pl.onegeekypal.homepilot.login.State.LoginState
import pl.onegeekypal.homepilot.login.State.ValidationState
import pl.onegeekypal.homepilot.supabaseModule

class LoginViewModel : ViewModel() {
    private val _loginState = MutableStateFlow<LoginState>(viewModelScope, LoginState.Idle)

    @NativeCoroutinesState
    val loginState: StateFlow<LoginState> = _loginState.asStateFlow()

    private val _validationState = MutableStateFlow(viewModelScope, ValidationState())

    @OptIn(FlowPreview::class)
    private val debouncedValidationState: Flow<ValidationState> = _validationState.debounce(500)

    @NativeCoroutinesState
    var email = MutableStateFlow(viewModelScope, "")

    @NativeCoroutinesState
    var password = MutableStateFlow(viewModelScope, "")

    @NativeCoroutinesState
    var showAlert = MutableStateFlow(viewModelScope, false)

    init {
        viewModelScope.launch {
            supabaseModule.auth.sessionStatus.collect {
                when (it) {
                    is SessionStatus.Authenticated -> {
                        _loginState.value = LoginState.Success
                    }

                    is SessionStatus.NotAuthenticated -> {
                        _loginState.value = LoginState.SignedOut(_validationState.value)
                    }

                    is SessionStatus.Initializing -> {
                        _loginState.value = LoginState.Loading
                    }

                    else -> {}
                }
            }
        }
        viewModelScope.launch {
            email.collect {
                val emailMessage = validateEmail(it)
                if (emailMessage != _validationState.value.emailError) {
                    _validationState.value =
                        _validationState.value.copy(emailError = emailMessage)
                }

            }
        }
        viewModelScope.launch {
            password.collect {
                val passwordMessage = validatePassword(it)
                if (passwordMessage != _validationState.value.passwordError) {
                    _validationState.value =
                        _validationState.value.copy(passwordError = passwordMessage)
                }

            }
        }
        viewModelScope.launch {
            debouncedValidationState.collect {
                if (_loginState.value is LoginState.SignedOut) {
                    _loginState.value = LoginState.SignedOut(it)
                }

            }
        }

    }

    private fun validatePassword(it: String): String? {
        val passwordMessage = it.let {
            if (it.isEmpty()) {
                null
            } else if (it.length < 8) {
                "Password is too short"
            } else {
                null
            }
        }
        return passwordMessage
    }

    private fun validateEmail(it: String): String? {
        val emailRegex = "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"

        val emailMessage = it.let {
            if (it.isEmpty()) {
                null
            } else if (!it.matches(emailRegex.toRegex())) {
                "Invalid email format"
            } else {
                null
            }
        }
        return emailMessage
    }


    fun signIn() {
        viewModelScope.launch {
            val emailMessage = validateEmail(email.value)
            val passwordMessage = validatePassword(password.value)

            if (emailMessage != null || passwordMessage != null || email.value.isEmpty() || password.value.isEmpty()) {
                _validationState.value = _validationState.value.copy(
                    emailError = if (email.value.isEmpty()) {
                        "Email is required"
                    } else {
                        emailMessage
                    },
                    passwordError = if (password.value.isEmpty()) {
                        "Password is required"
                    } else {
                        passwordMessage
                    }
                )
                return@launch
            }

            _loginState.value = LoginState.Loading
            try {
                supabaseModule.auth.signInWith(Email) {
                    this.email = this@LoginViewModel.email.value.trim()
                    this.password = this@LoginViewModel.password.value
                }
                email.value = ""
                password.value = ""
            } catch (e: Exception) {
                showAlert.value = true
                password.value = ""
                _loginState.value = LoginState.SignedOut(_validationState.value)
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            supabaseModule.auth.signOut()
        }
    }
}


package pl.onegeekypal.homepilot.userAuth.login

import com.rickclephas.kmp.nativecoroutines.NativeCoroutinesState
import com.rickclephas.kmp.observableviewmodel.MutableStateFlow
import com.rickclephas.kmp.observableviewmodel.ViewModel
import com.rickclephas.kmp.observableviewmodel.launch
import com.rickclephas.kmp.observableviewmodel.stateIn
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.*
import pl.onegeekypal.homepilot.supabaseModule
import pl.onegeekypal.homepilot.userAuth.login.state.LoginState
import pl.onegeekypal.homepilot.userAuth.login.state.LoginValidationState
import pl.onegeekypal.homepilot.userAuth.utils.validateEmail
import pl.onegeekypal.homepilot.userAuth.utils.validatePassword

@FlowPreview
open class LoginViewModel : ViewModel() {
    internal val internalLoginState = MutableStateFlow<LoginState>(viewModelScope, LoginState.Idle)

    @NativeCoroutinesState
    val loginState: StateFlow<LoginState> = internalLoginState.asStateFlow()

    @NativeCoroutinesState
    val loginValidationState: MutableStateFlow<LoginValidationState> =
        MutableStateFlow(viewModelScope, LoginValidationState())

    @NativeCoroutinesState
    var email: MutableStateFlow<String> = MutableStateFlow(viewModelScope, "")

    @NativeCoroutinesState
    var password: MutableStateFlow<String> = MutableStateFlow(viewModelScope, "")

    @NativeCoroutinesState
    var showAlert: MutableStateFlow<Boolean> = MutableStateFlow(viewModelScope, false)

    init {
        viewModelScope.launch {
            supabaseModule.auth.sessionStatus.collect {
                when (it) {
                    is SessionStatus.Authenticated -> {
                        internalLoginState.value = LoginState.Success
                    }

                    is SessionStatus.NotAuthenticated -> {
                        internalLoginState.value = LoginState.SignedOut
                    }

                    is SessionStatus.Initializing -> {
                        internalLoginState.value = LoginState.Loading
                    }

                    else -> {}
                }
            }
        }

        viewModelScope.launch {
            combine(
                email,
                password
            ) { email, password ->
                LoginValidationState(
                    emailError = validateEmail(email, true),
                    passwordError = validatePassword(password, true)
                )
            }
                .debounce(500)
                .stateIn(
                    viewModelScope,
                    SharingStarted.WhileSubscribed(5000),
                    LoginValidationState()
                )
                .collect { validationState ->
                    loginValidationState.value = validationState
                }
        }
    }

    open fun validate(): Boolean {
        val currentValidation = LoginValidationState(
            emailError = validateEmail(email.value, false),
            passwordError = validatePassword(password.value, false)
        )
        loginValidationState.value = currentValidation
        return currentValidation.isValid()
    }

    open fun signIn() {
        // Prevent multiple submission attempts
        if (internalLoginState.value == LoginState.Loading) {
            return
        }

        if (validate()) {
            internalLoginState.value = LoginState.Loading
            viewModelScope.launch {
                try {
                    supabaseModule.auth.signInWith(Email) {
                        this.email = this@LoginViewModel.email.value.trim()
                        this.password = this@LoginViewModel.password.value
                    }
                    resetForm()
                } catch (e: Exception) {
                    showAlert.value = true
                    password.value = ""
                    internalLoginState.value = LoginState.SignedOut

                    // Log error for debugging
                    println("Login error: ${e.message}")
                }
            }
        }
    }

    private fun resetForm() {
        email.value = ""
        password.value = ""
    }

    open fun signOut() {
        viewModelScope.launch {
            supabaseModule.auth.signOut()
        }
    }
}


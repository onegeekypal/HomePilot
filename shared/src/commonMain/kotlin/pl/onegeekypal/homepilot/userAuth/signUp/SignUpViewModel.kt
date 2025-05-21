package pl.onegeekypal.homepilot.userAuth.signUp

import com.rickclephas.kmp.nativecoroutines.NativeCoroutinesState
import com.rickclephas.kmp.observableviewmodel.MutableStateFlow
import com.rickclephas.kmp.observableviewmodel.ViewModel
import com.rickclephas.kmp.observableviewmodel.launch
import com.rickclephas.kmp.observableviewmodel.stateIn
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import pl.onegeekypal.homepilot.supabaseModule
import pl.onegeekypal.homepilot.userAuth.signUp.state.SignUpState
import pl.onegeekypal.homepilot.userAuth.signUp.state.SignUpValidationState
import pl.onegeekypal.homepilot.userAuth.utils.validateEmail
import pl.onegeekypal.homepilot.userAuth.utils.validateName
import pl.onegeekypal.homepilot.userAuth.utils.validateSignUpConfirmPassword
import pl.onegeekypal.homepilot.userAuth.utils.validateSignUpPassword

@OptIn(FlowPreview::class)
open class SignUpViewModel : ViewModel() {
    @NativeCoroutinesState
    var email = MutableStateFlow(viewModelScope, "")

    @NativeCoroutinesState
    var firstName = MutableStateFlow(viewModelScope, "")

    @NativeCoroutinesState
    var lastName = MutableStateFlow(viewModelScope, "")

    @NativeCoroutinesState
    var password = MutableStateFlow(viewModelScope, "")

    @NativeCoroutinesState
    var confirmPassword = MutableStateFlow(viewModelScope, "")


    // TODO: add debounce to validationState
    @NativeCoroutinesState
    val signUpValidationState =
        MutableStateFlow<SignUpValidationState>(viewModelScope, SignUpValidationState())

    internal val _signUpState = MutableStateFlow<SignUpState>(viewModelScope, SignUpState.Idle)

    @NativeCoroutinesState
    val signUpState = _signUpState.asStateFlow()


    init {
        viewModelScope.launch {
            combine(
                email,
                firstName,
                lastName,
                password,
                confirmPassword
            ) { email, firstName, lastName, password, confirmPassword ->
                SignUpValidationState(
                    emailError = validateEmail(email, true),
                    firstNameError = validateName(firstName, true),
                    lastNameError = validateName(lastName, true),
                    passwordError = validateSignUpPassword(password, true),
                )
            }
                .debounce(500)
                .stateIn(
                    viewModelScope,
                    SharingStarted.WhileSubscribed(5000),
                    SignUpValidationState()
                )
                .collect { validationState ->
                    signUpValidationState.value = validationState
                }
        }
    }

    open fun validate(): Boolean {
        val currentValidation = SignUpValidationState(
            emailError = validateEmail(email.value, false),
            firstNameError = validateName(firstName.value, false),
            lastNameError = validateName(lastName.value, false),
            passwordError = validateSignUpPassword(password.value, false),
            confirmPasswordError = validateSignUpConfirmPassword(
                password = password.value,
                confirmPassword = confirmPassword.value
            )
        )
        signUpValidationState.value = currentValidation
        return currentValidation.isValid()
    }


    open fun signUp() {
        if (validate()) {
            _signUpState.value = SignUpState.Loading
            viewModelScope.launch {
                try {
                    supabaseModule.auth.signUpWith(Email) {
                        this.email = this@SignUpViewModel.email.value.trim()
                        this.password = this@SignUpViewModel.password.value
                        this.data = buildJsonObject {
                            put("first_name", this@SignUpViewModel.firstName.value)
                            put("last_name", this@SignUpViewModel.lastName.value)
                        }
                    }
                    _signUpState.value = SignUpState.Success
                } catch (e: Exception) {
                    print(e)
                    _signUpState.value = SignUpState.Error(e.message ?: "Unknown error")
                }

            }
        }
    }
}
package pl.onegeekypal.homepilot.userAuth.signUp

import com.rickclephas.kmp.nativecoroutines.NativeCoroutinesState
import com.rickclephas.kmp.observableviewmodel.MutableStateFlow
import com.rickclephas.kmp.observableviewmodel.ViewModel
import com.rickclephas.kmp.observableviewmodel.launch
import com.rickclephas.kmp.observableviewmodel.stateIn
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.*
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
    var email: MutableStateFlow<String> = MutableStateFlow(viewModelScope, "")

    @NativeCoroutinesState
    var firstName: MutableStateFlow<String> = MutableStateFlow(viewModelScope, "")

    @NativeCoroutinesState
    var lastName: MutableStateFlow<String> = MutableStateFlow(viewModelScope, "")

    @NativeCoroutinesState
    var password: MutableStateFlow<String> = MutableStateFlow(viewModelScope, "")

    @NativeCoroutinesState
    var confirmPassword: MutableStateFlow<String> = MutableStateFlow(viewModelScope, "")


    @NativeCoroutinesState
    val signUpValidationState: MutableStateFlow<SignUpValidationState> =
        MutableStateFlow(viewModelScope, SignUpValidationState())

    internal val internalSignUpState = MutableStateFlow<SignUpState>(viewModelScope, SignUpState.Idle)

    @NativeCoroutinesState
    val signUpState: StateFlow<SignUpState> = internalSignUpState.asStateFlow()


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
            internalSignUpState.value = SignUpState.Loading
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
                    internalSignUpState.value = SignUpState.Success
                } catch (e: Exception) {
                    print(e)
                    internalSignUpState.value = SignUpState.Error(e.message ?: "Unknown error")
                }

            }
        }
    }
}
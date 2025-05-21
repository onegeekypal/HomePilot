package pl.onegeekypal.homepilot.android.login.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import kotlinx.coroutines.FlowPreview
import pl.onegeekypal.homepilot.userAuth.login.LoginViewModel

@FlowPreview
@Composable
fun EmailTextField(viewModel: LoginViewModel) {
    val validationState = viewModel.loginValidationState.collectAsState().value
    val email = viewModel.email.collectAsState()

    val focusManager = LocalFocusManager.current

    OutlinedTextField(
        value = email.value,
        onValueChange = {
            viewModel.email.value = it
        },
        label = { Text("Email") },
        supportingText = {
            if (validationState.emailError != null) {
                Text(
                    text = validationState.emailError!!,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        keyboardActions = KeyboardActions(
            onNext = {
                focusManager.moveFocus(FocusDirection.Down)
            }),
        isError = validationState.emailError != null,
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
    )
}
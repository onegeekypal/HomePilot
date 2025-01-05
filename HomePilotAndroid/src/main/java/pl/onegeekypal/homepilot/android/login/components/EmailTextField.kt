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
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.text.input.ImeAction
import pl.onegeekypal.homepilot.login.LoginViewModel
import pl.onegeekypal.homepilot.login.State.LoginState

@Composable
fun EmailTextField(viewModel: LoginViewModel, focusManager: FocusManager) {
    val loginState = viewModel.loginState.collectAsState()
    val validationState = (loginState.value as? LoginState.SignedOut)?.validationState

    val email = viewModel.email.collectAsState()

    OutlinedTextField(
        value = email.value,
        onValueChange = {
            viewModel.email.value = it
        },
        label = { Text("Email") },
        supportingText = {
            if (validationState?.emailError != null) {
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
        isError = validationState?.emailError != null,
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
    )
}
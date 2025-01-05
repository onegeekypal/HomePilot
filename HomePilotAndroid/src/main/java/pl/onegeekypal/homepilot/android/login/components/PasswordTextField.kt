package pl.onegeekypal.homepilot.android.login.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import pl.onegeekypal.homepilot.login.LoginViewModel
import pl.onegeekypal.homepilot.login.State.LoginState

@Composable
fun PasswordTextField(
    viewModel: LoginViewModel,
    focusManager: FocusManager,
) {
    val password = viewModel.password.collectAsState()

    val loginState = viewModel.loginState.collectAsState()
    val validationState = (loginState.value as? LoginState.SignedOut)?.validationState

    val obscurePassword = remember { mutableStateOf(true) }

    OutlinedTextField(
        value = password.value,
        onValueChange = {
            viewModel.password.value = it
        },
        label = { Text("Password") },
        supportingText = {
            if (validationState?.passwordError != null) {
                Text(
                    text = validationState.passwordError!!,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(
            onDone = {
                focusManager.moveFocus(FocusDirection.Down)
            }),
        isError = validationState?.passwordError != null,
        trailingIcon = {
            if (obscurePassword.value) {
                IconButton(onClick = { obscurePassword.value = false }) {
                    Icon(
                        Icons.Outlined.Visibility,
                        contentDescription = "Show password",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            } else {
                IconButton(onClick = { obscurePassword.value = true }) {
                    Icon(
                        Icons.Outlined.VisibilityOff,
                        contentDescription = "Hide password",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        },
        singleLine = true,
        visualTransformation =
        if (obscurePassword.value) {
            PasswordVisualTransformation()
        } else {
            VisualTransformation.None
        },
        modifier = Modifier
            .fillMaxWidth()
    )
}

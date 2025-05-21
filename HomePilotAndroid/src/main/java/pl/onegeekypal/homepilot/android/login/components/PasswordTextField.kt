package pl.onegeekypal.homepilot.android.login.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import kotlinx.coroutines.FlowPreview
import pl.onegeekypal.homepilot.userAuth.login.LoginViewModel

@FlowPreview
@Composable
fun PasswordTextField(
    viewModel: LoginViewModel,
) {
    val validationState = viewModel.loginValidationState.collectAsState().value
    val obscurePassword = remember { mutableStateOf(true) }
    val password = viewModel.password.collectAsState()

    val focusManager = LocalFocusManager.current

    OutlinedTextField(
        value = password.value,
        onValueChange = {
            viewModel.password.value = it
        },
        label = { Text("Password") },
        supportingText = {
            if (validationState.passwordError != null) {
                Text(
                    text = validationState.passwordError!!,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(
            onDone = {
                focusManager.clearFocus()
            }),
        isError = validationState.passwordError != null,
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
        visualTransformation = if (obscurePassword.value) {
            PasswordVisualTransformation()
        } else {
            VisualTransformation.None
        },
        modifier = Modifier.fillMaxWidth()
    )
}

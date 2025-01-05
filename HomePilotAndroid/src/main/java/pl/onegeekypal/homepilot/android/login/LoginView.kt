package pl.onegeekypal.homepilot.android.login

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import pl.onegeekypal.homepilot.android.MyApplicationTheme
import pl.onegeekypal.homepilot.android.login.components.EmailTextField
import pl.onegeekypal.homepilot.android.login.components.PasswordTextField
import pl.onegeekypal.homepilot.login.LoginViewModel


@Composable
fun LoginView(viewModel: LoginViewModel) {
    val focusManager = LocalFocusManager.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        EmailTextField(viewModel, focusManager)
        Spacer(modifier = Modifier.height(8.dp))
        PasswordTextField(viewModel, focusManager)
        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = {
                viewModel.signIn()
            },
            modifier = Modifier
                .fillMaxWidth()
        ) {
            Text("Sign In")
        }
    }
}

@Preview
@Composable
fun DefaultPreview() {
    MyApplicationTheme {
        LoginView(
            LoginViewModel()
        )
    }
}
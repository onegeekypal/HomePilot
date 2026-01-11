@file:OptIn(FlowPreview::class)

package pl.onegeekypal.homepilot.android.login

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import kotlinx.coroutines.FlowPreview
import pl.onegeekypal.homepilot.android.MyApplicationTheme
import pl.onegeekypal.homepilot.android.login.components.EmailTextField
import pl.onegeekypal.homepilot.android.login.components.PasswordTextField
import pl.onegeekypal.homepilot.userAuth.login.LoginViewModel


@Composable
fun LoginView(
    viewModel: LoginViewModel,
    navController: NavHostController,
) {

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        key("emailField") {
            EmailTextField(viewModel)
        }

        Spacer(modifier = Modifier.height(8.dp))
        key("passwordField") {
            PasswordTextField(viewModel)
        }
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
        TextButton(
            onClick = {
                navController.navigate("signUp") {
                    popUpTo("login")
                }
            },
            modifier = Modifier
                .fillMaxWidth()
        ) {
            Text(
                text = "Don't have an account? Sign up",
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }

}

@Preview
@Composable
fun DefaultPreview() {
    val navController = NavHostController(LocalContext.current)
    MyApplicationTheme {
        LoginView(
            LoginViewModel(),
            navController
        )
    }
}
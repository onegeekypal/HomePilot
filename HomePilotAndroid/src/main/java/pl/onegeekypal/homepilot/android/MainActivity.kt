package pl.onegeekypal.homepilot.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import pl.onegeekypal.homepilot.android.login.LoginView
import pl.onegeekypal.homepilot.login.LoginViewModel
import pl.onegeekypal.homepilot.login.State.LoginState

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val loginViewModel by viewModels<LoginViewModel>()

        setContent {
            MyApplicationTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainContent(loginViewModel)
                }
            }
        }
    }
}

@Composable
fun MainContent(viewModel: LoginViewModel) {
    val loginState by viewModel.loginState.collectAsState()

    when (loginState) {
        is LoginState.Idle -> {}

        is LoginState.Loading -> {
            CircularProgressIndicator(modifier = Modifier.requiredSize(100.dp))
        }

        is LoginState.Success -> {
            Column {
                Text("Success")
                Button(
                    onClick = { viewModel.signOut() },
                    modifier = Modifier
                        .padding(16.dp)
                ) {
                    Text("Sign Out")
                }
            }
        }

        is LoginState.SignedOut -> {
            LoginView(
                viewModel = viewModel
            )
        }

    }
    CustomDialog(
        showDialog = viewModel.showAlert.collectAsState().value,
        onDismiss = {
            viewModel.showAlert.value = false
        },
        dismissText = "OK",
        title = "Login Error",
        content = "Something went wrong"
    )
}


@Preview
@Composable
fun DefaultPreview() {
    MyApplicationTheme {
        MainContent(LoginViewModel())
    }
}

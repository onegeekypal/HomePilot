package pl.onegeekypal.homepilot.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.FlowPreview
import pl.onegeekypal.homepilot.android.SignUp.SignUpView
import pl.onegeekypal.homepilot.android.login.LoginView
import pl.onegeekypal.homepilot.userAuth.login.LoginViewModel
import pl.onegeekypal.homepilot.userAuth.login.state.LoginState

@FlowPreview
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val loginViewModel by viewModels<LoginViewModel>()

        setContent {
            MyApplicationTheme {
                val navController = rememberNavController()
                val loginState by loginViewModel.loginState.collectAsState()

                LaunchedEffect(loginState) {
                    when (loginState) {
                        is LoginState.Success -> {
                            navController.navigate("home") {
                                popUpTo(0) { inclusive = true }
                                launchSingleTop = true
                            }
                        }

                        is LoginState.SignedOut -> {
                            navController.navigate("login") {
                                popUpTo(0) { inclusive = true }
                                launchSingleTop = true
                            }
                        }

                        else -> {}
                    }
                }
                Scaffold(
                ) { innerPaddingValues ->
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPaddingValues)
                        ) {
                            AppNavigation(navController, loginViewModel)
                        }

                    }
                }

            }
        }
    }
}

@FlowPreview
@Composable
fun AppNavigation(navController: NavHostController, viewModel: LoginViewModel) {
    NavHost(navController, startDestination = "login") {
        composable("login") { LoginView(viewModel, navController) }
        composable("home") { HomePage(viewModel) }
        composable("signup") { SignUpView(viewModel) }
    }
}

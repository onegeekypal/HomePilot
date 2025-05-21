package pl.onegeekypal.homepilot.android.SignUp

import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.rememberNavController
import pl.onegeekypal.homepilot.userAuth.login.LoginViewModel
import pl.onegeekypal.homepilot.userAuth.signUp.SignUpViewModel
import pl.onegeekypal.homepilot.userAuth.signUp.state.SignUpState


@Composable
fun SignUpView(loginViewModel: LoginViewModel, signUpViewModel: SignUpViewModel = viewModel()) {
    val signUpState by signUpViewModel.signUpState.collectAsState()

    when (signUpState) {
        is SignUpState.Success ->
            Text("Sign Up Success")

        is SignUpState.Loading -> CircularProgressIndicator()

        else -> {
            SignUpForm(signUpViewModel)
        }
    }


}

@Preview
@Composable
fun SignUpViewPreview() {
    SignUpView(LoginViewModel())
}
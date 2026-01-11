package pl.onegeekypal.homepilot.android.signUp

import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.viewmodel.compose.viewModel
import pl.onegeekypal.homepilot.userAuth.signUp.SignUpViewModel
import pl.onegeekypal.homepilot.userAuth.signUp.mocks.InvalidMockSignUpViewModel
import pl.onegeekypal.homepilot.userAuth.signUp.state.SignUpState


@Composable
fun SignUpView(signUpViewModel: SignUpViewModel = viewModel()) {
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
    SignUpView(signUpViewModel = InvalidMockSignUpViewModel())
}
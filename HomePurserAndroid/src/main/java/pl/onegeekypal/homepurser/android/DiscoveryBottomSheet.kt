package pl.onegeekypal.homepurser.android

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import pl.onegeekypal.homepurser.auth.AuthViewModel
import pl.onegeekypal.homepurser.discovery.DiscoveryViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoveryBottomSheet(
    discoveryViewModel: DiscoveryViewModel,
    appViewModel: AuthViewModel,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    ModalBottomSheet(
        onDismissRequest = {
            scope.launch {
                appViewModel.cancelAuthorization()
                onDismiss()
            }
        },
        shape = Radius.xlShape,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        DiscoverySheetContent(discoveryViewModel, appViewModel, onAuthenticated = onDismiss)
    }
}

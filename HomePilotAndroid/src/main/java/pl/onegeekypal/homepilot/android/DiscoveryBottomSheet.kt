package pl.onegeekypal.homepilot.android

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import pl.onegeekypal.homepilot.auth.AuthViewModel
import pl.onegeekypal.homepilot.discovery.DiscoveryViewModel

/**
 * A bottom sheet that wraps the full discovery + OAuth flow.
 * On successful authentication it calls [AuthViewModel.configure] and dismisses itself.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoveryBottomSheet(
    discoveryViewModel: DiscoveryViewModel,
    appViewModel: AuthViewModel,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var oauthUrl by remember { mutableStateOf<String?>(null) }

    // ── OAuth WebView inner sheet ──────────────────────────────────────────
    if (oauthUrl != null) {
        ModalBottomSheet(
            onDismissRequest = {
                discoveryViewModel.cancelOAuth()
                oauthUrl = null
            },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            HAOAuthWebView(
                url = oauthUrl!!,
                redirectUrl = discoveryViewModel.oAuthRedirectUri,
                onCode = { code, state ->
                    discoveryViewModel.onOAuthCodeReceived(code, state)
                    oauthUrl = null
                },
                onDismiss = {
                    discoveryViewModel.cancelOAuth()
                    oauthUrl = null
                },
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.92f),
            )
        }
    }

    // ── Discovery main sheet ───────────────────────────────────────────────
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        DiscoverySheetContent(
            discoveryViewModel = discoveryViewModel,
            appViewModel = appViewModel,
            onOAuthStarted = { url -> oauthUrl = url },
            onAuthenticated = onDismiss,
        )
    }
}

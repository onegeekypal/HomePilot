package pl.onegeekypal.homepilot.android

import androidx.compose.runtime.Composable
import pl.onegeekypal.homepilot.auth.AuthViewModel
import pl.onegeekypal.homepilot.discovery.DiscoveryViewModel

@Composable
fun ServersView(
    discoveryViewModel: DiscoveryViewModel,
    appViewModel: AuthViewModel,
) {
    DiscoverySheetContent(discoveryViewModel, appViewModel, onAuthenticated = {})
}

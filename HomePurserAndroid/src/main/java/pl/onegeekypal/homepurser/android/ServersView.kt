package pl.onegeekypal.homepurser.android

import androidx.compose.runtime.Composable
import pl.onegeekypal.homepurser.auth.AuthViewModel
import pl.onegeekypal.homepurser.discovery.DiscoveryViewModel

@Composable
fun ServersView(
    discoveryViewModel: DiscoveryViewModel,
    appViewModel: AuthViewModel,
) {
    DiscoverySheetContent(discoveryViewModel, appViewModel, onAuthenticated = {})
}

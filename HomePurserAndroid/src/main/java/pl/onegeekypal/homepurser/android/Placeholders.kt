package pl.onegeekypal.homepurser.android

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.HideSource
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Textsms
import androidx.compose.runtime.Composable
import pl.onegeekypal.homepurser.android.components.EmptyStateView

@Composable
fun MessagesPlaceholder() {
    EmptyStateView(
        icon = Icons.Default.Textsms,
        title = "Messages",
        message = "Messages coming soon",
    )
}

@Composable
fun ProfilePlaceholder() {
    EmptyStateView(
        icon = Icons.Default.Person,
        title = "Profile",
        message = "Profile coming soon",
    )
}

/** Full-screen placeholder shown on any tab when Home Assistant has not been configured yet. */
@Composable
fun NotConfiguredContent() {
    EmptyStateView(
        icon = Icons.Default.HideSource,
        title = "Home Assistant not configured",
        message = "Set up the integration from the Profile tab to get started.",
    )
}

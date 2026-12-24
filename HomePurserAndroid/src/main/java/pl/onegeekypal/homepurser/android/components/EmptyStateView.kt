package pl.onegeekypal.homepurser.android.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import pl.onegeekypal.homepurser.android.HomePurserType
import pl.onegeekypal.homepurser.android.Space

/** Where an [EmptyStateView] sits. Same names on iOS (`EmptyStateView.Size`). */
enum class EmptyStateSize {
    /** Fills the screen or page: large icon, title role. */
    Screen,

    /** Inside a list section: smaller icon and footnote message. */
    Section,
}

/**
 * A centred placeholder for an empty list or page, or a load that failed. [errorText] turns it
 * into the error state: the reason in attention text under the message. [action] is usually an
 * [HPButton]. Same name, slots and sizes as iOS `EmptyStateView`.
 */
@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String? = null,
    message: String? = null,
    errorText: String? = null,
    size: EmptyStateSize = EmptyStateSize.Screen,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    val screen = size == EmptyStateSize.Screen
    Column(
        modifier
            .then(if (screen) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
            .padding(vertical = if (screen) Space.x24 + Space.x24 else Space.x24, horizontal = Space.x24),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space.x8, Alignment.CenterVertically),
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(if (screen) 56.dp else 40.dp),
        )
        if (title != null) {
            Text(
                title,
                style = HomePurserType.title,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
        }
        if (message != null) {
            Text(
                message,
                style = if (screen) HomePurserType.callout else HomePurserType.footnote,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        if (errorText != null) {
            Text(
                errorText,
                style = HomePurserType.footnote,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
            )
        }
        if (action != null) action()
    }
}

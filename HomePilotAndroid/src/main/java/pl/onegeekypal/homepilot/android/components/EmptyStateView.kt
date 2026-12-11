package pl.onegeekypal.homepilot.android.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import pl.onegeekypal.homepilot.android.HomePilotTheme
import pl.onegeekypal.homepilot.android.HomePilotType
import pl.onegeekypal.homepilot.android.Space

/**
 * The inventory's empty and error state (DESIGN.md), the twin of iOS `EmptyStateView`: an icon,
 * a title, an optional message, an optional error line in attention text and an optional action.
 * It fills the space it is given and centres its content.
 */
@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    message: String? = null,
    errorText: String? = null,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    val colors = HomePilotTheme.colors
    // The icon follows the font scale, like iOS's @ScaledMetric.
    val iconSize = 56.dp * LocalDensity.current.fontScale
    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = Space.x24),
        verticalArrangement = Arrangement.spacedBy(Space.x16, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.textSecondary,
            modifier = Modifier.size(iconSize),
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(Space.x8),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = title,
                style = HomePilotType.title,
                color = colors.text,
                textAlign = TextAlign.Center,
            )
            message?.let {
                Text(
                    text = it,
                    style = HomePilotType.callout,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                )
            }
            errorText?.let {
                Text(
                    text = it,
                    style = HomePilotType.footnote,
                    color = colors.attentionText,
                    textAlign = TextAlign.Center,
                )
            }
        }
        action?.invoke()
    }
}

package pl.onegeekypal.homepilot.android.components

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp

/**
 * A one-tap capsule action, used for scenes. It shows progress while pending and an attention
 * icon after a failure, with the reason as its state description.
 */
@Composable
fun ScenePill(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Default.AutoAwesome,
    isPending: Boolean = false,
    errorText: String? = null,
    enabled: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    AssistChip(
        onClick = onClick,
        enabled = enabled,
        shape = ComponentShapes.pill,
        label = { Text(title, maxLines = 1) },
        leadingIcon = {
            if (isPending) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
            } else {
                Icon(
                    if (errorText == null) icon else Icons.Default.ErrorOutline,
                    contentDescription = null,
                    tint = if (errorText == null) colors.primary else colors.error,
                )
            }
        },
        modifier =
            modifier.heightIn(min = ComponentSpace.minTarget).semantics {
                stateDescription =
                    when {
                        isPending -> "Starting"
                        errorText != null -> "Failed: $errorText"
                        else -> ""
                    }
            },
    )
}

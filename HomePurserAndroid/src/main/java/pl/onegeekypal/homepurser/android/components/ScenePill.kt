package pl.onegeekypal.homepurser.android.components

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import pl.onegeekypal.homepurser.android.HomePurserTheme
import pl.onegeekypal.homepurser.android.HomePurserType
import pl.onegeekypal.homepurser.android.Radius
import pl.onegeekypal.homepurser.android.Space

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
    val colors = HomePurserTheme.colors
    AssistChip(
        onClick = onClick,
        enabled = enabled,
        shape = Radius.pill,
        colors =
            AssistChipDefaults.assistChipColors(
                containerColor = colors.card,
                labelColor = colors.text,
                leadingIconContentColor = if (errorText == null) colors.accent else colors.attentionText,
            ),
        label = { Text(title, style = HomePurserType.label, modifier = Modifier.padding(vertical = Space.x4)) },
        leadingIcon = {
            if (isPending) {
                CircularProgressIndicator(
                    Modifier.size(16.dp).clearAndSetSemantics {},
                    color = colors.accent,
                    strokeWidth = 2.dp,
                )
            } else {
                Icon(
                    if (errorText == null) icon else Icons.Default.ErrorOutline,
                    contentDescription = null,
                )
            }
        },
        modifier =
            modifier.heightIn(min = 48.dp).semantics {
                when {
                    isPending -> stateDescription = "Starting"
                    errorText != null -> stateDescription = "Failed: $errorText"
                }
            },
    )
}

package pl.onegeekypal.homepilot.android.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** How serious an [AttentionItem] is. Same names on iOS. */
enum class AttentionSeverity {
    /** Smoke, gas, a leak, an unlocked door: attention red. */
    Safety,

    /** A low battery, offline, presence: a quiet card with icon and text, no colour. */
    Notice,
}

/** One line in an [AttentionBanner]. */
data class AttentionItem(
    val id: String,
    val icon: ImageVector,
    val title: String,
    val message: String,
    val severity: AttentionSeverity,
)

/**
 * A stacked list of things that need action, shown only while there are any. Any safety item
 * turns the whole banner attention red; notices alone stay on a quiet card (DESIGN.md, Red).
 */
@Composable
fun AttentionBanner(
    items: List<AttentionItem>,
    modifier: Modifier = Modifier,
) {
    val hasSafety = items.any { it.severity == AttentionSeverity.Safety }
    val colors = MaterialTheme.colorScheme
    val text = if (hasSafety) colors.onErrorContainer else colors.onSurface
    Column(
        modifier
            .fillMaxWidth()
            .clip(ComponentShapes.lg)
            .background(if (hasSafety) colors.errorContainer else colors.surface)
            .border(
                1.dp,
                if (hasSafety) colors.error.copy(alpha = 0.35f) else colors.outlineVariant,
                ComponentShapes.lg,
            ),
    ) {
        items.forEachIndexed { index, item ->
            if (index > 0) HorizontalDivider(Modifier.padding(start = 56.dp))
            val isSafety = item.severity == AttentionSeverity.Safety
            Row(
                Modifier
                    .padding(horizontal = ComponentSpace.x12, vertical = 10.dp)
                    .semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(if (isSafety) colors.error else text.copy(alpha = 0.08f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        item.icon,
                        contentDescription = null,
                        tint = if (isSafety) colors.onError else text,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(Modifier.size(ComponentSpace.x12))
                Column {
                    Text(
                        item.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = text,
                    )
                    Text(
                        item.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (hasSafety) text else colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

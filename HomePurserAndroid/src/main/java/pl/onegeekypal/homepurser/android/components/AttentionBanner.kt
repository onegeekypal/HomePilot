package pl.onegeekypal.homepurser.android.components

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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import pl.onegeekypal.homepurser.android.HomePurserTheme
import pl.onegeekypal.homepurser.android.HomePurserType
import pl.onegeekypal.homepurser.android.Radius
import pl.onegeekypal.homepurser.android.Space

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
    if (items.isEmpty()) return

    val discSize = 32.dp
    val hasSafety = items.any { it.severity == AttentionSeverity.Safety }
    val colors = HomePurserTheme.colors
    val text = if (hasSafety) colors.attention.ink else colors.text
    Column(
        modifier
            .fillMaxWidth()
            .clip(Radius.lgShape)
            .background(if (hasSafety) colors.attention.fill else colors.card)
            .border(
                1.dp,
                if (hasSafety) colors.attention.glyph.copy(alpha = 0.35f) else colors.outline,
                Radius.lgShape,
            ),
    ) {
        items.forEachIndexed { index, item ->
            if (index > 0) HorizontalDivider(Modifier.padding(start = discSize + Space.x24))
            val isSafety = item.severity == AttentionSeverity.Safety
            Row(
                Modifier
                    .padding(horizontal = Space.x12, vertical = Space.x12)
                    .semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(discSize)
                        .clip(CircleShape)
                        .background(if (isSafety) colors.attention.glyph else text.copy(alpha = 0.08f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        item.icon,
                        contentDescription = null,
                        tint = if (isSafety) colors.onGlyph else text,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(Modifier.size(Space.x12))
                Column {
                    Text(
                        item.title,
                        style = HomePurserType.label,
                        color = text,
                    )
                    Text(
                        item.message,
                        style = HomePurserType.footnote,
                        color = if (hasSafety) text else colors.textSecondary,
                    )
                }
            }
        }
    }
}

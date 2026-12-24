package pl.onegeekypal.homepurser.android.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import pl.onegeekypal.homepurser.android.HomePurserTheme
import pl.onegeekypal.homepurser.android.HomePurserType
import pl.onegeekypal.homepurser.android.Radius
import pl.onegeekypal.homepurser.android.Space

/**
 * A capsule with a glyph disc, a caption and a value: "Lights · 2 on". Tapping it opens what it
 * summarises. [filled] marks an active state: the disc takes the solid role glyph colour.
 */
@Composable
fun StatusChip(
    icon: ImageVector,
    title: String,
    value: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
) {
    Row(
        modifier
            .clip(Radius.pill)
            .background(MaterialTheme.colorScheme.surface)
            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, Radius.pill)
            .clickable(onClickLabel = "Open $title", role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(start = Space.x8, end = Space.x16, top = Space.x4, bottom = Space.x4)
            .semantics(mergeDescendants = true) { contentDescription = "$title, $value" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(if (filled) tint else tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (filled) HomePurserTheme.colors.onGlyph else tint,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.size(Space.x8))
        Column(Modifier.clearAndSetSemantics {}) {
            Text(
                title,
                style = HomePurserType.caption,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                value,
                style = HomePurserType.label.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

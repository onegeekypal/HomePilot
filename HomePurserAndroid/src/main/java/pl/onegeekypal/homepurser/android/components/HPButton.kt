package pl.onegeekypal.homepurser.android.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import pl.onegeekypal.homepurser.android.HomePurserTheme
import pl.onegeekypal.homepurser.android.HomePurserType
import pl.onegeekypal.homepurser.android.Radius
import pl.onegeekypal.homepurser.android.Space

/** DESIGN.md button variants. Same names on iOS (`HPButtonVariant`). */
enum class HPButtonVariant {
    /** The one main action on a surface: accent fill. */
    Primary,

    /** Alternatives next to a primary action: outlined. */
    Secondary,

    /** Actions on glass or a coloured surface: tonal fill (native glass on iOS). */
    Tonal,

    /** Deletes, resets and removals: attention red. Confirm before acting. */
    Destructive,
}

/** A pill-shaped button in one of the DESIGN.md variants, at least 48 dp tall. */
@Composable
fun HPButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: HPButtonVariant = HPButtonVariant.Primary,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    expands: Boolean = false,
) {
    val sized =
        modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .then(if (expands) Modifier.fillMaxWidth() else Modifier)
    val content: @Composable () -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(Space.x8))
            }
            Text(text, style = HomePurserType.label, textAlign = TextAlign.Center)
        }
    }
    when (variant) {
        HPButtonVariant.Primary ->
            Button(onClick, sized, enabled, shape = Radius.pill) { content() }
        HPButtonVariant.Secondary ->
            OutlinedButton(onClick, sized, enabled, shape = Radius.pill) { content() }
        HPButtonVariant.Tonal ->
            FilledTonalButton(onClick, sized, enabled, shape = Radius.pill) { content() }
        HPButtonVariant.Destructive ->
            Button(
                onClick,
                sized,
                enabled,
                shape = Radius.pill,
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = HomePurserTheme.colors.attention.fill,
                        contentColor = HomePurserTheme.colors.attention.ink,
                    ),
            ) { content() }
    }
}

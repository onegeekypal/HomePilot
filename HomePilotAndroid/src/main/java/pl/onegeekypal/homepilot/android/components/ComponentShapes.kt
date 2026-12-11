package pl.onegeekypal.homepilot.android.components

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/**
 * DESIGN.md radius and spacing scale for the shared components. Colours and type come from
 * MaterialTheme, so the components follow the Android theme tokens (HP-33) without owning them.
 * When the theme exposes these radii, this file goes away.
 */
internal object ComponentShapes {
    val sm = RoundedCornerShape(8.dp)
    val md = RoundedCornerShape(12.dp)
    val lg = RoundedCornerShape(18.dp)
    val xl = RoundedCornerShape(24.dp)
    val pill = RoundedCornerShape(percent = 50)
}

internal object ComponentSpace {
    val x4 = 4.dp
    val x8 = 8.dp
    val x12 = 12.dp
    val x16 = 16.dp
    val x24 = 24.dp

    /** Minimum touch target height for chips, pills, buttons and rows. */
    val minTarget = 48.dp
}

package pl.onegeekypal.homepurser.android

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** DESIGN.md spacing steps, named by value. The dashboard grid keeps its own units. */
object Space {
    val x4: Dp = 4.dp
    val x8: Dp = 8.dp
    val x12: Dp = 12.dp
    val x16: Dp = 16.dp
    val x24: Dp = 24.dp
}

/**
 * DESIGN.md corner radii. Tiles and room cards use [lg], sheets [xl], chips and buttons [pill].
 * Material components get them through `MaterialTheme.shapes` (see [homePurserShapes]).
 */
object Radius {
    val sm: Dp = 8.dp
    val md: Dp = 12.dp
    val lg: Dp = 18.dp
    val xl: Dp = 24.dp

    val smShape = RoundedCornerShape(sm)
    val mdShape = RoundedCornerShape(md)
    val lgShape = RoundedCornerShape(lg)
    val xlShape = RoundedCornerShape(xl)
    val pill = RoundedCornerShape(percent = 50)
}

/** Material shape slots on the radius scale. */
internal val homePurserShapes =
    Shapes(
        extraSmall = Radius.smShape,
        small = Radius.smShape,
        medium = Radius.mdShape,
        large = Radius.lgShape,
        extraLarge = Radius.xlShape,
    )

/**
 * The full Material 3 type scale on the system font. Body text stays 16 sp, as before, so the
 * screens keep their reading size; everything else is the Material default.
 */
internal val homePurserTypography =
    Typography().let { base ->
        base.copy(bodyMedium = base.bodyLarge)
    }

/**
 * DESIGN.md type roles, the same names as iOS (`Font.hpBody` and so on), on Material text
 * styles so they follow the font scale. Read them as `HomePurserType.body`.
 */
object HomePurserType {
    val largeTitle: TextStyle
        @Composable @ReadOnlyComposable
        get() = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold)

    val title: TextStyle
        @Composable @ReadOnlyComposable
        get() = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)

    val headline: TextStyle
        @Composable @ReadOnlyComposable
        get() = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)

    val body: TextStyle
        @Composable @ReadOnlyComposable
        get() = MaterialTheme.typography.bodyLarge

    val callout: TextStyle
        @Composable @ReadOnlyComposable
        get() = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, lineHeight = 20.sp)

    val label: TextStyle
        @Composable @ReadOnlyComposable
        get() = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)

    val footnote: TextStyle
        @Composable @ReadOnlyComposable
        get() = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp)

    val caption: TextStyle
        @Composable @ReadOnlyComposable
        get() = MaterialTheme.typography.labelMedium

    val caption2: TextStyle
        @Composable @ReadOnlyComposable
        get() = MaterialTheme.typography.labelSmall

    /** Readings (thermostats, sensors): tabular figures so digits don't shift. */
    val numeric: TextStyle
        @Composable @ReadOnlyComposable
        get() =
            MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            )
}

package pl.onegeekypal.homepilot.android

import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// ── Utility ────────────────────────────────────────────────────────────────────

internal fun Modifier.startAccentBorder(
    width: Dp,
    color: Color,
): Modifier =
    this
        .drawBehind {
            drawRect(
                color = color,
                size =
                    androidx.compose.ui.geometry
                        .Size(width.toPx(), size.height),
            )
        }.padding(start = width)

// Extension to add border on specific sides
internal fun Modifier.border(
    start: Dp = 0.dp,
    end: Dp = 0.dp,
    top: Dp = 0.dp,
    bottom: Dp = 0.dp,
    color: Color,
): Modifier =
    this.drawBehind {
        if (start > 0.dp) {
            drawRect(
                color = color,
                size =
                    androidx.compose.ui.geometry
                        .Size(start.toPx(), size.height),
            )
        }
        if (end >
            0.dp
        ) {
            drawRect(
                color = color,
                topLeft =
                    androidx.compose.ui.geometry
                        .Offset(size.width - end.toPx(), 0f),
                size =
                    androidx.compose.ui.geometry
                        .Size(end.toPx(), size.height),
            )
        }
        if (top > 0.dp) {
            drawRect(
                color = color,
                size =
                    androidx.compose.ui.geometry
                        .Size(size.width, top.toPx()),
            )
        }
        if (bottom >
            0.dp
        ) {
            drawRect(
                color = color,
                topLeft =
                    androidx.compose.ui.geometry
                        .Offset(0f, size.height - bottom.toPx()),
                size =
                    androidx.compose.ui.geometry
                        .Size(size.width, bottom.toPx()),
            )
        }
    }

internal fun parseHexColor(hex: String): Color =
    try {
        val cleaned = hex.trimStart('#')
        val value = cleaned.toLong(16)
        if (cleaned.length == 6) Color(color = (0xFF000000L or value).toInt()) else Color(color = value.toInt())
    } catch (_: Exception) {
        Color(0xFF4A90D9)
    }

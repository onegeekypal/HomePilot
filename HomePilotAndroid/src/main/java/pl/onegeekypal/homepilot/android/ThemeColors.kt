package pl.onegeekypal.homepilot.android

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import pl.onegeekypal.homepilot.dashboard.DashboardCard
import pl.onegeekypal.homepilot.dashboard.RoomAccent
import pl.onegeekypal.homepilot.dashboard.ToneRole
import pl.onegeekypal.homepilot.dashboard.tone

/**
 * DESIGN.md colour tokens. This file and [MyApplicationTheme] are the only places that hold
 * colour values; screens read [HomePilotTheme.colors] or `MaterialTheme.colorScheme`.
 */

/** One colour role from DESIGN.md: a filled surface, its glyph disc and the text on that fill. */
@Immutable
data class RoleColors(
    val fill: Color,
    val glyph: Color,
    val ink: Color,
)

/** Every HomePilot colour token for one appearance (light or dark, normal or increased contrast). */
@Immutable
data class HomePilotColors(
    val isDark: Boolean,
    val primary: RoleColors,
    val lights: RoleColors,
    val heating: RoleColors,
    val secure: RoleColors,
    val attention: RoleColors,
    val roomSage: RoleColors,
    val roomTerracotta: RoleColors,
    val roomTeal: RoleColors,
    val roomPlum: RoleColors,
    val roomGraphite: RoleColors,
    /** The page behind everything. */
    val canvas: Color,
    /** Quiet cards, tiles and sheets. */
    val card: Color,
    val text: Color,
    /** Secondary text, only on canvas and card. */
    val textSecondary: Color,
    val accent: Color,
    val onAccent: Color,
    /** Red text on canvas or card. */
    val attentionText: Color,
    /** A level bar's fill on a filled surface. */
    val levelFill: Color,
) {
    /** Icons and short labels on a solid glyph disc. */
    val onGlyph: Color get() = Color.White

    /** Hairline around quiet cards and between rows. */
    val outline: Color get() = textSecondary.copy(alpha = 0.18f)

    /** Drop shadow under floating edit badges. */
    val shadow: Color get() = Color.Black.copy(alpha = 0.2f)

    /** A quiet surface: card fill, secondary-text glyph, text ink. */
    val neutral: RoleColors get() = RoleColors(fill = card, glyph = textSecondary, ink = text)

    fun role(role: ToneRole): RoleColors =
        when (role) {
            ToneRole.Primary -> primary
            ToneRole.Lights -> lights
            ToneRole.Heating -> heating
            ToneRole.Secure -> secure
            ToneRole.Attention -> attention
            ToneRole.Neutral -> neutral
        }

    /** A room card's colour. A room with no chosen colour uses the amber of its lights. */
    fun room(accent: RoomAccent?): RoleColors =
        when (accent) {
            null, RoomAccent.Amber -> lights
            RoomAccent.Blue -> primary
            RoomAccent.Sage -> roomSage
            RoomAccent.Terracotta -> roomTerracotta
            RoomAccent.Teal -> roomTeal
            RoomAccent.Plum -> roomPlum
            RoomAccent.Graphite -> roomGraphite
        }
}

private fun role(
    fill: Long,
    glyph: Long,
    ink: Long,
) = RoleColors(Color(fill), Color(glyph), Color(ink))

private const val WHITE = 0xFFFFFFFF

internal val LightTokens =
    HomePilotColors(
        isDark = false,
        primary = role(0xFFDCEBFF, 0xFF0062D6, 0xFF0B1F3A),
        lights = role(0xFFFFEDB8, 0xFFA86E00, 0xFF2E2100),
        heating = role(0xFFFFE0CE, 0xFFC74E16, 0xFF3A1404),
        secure = role(0xFFD3EFDD, 0xFF1B7F45, 0xFF06301A),
        attention = role(0xFFFFD8D6, 0xFFC62828, 0xFF3E0808),
        roomSage = role(0xFFDDEBDD, 0xFF4F7A58, 0xFF14260F),
        roomTerracotta = role(0xFFF8DDD4, 0xFFA8503A, 0xFF33110A),
        roomTeal = role(0xFFD2ECEA, 0xFF22756F, 0xFF06292A),
        roomPlum = role(0xFFEEDFF0, 0xFF8C608F, 0xFF2A1230),
        roomGraphite = role(0xFFE2E4E8, 0xFF5F6672, 0xFF14171C),
        canvas = Color(0xFFF2F4F7),
        card = Color(0xFFFFFFFF),
        text = Color(0xFF14171C),
        textSecondary = Color(0xFF5B6472),
        accent = Color(0xFF0062D6),
        onAccent = Color(0xFFFFFFFF),
        attentionText = Color(0xFFC62828),
        levelFill = Color.White.copy(alpha = 0.9f),
    )

internal val DarkTokens =
    HomePilotColors(
        isDark = true,
        primary = role(0xFF17345F, 0xFF2F7FE6, WHITE),
        lights = role(0xFF4A3A0C, 0xFFB98200, WHITE),
        heating = role(0xFF552813, 0xFFD95F24, WHITE),
        secure = role(0xFF17402A, 0xFF279A58, WHITE),
        attention = role(0xFF5C1D20, 0xFFD93D42, WHITE),
        roomSage = role(0xFF25382A, 0xFF5E9169, WHITE),
        roomTerracotta = role(0xFF4D271E, 0xFFC2664E, WHITE),
        roomTeal = role(0xFF13403E, 0xFF2E948D, WHITE),
        roomPlum = role(0xFF3F2742, 0xFFA474A8, WHITE),
        roomGraphite = role(0xFF2F333B, 0xFF7D8593, WHITE),
        canvas = Color(0xFF0F1115),
        card = Color(0xFF1B1E24),
        text = Color(0xFFECEEF2),
        textSecondary = Color(0xFF9AA3B2),
        accent = Color(0xFF6FB1FF),
        onAccent = Color(0xFF00315C),
        attentionText = Color(0xFFFF8A85),
        levelFill = Color.White.copy(alpha = 0.28f),
    )

/** DESIGN.md "Increased contrast": light glyphs and inks deepen; fills stay. */
internal val LightHighContrastTokens =
    LightTokens.copy(
        primary = LightTokens.primary.copy(glyph = Color(0xFF0054B8), ink = Color(0xFF06101D)),
        lights = LightTokens.lights.copy(glyph = Color(0xFF7B5000), ink = Color(0xFF171000)),
        heating = LightTokens.heating.copy(glyph = Color(0xFF973B11), ink = Color(0xFF1D0A02)),
        secure = LightTokens.secure.copy(glyph = Color(0xFF166637), ink = Color(0xFF03180D)),
        attention = LightTokens.attention.copy(glyph = Color(0xFFAA2222), ink = Color(0xFF1F0404)),
        roomSage = LightTokens.roomSage.copy(glyph = Color(0xFF3E6046), ink = Color(0xFF0A1308)),
        roomTerracotta = LightTokens.roomTerracotta.copy(glyph = Color(0xFF8D4331), ink = Color(0xFF1A0805)),
        roomTeal = LightTokens.roomTeal.copy(glyph = Color(0xFF1D635E), ink = Color(0xFF031415)),
        roomPlum = LightTokens.roomPlum.copy(glyph = Color(0xFF704D72), ink = Color(0xFF150918)),
        roomGraphite = LightTokens.roomGraphite.copy(glyph = Color(0xFF535963), ink = Color(0xFF0A0C0E)),
        textSecondary = Color(0xFF4D5561),
        accent = Color(0xFF004A9F),
        onAccent = Color(0xFFFFFFFF),
        attentionText = Color(0xFFAA2222),
    )

/** DESIGN.md "Increased contrast": dark fills deepen and glyphs shift; ink stays white. */
internal val DarkHighContrastTokens =
    DarkTokens.copy(
        primary = DarkTokens.primary.copy(fill = Color(0xFF112747), glyph = Color(0xFF2B75D4)),
        lights = DarkTokens.lights.copy(fill = Color(0xFF382C09), glyph = Color(0xFF9D6E00)),
        heating = DarkTokens.heating.copy(fill = Color(0xFF401E0E), glyph = Color(0xFFC15520)),
        secure = DarkTokens.secure.copy(fill = Color(0xFF113020), glyph = Color(0xFF22864D)),
        attention = DarkTokens.attention.copy(fill = Color(0xFF451618), glyph = Color(0xFFD73C41)),
        roomSage = DarkTokens.roomSage.copy(fill = Color(0xFF1C2A20), glyph = Color(0xFF53805C)),
        roomTerracotta = DarkTokens.roomTerracotta.copy(fill = Color(0xFF3A1D16), glyph = Color(0xFFB25E48)),
        roomTeal = DarkTokens.roomTeal.copy(fill = Color(0xFF0E302E), glyph = Color(0xFF28827C)),
        roomPlum = DarkTokens.roomPlum.copy(fill = Color(0xFF2F1D32), glyph = Color(0xFF926796)),
        roomGraphite = DarkTokens.roomGraphite.copy(fill = Color(0xFF23262C), glyph = Color(0xFF6F7683)),
        textSecondary = Color(0xFFB3BAC5),
        accent = Color(0xFF9FCBFF),
        onAccent = Color(0xFF001D38),
        attentionText = Color(0xFFFFB3AF),
    )

internal fun homePilotColors(
    dark: Boolean,
    increasedContrast: Boolean,
): HomePilotColors =
    when {
        dark && increasedContrast -> DarkHighContrastTokens
        dark -> DarkTokens
        increasedContrast -> LightHighContrastTokens
        else -> LightTokens
    }

/**
 * The Material 3 scheme built from the tokens, so Material components get the fixed neutral
 * surfaces and the blue accent. Tonal elevation adds no tint: surfaces stay neutral.
 */
internal fun HomePilotColors.toColorScheme(): ColorScheme {
    val base = if (isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = primary.fill,
        onPrimaryContainer = primary.ink,
        inversePrimary = primary.glyph,
        secondary = accent,
        onSecondary = onAccent,
        secondaryContainer = primary.fill,
        onSecondaryContainer = primary.ink,
        tertiary = accent,
        onTertiary = onAccent,
        tertiaryContainer = primary.fill,
        onTertiaryContainer = primary.ink,
        background = canvas,
        onBackground = text,
        surface = card,
        onSurface = text,
        surfaceVariant = canvas,
        onSurfaceVariant = textSecondary,
        surfaceTint = Color.Transparent,
        surfaceBright = card,
        surfaceDim = canvas,
        surfaceContainerLowest = card,
        surfaceContainerLow = card,
        surfaceContainer = card,
        surfaceContainerHigh = canvas,
        surfaceContainerHighest = canvas,
        error = attentionText,
        // Dark error is a light red, so its content is the light attention ink.
        onError = if (isDark) LightTokens.attention.ink else Color.White,
        errorContainer = attention.fill,
        onErrorContainer = attention.ink,
        outline = textSecondary,
        outlineVariant = outline,
        scrim = Color.Black.copy(alpha = 0.32f),
    )
}

internal val LocalHomePilotColors = staticCompositionLocalOf { LightTokens }

/** Token access for screens: `HomePilotTheme.colors.lights.fill`, `HomePilotTheme.colors.text`. */
object HomePilotTheme {
    val colors: HomePilotColors
        @Composable @ReadOnlyComposable
        get() = LocalHomePilotColors.current
}

/** The colours of a device's current state (DESIGN.md roles via the shared tone). */
@Composable
@ReadOnlyComposable
internal fun DashboardCard.toneColors(): RoleColors = HomePilotTheme.colors.role(tone().role)


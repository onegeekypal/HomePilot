package pl.onegeekypal.homepilot.android

import android.app.UiModeManager
import android.content.Context
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import pl.onegeekypal.homepilot.background.AbstractPalettes
import pl.onegeekypal.homepilot.background.AppAppearance
import pl.onegeekypal.homepilot.background.BackgroundColor
import pl.onegeekypal.homepilot.background.BackgroundPaletteName
import pl.onegeekypal.homepilot.background.BackgroundState
import pl.onegeekypal.homepilot.background.BackgroundStyle
import pl.onegeekypal.homepilot.background.BackgroundUiState
import pl.onegeekypal.homepilot.background.BackgroundViewModel
import pl.onegeekypal.homepilot.background.SkyMood
import pl.onegeekypal.homepilot.background.SkyPalette
import pl.onegeekypal.homepilot.background.SkyPhase
import pl.onegeekypal.homepilot.background.SkySeason
import pl.onegeekypal.homepilot.background.SkyWeather

internal const val CROSSFADE_MILLIS = 3_000

/** The app background (DESIGN.md, Backgrounds): Plain, Sky light or an abstract style. */
@Composable
fun HomeBackground(
    state: BackgroundState,
    modifier: Modifier = Modifier,
) {
    SceneBackground(state.style, state.palette, modifier)
}

/** True when the current theme is dark (follows the Appearance setting, not only the system). */
@Composable
internal fun isDarkBackground(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

/** The canvas token for the current theme. */
@Composable
internal fun canvasColor(): Color = Color(if (isDarkBackground()) SkyPalette.CANVAS_DARK else SkyPalette.CANVAS_LIGHT)

@Composable
internal fun rememberIncreasedContrast(): Boolean {
    val context = LocalContext.current
    return rememberOnResume { context.prefersIncreasedContrast() }
}

internal fun BackgroundColor.value(
    dark: Boolean,
    increasedContrast: Boolean,
): Long =
    when {
        dark && increasedContrast -> darkIncreasedContrast
        dark -> this.dark
        increasedContrast -> lightIncreasedContrast
        else -> light
    }

/** The system contrast setting (Android 14+); older versions have none. */
private fun Context.prefersIncreasedContrast(): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
        (getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager)?.contrast?.let { it > 0f } == true

private val clearDay = SkyMood(SkyPhase.Day, SkyWeather.Clear, SkySeason.Spring)

/** Profile sheet rows: the style, then which signals Sky light follows. */
fun LazyListScope.backgroundSettingsItems(
    state: BackgroundUiState,
    viewModel: BackgroundViewModel,
) {
    val prefs = state.preferences
    item {
        Text(
            text = "APPEARANCE",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary,
        )
    }
    item { AppearanceRow(prefs.appearance, viewModel::setAppearance) }
    item {
        Text(
            text = "BACKGROUND",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary,
        )
    }
    BackgroundStyle.entries.forEach { style ->
        item {
            BackgroundStyleRow(
                style = style,
                preview =
                    when {
                        style.isAbstract -> AbstractPalettes.colors(prefs.palette)
                        style == BackgroundStyle.Sky ->
                            AbstractPalettes.sky(state.background.sky ?: SkyPalette.colors(clearDay))
                        else -> AbstractPalettes.plain
                    },
                selected = prefs.style == style,
            ) { viewModel.setStyle(style) }
        }
    }
    if (prefs.style.isAbstract) {
        item { PaletteRow(prefs.palette, viewModel::setPalette) }
        item {
            Text(
                text = "Every style moves slowly. It holds still when animations are off or in battery saver.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (prefs.style != BackgroundStyle.Sky) return
    item { SwitchRow("Time of day", prefs.followTimeOfDay, viewModel::setFollowTimeOfDay) }
    item { SwitchRow("Weather", prefs.followWeather, viewModel::setFollowWeather) }
    if (prefs.followWeather) {
        item { WeatherSourceRow(state, viewModel::setWeatherEntity) }
    }
    item { SwitchRow("Season", prefs.followSeason, viewModel::setFollowSeason) }
    item {
        val now =
            state.background.mood
                ?.let { "Now: ${it.summary()}. " }
                .orEmpty()
        Text(
            text = "${now}Changes fade in slowly, or instantly when animations are off.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppearanceRow(
    selected: AppAppearance,
    onSelect: (AppAppearance) -> Unit,
) {
    val options = listOf(AppAppearance.System to "System", AppAppearance.Light to "Light", AppAppearance.Dark to "Dark")
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().testTag("profileAppearancePicker")) {
        options.forEachIndexed { index, (appearance, label) ->
            SegmentedButton(
                selected = selected == appearance,
                onClick = { onSelect(appearance) },
                shape = SegmentedButtonDefaults.itemShape(index, options.size),
            ) { Text(label) }
        }
    }
}

private fun BackgroundStyle.detail(): String =
    when (this) {
        BackgroundStyle.Plain -> "A quiet canvas with a faint drifting light."
        BackgroundStyle.Sky -> "A soft wash of the sky's colour."
        BackgroundStyle.Drift -> "Soft colours drifting slowly."
        BackgroundStyle.Aurora -> "Gentle ribbons of colour."
        BackgroundStyle.Horizon -> "Colour rising softly from below."
        BackgroundStyle.Tilt -> "Light that shifts as you tilt."
    }

@Composable
private fun BackgroundStyleRow(
    style: BackgroundStyle,
    preview: List<BackgroundColor>,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier =
            Modifier
                .fillMaxWidth()
                .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
                .testTag("backgroundStyle.${style.name.lowercase()}")
                .padding(vertical = 4.dp),
    ) {
        val shape = RoundedCornerShape(8.dp)
        val previewModifier =
            Modifier
                .size(width = 44.dp, height = 60.dp)
                .clip(shape)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
        SceneBackground(style, preview, previewModifier, still = true)
        Column(Modifier.weight(1f)) {
            Text(style.title, style = MaterialTheme.typography.bodyMedium)
            Text(
                style.detail(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        RadioButton(selected = selected, onClick = null)
    }
}

@Composable
private fun PaletteRow(
    selected: BackgroundPaletteName,
    onSelect: (BackgroundPaletteName) -> Unit,
) {
    val dark = isDarkBackground()
    val increasedContrast = rememberIncreasedContrast()
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
    ) {
        BackgroundPaletteName.entries.forEach { palette ->
            val isSelected = palette == selected
            val scheme = MaterialTheme.colorScheme
            val shape = RoundedCornerShape(12.dp)
            val colors = AbstractPalettes.colors(palette).map { Color(it.value(dark, increasedContrast)) }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier =
                    Modifier
                        .selectable(selected = isSelected, role = Role.RadioButton) { onSelect(palette) }
                        .testTag("backgroundPalette.${palette.name.lowercase()}"),
            ) {
                Box(
                    Modifier
                        .size(width = 72.dp, height = 44.dp)
                        .clip(shape)
                        .background(Brush.linearGradient(colors))
                        .border(
                            if (isSelected) 2.dp else 1.dp,
                            if (isSelected) scheme.primary else scheme.outlineVariant,
                            shape,
                        ),
                )
                Text(
                    palette.title,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSelected) scheme.onSurface else scheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun SwitchRow(
    label: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable { onChange(!checked) },
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WeatherSourceRow(
    state: BackgroundUiState,
    onSelect: (String) -> Unit,
) {
    val options = state.weatherEntities
    var expanded by remember { mutableStateOf(false) }
    val selected = options.firstOrNull { it.entityId == state.preferences.weatherEntityId } ?: options.firstOrNull()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text("Weather source", style = MaterialTheme.typography.bodyMedium)
        if (selected == null) {
            Text(
                "None found",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@Row
        }
        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
            OutlinedButton(
                onClick = {},
                modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
            ) {
                Text(selected.name, style = MaterialTheme.typography.bodySmall)
                ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
            }
            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option.name) },
                        onClick = {
                            onSelect(option.entityId)
                            expanded = false
                        },
                    )
                }
            }
        }
    }
}

private fun SkyMood.summary(): String {
    val phaseName = phase.name.replaceFirstChar { it.uppercase() }
    val weatherName = weather.name.lowercase()
    return "$phaseName, $weatherName, ${season.name.lowercase()}"
}

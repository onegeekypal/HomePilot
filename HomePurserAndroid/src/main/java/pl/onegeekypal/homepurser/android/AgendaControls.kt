package pl.onegeekypal.homepurser.android

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import pl.onegeekypal.homepurser.mainTabs.agenda.CalendarViewMode

/** Day · Week · Month · Year · List, in the order of the iOS picker. */
internal val agendaViewOptions =
    listOf(
        CalendarViewMode.SINGLE_DAY to "Day",
        CalendarViewMode.WEEK to "Week",
        CalendarViewMode.MONTH to "Month",
        CalendarViewMode.YEAR to "Year",
        CalendarViewMode.AGENDA to "List",
    )

/** The view picker: full width under the top bar on phones, centred in the tablet row. */
@Composable
internal fun AgendaViewPicker(
    mode: CalendarViewMode,
    onSelect: (CalendarViewMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    SingleChoiceSegmentedButtonRow(modifier = modifier.testTag("agendaViewPicker")) {
        agendaViewOptions.forEachIndexed { index, (option, title) ->
            SegmentedButton(
                selected = option == mode,
                onClick = { onSelect(option) },
                shape = SegmentedButtonDefaults.itemShape(index, agendaViewOptions.size),
                icon = {},
                modifier = Modifier.testTag("agendaView_$title"),
            ) { Text(title, maxLines = 1) }
        }
    }
}

/**
 * The shown dates; tapping opens the date picker. While syncing, a spinner takes the
 * chevron's place, so nothing shifts.
 */
@Composable
internal fun AgendaDateButton(
    label: String,
    isSyncing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TextButton(
        onClick = onClick,
        modifier =
            modifier
                .testTag("agendaDateButton")
                .semantics { contentDescription = if (isSyncing) "$label, updating" else label },
    ) {
        Text(
            label,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
        Box(Modifier.padding(start = Space.x4).size(20.dp), contentAlignment = Alignment.Center) {
            if (isSyncing) {
                CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
            } else {
                Icon(
                    Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * Tablets: date far left, view picker centred, calendars and Today far right. Equal
 * flexible sides keep the picker centred whatever the date's length.
 */
@Composable
internal fun AgendaControlRow(
    mode: CalendarViewMode,
    dateLabel: String,
    isSyncing: Boolean,
    onOpenDatePicker: () -> Unit,
    onSelectMode: (CalendarViewMode) -> Unit,
    onGoToToday: () -> Unit,
    calendars: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = DashboardDesign.spaceM),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            AgendaDateButton(dateLabel, isSyncing, onOpenDatePicker)
        }
        AgendaViewPicker(mode, onSelectMode)
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(DashboardDesign.spaceS, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            calendars()
            FilledTonalButton(onClick = onGoToToday, modifier = Modifier.testTag("agendaTodayButton")) {
                Text("Today")
            }
        }
    }
}

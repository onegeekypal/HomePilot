package pl.onegeekypal.homepilot.android

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import pl.onegeekypal.homepilot.dashboard.DashboardSummary
import pl.onegeekypal.homepilot.dashboard.DashboardWindowClass

@Stable
class DashboardNavigationState {
    val listState = LazyListState()
    var showFallback by mutableStateOf(false)
    var menuExpanded by mutableStateOf(false)
    var showManage by mutableStateOf(false)
    var focusNewDashboard by mutableStateOf(false)
    var addContentRequest by mutableStateOf(0)
    var inspectorRequest by mutableStateOf(0)
    var selectedEditorBlockId by mutableStateOf<String?>(null)
    var editorNarrow by mutableStateOf(true)
    var editorWindowClass by mutableStateOf(DashboardWindowClass.Narrow)
    var confirmDiscard by mutableStateOf(false)

    fun openManager(create: Boolean) {
        focusNewDashboard = create
        showManage = true
    }

    fun updateChipTop(
        top: Float,
        returnBuffer: Float,
    ) {
        if (top < 0f) {
            showFallback = true
        } else if (top >= returnBuffer) {
            showFallback = false
        }
    }
}

@Composable
fun DashboardNavigationRow(
    dashboards: List<DashboardSummary>,
    activeDashboardId: String?,
    onSelect: (String) -> Unit,
    onManage: () -> Unit,
) {
    val chipsState = rememberLazyListState()
    val density = LocalDensity.current
    LaunchedEffect(activeDashboardId, dashboards, density.fontScale, chipsState.layoutInfo.viewportSize) {
        val index = dashboards.indexOfFirst { it.id == activeDashboardId }
        if (index >= 0) chipsState.scrollToItem(index)
    }
    Row(
        modifier = Modifier.testTag("dashboardNavigationRow"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BoxWithConstraints(modifier = Modifier.weight(1f)) {
            val maxChipWidth = minOf(maxWidth, (220 * density.fontScale).dp)
            LazyRow(
                state = chipsState,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(dashboards, key = { it.id }) { dashboard ->
                    DashboardNavigationChip(
                        dashboard = dashboard,
                        selected = dashboard.id == activeDashboardId,
                        maxWidth = maxChipWidth,
                        onClick = { onSelect(dashboard.id) },
                    )
                }
            }
        }
        TextButton(onClick = onManage, modifier = Modifier.testTag("dashboardManage")) {
            Text("Manage", maxLines = 1)
        }
    }
}

@Composable
private fun DashboardNavigationChip(
    dashboard: DashboardSummary,
    selected: Boolean,
    maxWidth: Dp,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        shape = CircleShape,
        onClick = onClick,
        modifier =
            Modifier
                .widthIn(max = maxWidth)
                .heightIn(min = 48.dp)
                .testTag("dashboardChip-${dashboard.id}"),
        border =
            BorderStroke(
                if (selected) 1.5.dp else 1.dp,
                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
            ),
        colors =
            FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primary,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
            ),
        label = {
            Text(
                dashboard.name,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            )
        },
    )
}

@Composable
fun DashboardPickerMenu(
    navigation: DashboardNavigationState,
    dashboards: List<DashboardSummary>,
    activeDashboardId: String?,
    activeDashboardName: String,
    enabled: Boolean,
    onSelect: (String) -> Unit,
) {
    val visible = enabled && (navigation.showFallback || navigation.menuExpanded)
    // Compose's animation clock respects the system animator duration scale, including zero.
    val alpha by animateFloatAsState(if (visible) 1f else 0f, tween(150), label = "dashboardPicker")
    Box(
        Modifier
            .graphicsLayer { this.alpha = alpha }
            .then(if (visible) Modifier else Modifier.clearAndSetSemantics {}),
    ) {
        TextButton(
            enabled = visible,
            onClick = { navigation.menuExpanded = true },
            modifier =
                Modifier
                    .widthIn(max = 220.dp)
                    .testTag("dashboardPicker")
                    .semantics { contentDescription = "Choose dashboard: $activeDashboardName" },
        ) {
            Text(activeDashboardName, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
        }
        DropdownMenu(
            expanded = navigation.menuExpanded && enabled,
            onDismissRequest = { navigation.menuExpanded = false },
        ) {
            dashboards.forEach { dashboard ->
                DropdownMenuItem(
                    text = { Text(dashboard.name) },
                    trailingIcon = { if (dashboard.id == activeDashboardId) Icon(Icons.Default.Check, "Selected") },
                    onClick = {
                        navigation.menuExpanded = false
                        onSelect(dashboard.id)
                    },
                )
            }
            DropdownMenuItem(
                text = { Text("New Dashboard") },
                leadingIcon = { Icon(Icons.Default.Add, null) },
                onClick = {
                    navigation.menuExpanded = false
                    navigation.openManager(create = true)
                },
            )
            DropdownMenuItem(
                text = { Text("Manage Dashboards") },
                onClick = {
                    navigation.menuExpanded = false
                    navigation.openManager(create = false)
                },
            )
        }
    }
}

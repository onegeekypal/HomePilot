package pl.onegeekypal.homepilot.android

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Battery2Bar
import androidx.compose.material.icons.filled.Bed
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Blinds
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.DoorFront
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Garage
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Kitchen
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LocalLaundryService
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Park
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Shower
import androidx.compose.material.icons.filled.Stairs
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.ToggleOn
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Wc
import androidx.compose.material.icons.filled.Weekend
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import pl.onegeekypal.homepilot.dashboard.CardActionStatus
import pl.onegeekypal.homepilot.dashboard.DashboardAttentionCategory
import pl.onegeekypal.homepilot.dashboard.DashboardCard
import pl.onegeekypal.homepilot.dashboard.DashboardCardKind
import pl.onegeekypal.homepilot.dashboard.DashboardCategory
import pl.onegeekypal.homepilot.dashboard.DashboardNavigationEntryUiState
import pl.onegeekypal.homepilot.dashboard.DashboardOverviewIssue
import pl.onegeekypal.homepilot.dashboard.DashboardPageSectionUiState
import pl.onegeekypal.homepilot.dashboard.DashboardPageUiState
import pl.onegeekypal.homepilot.dashboard.DashboardRoute
import pl.onegeekypal.homepilot.dashboard.DashboardRouteKind
import pl.onegeekypal.homepilot.dashboard.DashboardSceneUiState
import pl.onegeekypal.homepilot.dashboard.DashboardStatusChipUiState
import pl.onegeekypal.homepilot.dashboard.DashboardViewModel
import pl.onegeekypal.homepilot.dashboard.DashboardWidgetUiState
import pl.onegeekypal.homepilot.dashboard.WidgetSize
import pl.onegeekypal.homepilot.homeassistant.dataModels.ConnectionState
import kotlin.math.roundToInt

/**
 * The Dashboard tab: Home, Room, Category and custom pages on one widget grid.
 * Home answers "is my home OK?" first (status chips, attention), then scenes, favourites and rooms.
 */
@Composable
fun DashboardPagesScreen(
    viewModel: DashboardViewModel,
    connectionState: ConnectionState,
    onReconnect: () -> Unit,
) {
    val page by viewModel.pageState.collectAsState()
    val scrollState = rememberScrollState()
    var detailItemId by remember { mutableStateOf<String?>(null) }
    var addTarget by remember { mutableStateOf<DashboardPageSectionUiState?>(null) }
    var showNewDashboard by remember { mutableStateOf(false) }
    val isHome = page.route.kind == DashboardRouteKind.Home

    LaunchedEffect(page.route) { scrollState.scrollTo(0) }
    LaunchedEffect(page.isMissing) { if (page.isMissing) viewModel.navigate(DashboardRoute.home) }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .widthIn(max = DashboardDesign.maxCanvasWidth)
                .padding(horizontal = DashboardDesign.spaceM)
                .padding(bottom = DashboardDesign.spaceXl),
            verticalArrangement = Arrangement.spacedBy(DashboardDesign.spaceL),
        ) {
            PageHeader(page, viewModel, onNewDashboard = { showNewDashboard = true })
            if (page.isLoading && page.sections.all { it.widgets.isEmpty() }) {
                Box(
                    Modifier.fillMaxWidth().padding(48.dp),
                    contentAlignment = Alignment.Center,
                ) { CircularProgressIndicator() }
            } else if (isHome) {
                if (page.scenes.isNotEmpty() &&
                    !page.isEditing
                ) {
                    ScenesRow(page.scenes, page.isConnected) { viewModel.activateScene(it.identity) }
                }
                page.sections.forEach { section ->
                    PageSection(
                        section = section,
                        page = page,
                        viewModel = viewModel,
                        emptyMessage = "Long-press any device and choose Show on Home, or tap Edit.",
                        onDetails = { detailItemId = it.itemId },
                        onAdd = { addTarget = it },
                    )
                }
                if (page.rooms.isNotEmpty() || (page.isEditing && page.hiddenRooms.isNotEmpty())) {
                    RoomCards(
                        page.rooms,
                        page.hiddenRooms,
                        viewModel,
                    ) { viewModel.navigate(DashboardRoute.room(it.areaId)) }
                }
                if (!page.isEditing) DashboardsList(page, viewModel) { showNewDashboard = true }
            } else if (page.sections.all { it.widgets.isEmpty() } && !page.isEditing) {
                EmptyPage(page, viewModel)
            } else {
                page.sections.forEach { section ->
                    PageSection(
                        section = section,
                        page = page,
                        viewModel = viewModel,
                        onDetails = { detailItemId = it.itemId },
                        onAdd = { addTarget = it },
                    )
                }
                if (page.isEditing && page.route.kind == DashboardRouteKind.Custom) {
                    OutlinedButton(onClick = { viewModel.addCustomSection("New section") }) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.size(6.dp))
                        Text("Add Section")
                    }
                }
            }
        }
        if (connectionState !is ConnectionState.Connected) {
            Box(Modifier.align(Alignment.BottomCenter).padding(DashboardDesign.spaceM)) {
                DashboardConnectionBanner(connectionState, onReconnect)
            }
        }
    }

    detailItemId?.let { itemId ->
        val widget = page.widget(itemId)
        if (widget == null) {
            detailItemId = null
        } else {
            DeviceDetailSheet(widget, viewModel, onDismiss = { detailItemId = null })
        }
    }
    addTarget?.let { section -> AddWidgetSheet(section, page.route, viewModel, onDismiss = { addTarget = null }) }
    if (showNewDashboard) NewDashboardSheet(page, viewModel, onDismiss = { showNewDashboard = false })
}

internal fun DashboardPageUiState.widget(itemId: String): DashboardWidgetUiState? =
    sections.firstNotNullOfOrNull { section -> section.widgets.firstOrNull { it.card.itemId == itemId } }

// MARK: - Header

@Composable
private fun PageHeader(
    page: DashboardPageUiState,
    viewModel: DashboardViewModel,
    onNewDashboard: () -> Unit,
) {
    Column(
        Modifier.padding(top = DashboardDesign.spaceS),
        verticalArrangement = Arrangement.spacedBy(DashboardDesign.spaceM),
    ) {
        if (page.isEditing) EditingBar(page, viewModel)
        page.error?.let { LayoutErrorBanner(it, page.layoutUnsupported, viewModel) }
        Column {
            if (page.route.kind != DashboardRouteKind.Home && !page.isEditing) {
                TextButton(
                    onClick = { viewModel.navigate(DashboardRoute.home) },
                    modifier = Modifier.testTag("pageBackHome"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    Spacer(Modifier.size(4.dp))
                    Text("Home")
                }
            }
            PageTitleMenu(
                page,
                enabled = !page.isEditing,
                onSelect = viewModel::navigate,
                onNewDashboard = onNewDashboard,
            )
        }
        if (page.chips.isNotEmpty() && !page.isEditing) {
            StatusChips(page.chips) { viewModel.navigate(DashboardRoute.category(it)) }
        }
        if (page.attention.isNotEmpty() && !page.isEditing) AttentionBanner(page.attention)
    }
}

/** The title is also the way to every other page: Home, rooms, categories, dashboards. */
@Composable
private fun PageTitleMenu(
    page: DashboardPageUiState,
    enabled: Boolean,
    onSelect: (DashboardRoute) -> Unit,
    onNewDashboard: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable(enabled = enabled, onClickLabel = "Choose page") { expanded = true }
                .heightIn(min = 48.dp)
                .testTag("pageTitleMenu"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                page.title,
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(
                Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            listOf(
                DashboardRouteKind.Home to null,
                DashboardRouteKind.Room to "Rooms",
                DashboardRouteKind.Category to "Categories",
                DashboardRouteKind.Custom to "Dashboards",
            ).forEach { (kind, title) ->
                val entries = page.navigation.filter { it.route.kind == kind }
                if (entries.isNotEmpty()) {
                    if (title != null) {
                        HorizontalDivider()
                        Text(
                            title,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                    entries.forEach { entry ->
                        DropdownMenuItem(
                            text = { Text(entry.title) },
                            leadingIcon = { Icon(entry.icon(), contentDescription = null) },
                            enabled = entry.route != page.route,
                            onClick = {
                                expanded = false
                                onSelect(entry.route)
                            },
                        )
                    }
                }
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text("New Dashboard…") },
                leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
                onClick = {
                    expanded = false
                    onNewDashboard()
                },
            )
        }
    }
}

/** "Lights 2 on · Climate 21° · Security Locked". Each chip opens its category page. */
@Composable
private fun StatusChips(
    chips: List<DashboardStatusChipUiState>,
    onSelect: (DashboardCategory) -> Unit,
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(DashboardDesign.spaceS)) {
        items(chips, key = { it.category.name }) { chip ->
            val tint = chip.category.tint()
            Row(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(50))
                    .clickable(onClickLabel = "Open ${chip.title}") { onSelect(chip.category) }
                    .heightIn(min = 48.dp)
                    .padding(start = 6.dp, end = 14.dp)
                    .testTag("statusChip_${chip.category.name}")
                    .semantics(
                        mergeDescendants = true,
                    ) { contentDescription = "${chip.title}, ${chip.displayValue()}" },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(
                            30.dp,
                        ).clip(CircleShape)
                        .background(if (chip.isActive) tint else tint.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        chip.category.icon(),
                        contentDescription = null,
                        tint = if (chip.isActive) Color.White else tint,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(Modifier.size(8.dp))
                Column {
                    Text(
                        chip.title,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        chip.displayValue(),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

private fun DashboardStatusChipUiState.displayValue(): String = temperature?.let { "${formatNumber(it)}°" } ?: value

/** Only shown while something needs action: a leak, smoke, a low battery. */
@Composable
private fun AttentionBanner(issues: List<DashboardOverviewIssue>) {
    val tint =
        if (issues.firstOrNull()?.category ==
            DashboardAttentionCategory.LowBattery
        ) {
            WidgetColors.orange.first
        } else {
            MaterialTheme.colorScheme.error
        }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(tint.copy(alpha = 0.10f))
            .border(1.dp, tint.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
            .testTag("attentionBanner"),
    ) {
        issues.forEachIndexed { index, issue ->
            if (index > 0) HorizontalDivider(Modifier.padding(start = 56.dp))
            Row(
                Modifier.padding(horizontal = 12.dp, vertical = 10.dp).semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val itemTint =
                    if (issue.category ==
                        DashboardAttentionCategory.LowBattery
                    ) {
                        WidgetColors.orange.first
                    } else {
                        MaterialTheme.colorScheme.error
                    }
                Box(Modifier.size(32.dp).clip(CircleShape).background(itemTint), contentAlignment = Alignment.Center) {
                    Icon(
                        issue.category.icon(),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(Modifier.size(12.dp))
                Column {
                    Text(issue.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        issue.category.label(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun ScenesRow(
    scenes: List<DashboardSceneUiState>,
    connected: Boolean,
    onActivate: (DashboardSceneUiState) -> Unit,
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(DashboardDesign.spaceS)) {
        items(scenes, key = { it.identity }) { scene ->
            AssistChip(
                onClick = { onActivate(scene) },
                enabled = connected && scene.isAvailable && !scene.isPending && !scene.isScript,
                label = { Text(scene.title) },
                leadingIcon = {
                    if (scene.isPending) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            if (scene.error == null) Icons.Default.AutoAwesome else Icons.Default.Warning,
                            contentDescription = null,
                            tint =
                                if (scene.error ==
                                    null
                                ) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.error
                                },
                        )
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp).testTag("scene_${scene.entityId}"),
            )
        }
    }
}

@Composable
internal fun SectionTitle(title: String) {
    Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
}

// MARK: - Sections

/**
 * One titled group of widgets on the shared grid. A long-press offers size, Show on Home, Remove
 * and Edit; while editing, widgets jiggle and can be dragged, resized and removed.
 */
@Composable
private fun PageSection(
    section: DashboardPageSectionUiState,
    page: DashboardPageUiState,
    viewModel: DashboardViewModel,
    emptyMessage: String? = null,
    onDetails: (DashboardCard) -> Unit,
    onAdd: (DashboardPageSectionUiState) -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.testTag("pageSection_${section.id}"),
    ) {
        if (page.isEditing && section.isUserSection) CustomSectionHeader(section, viewModel)
        if (section.title != null || (section.bulkAction != null && !page.isEditing)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                section.title?.let { SectionTitle(it) }
                Spacer(Modifier.weight(1f))
                val action = section.bulkAction
                if (action != null && !page.isEditing) {
                    FilledTonalButton(
                        onClick = { viewModel.runBulkAction(section.id) },
                        enabled = page.isConnected,
                        modifier = Modifier.testTag("bulkAction_${section.id}"),
                    ) { Text(action.label) }
                }
            }
        }
        if (section.widgets.isEmpty() && !page.isEditing) {
            emptyMessage?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else if (page.isEditing) {
            EditableSectionGrid(section, viewModel, onAdd = { onAdd(section) })
        } else {
            val sizes = section.widgets.map { shownWidgetSize(it.size) }
            WidgetGrid(sizes) {
                section.widgets.forEachIndexed { index, widget ->
                    // Keyed, so a slot's state and gesture handlers follow their widget after a move.
                    key(widget.id) {
                        var menu by remember(widget.id) { mutableStateOf(false) }
                        Box {
                            DashboardWidget(
                                card = widget.card,
                                size = sizes[index],
                                viewModel = viewModel,
                                roomName = widget.roomName,
                                history = widget.history,
                                onDetails = { onDetails(widget.card) },
                                onLongPress = { menu = true },
                                modifier = Modifier.fillMaxSize(),
                            )
                            WidgetMenu(widget, section, page, viewModel, expanded = menu, onDismiss = { menu = false })
                        }
                    }
                }
            }
        }
    }
}

/** The long-press menu: everyday layout changes without entering edit mode. */
@Composable
private fun WidgetMenu(
    widget: DashboardWidgetUiState,
    section: DashboardPageSectionUiState,
    page: DashboardPageUiState,
    viewModel: DashboardViewModel,
    expanded: Boolean,
    onDismiss: () -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        if (widget.supportedSizes.size > 1) {
            Text(
                "Size",
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
            widget.supportedSizes.forEach { size ->
                DropdownMenuItem(
                    text = { Text(size.displayName + if (size == widget.size) "  ✓" else "") },
                    onClick = {
                        onDismiss()
                        viewModel.setWidgetSize(section.id, widget.id, size)
                    },
                )
            }
            HorizontalDivider()
        }
        if (page.route.kind != DashboardRouteKind.Home) {
            DropdownMenuItem(
                text = { Text(if (widget.isOnHome) "Remove from Home" else "Show on Home") },
                onClick = {
                    onDismiss()
                    viewModel.setOnHome(widget.card.entityId, !widget.isOnHome)
                },
            )
        }
        DropdownMenuItem(
            text = {
                Text(
                    when (page.route.kind) {
                        DashboardRouteKind.Home -> "Remove from Home"
                        DashboardRouteKind.Room, DashboardRouteKind.Category -> "Hide on This Page"
                        else -> "Remove"
                    },
                    color = MaterialTheme.colorScheme.error,
                )
            },
            onClick = {
                onDismiss()
                viewModel.removeWidget(section.id, widget.id)
            },
        )
        HorizontalDivider()
        DropdownMenuItem(
            text = { Text("Edit Page") },
            onClick = {
                onDismiss()
                viewModel.beginPageEditing()
            },
        )
    }
}

internal val WidgetSize.displayName: String
    get() =
        when (this) {
            WidgetSize.Mini -> "Mini"
            WidgetSize.Small -> "Small"
            WidgetSize.Wide -> "Wide"
            WidgetSize.Large -> "Large"
            WidgetSize.Hero -> "Hero"
        }

// MARK: - Rooms and dashboards

/** Custom dashboards on Home, so they are one tap away and not only in the title menu. */
@Composable
private fun DashboardsList(
    page: DashboardPageUiState,
    viewModel: DashboardViewModel,
    onNew: () -> Unit,
) {
    val dashboards = page.navigation.filter { it.route.kind == DashboardRouteKind.Custom }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionTitle("Dashboards")
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp)),
        ) {
            dashboards.forEach { entry ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.navigate(entry.route) }
                        .heightIn(min = 52.dp)
                        .padding(horizontal = 14.dp)
                        .testTag("dashboardLink_${entry.route.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(dashboardIcon(entry.icon), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.size(12.dp))
                    Text(entry.title, modifier = Modifier.weight(1f))
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.outline,
                    )
                }
                HorizontalDivider(Modifier.padding(start = 50.dp))
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onNew)
                    .heightIn(min = 52.dp)
                    .padding(horizontal = 14.dp)
                    .testTag("newDashboardButton"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.size(12.dp))
                Text("New Dashboard", color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun EmptyPage(
    page: DashboardPageUiState,
    viewModel: DashboardViewModel,
) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            Icons.Default.Dashboard,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(48.dp),
        )
        Text("Nothing here yet", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(
            when (page.route.kind) {
                DashboardRouteKind.Room -> "Devices you assign to this room in Home Assistant appear here."
                DashboardRouteKind.Category -> "Matching devices appear here when Home Assistant reports them."
                else -> "Add devices to this dashboard to see them here."
            },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (page.route.kind == DashboardRouteKind.Custom) {
            Button(onClick = {
                viewModel.beginPageEditing()
            }, modifier = Modifier.testTag("customDashboardAddDevices")) { Text("Add Devices") }
        }
    }
}

// MARK: - Detail sheet

/** Everything a device can do. Widgets stay glanceable; depth lives here. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeviceDetailSheet(
    widget: DashboardWidgetUiState,
    viewModel: DashboardViewModel,
    onDismiss: () -> Unit,
) {
    val card = widget.card
    val page by viewModel.pageState.collectAsState()
    val enabled = page.isConnected && card.actionStatus != CardActionStatus.Pending
    var confirmUnlock by remember { mutableStateOf(false) }
    var modeMenu by remember { mutableStateOf(false) }
    var level by remember(card.percentage) { mutableFloatStateOf((card.percentage ?: 0).toFloat()) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().padding(24.dp).testTag("deviceDetail_${card.itemId}"),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val tint = card.widgetTint()
                Box(
                    Modifier
                        .size(
                            64.dp,
                        ).clip(CircleShape)
                        .background(if (card.widgetIsActive) tint else tint.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        card.widgetIcon(),
                        contentDescription = null,
                        tint = if (card.widgetIsActive) Color.White else tint,
                        modifier = Modifier.size(32.dp),
                    )
                }
                Spacer(Modifier.size(16.dp))
                Column {
                    Text(
                        card.semanticTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(card.widgetStateText(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            when {
                !page.isConnected ->
                    Text(
                        "Offline. Controls unavailable.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                card.actionStatus == CardActionStatus.Failed ->
                    Column {
                        Text(
                            card.actionError ?: "Command failed",
                            color = MaterialTheme.colorScheme.error,
                        )
                        Row {
                            // Retry only when sending again is safe: never after an unknown outcome or for locks.
                            if (card.entityCard?.canRetry == true) {
                                TextButton(
                                    onClick = { viewModel.retryAction(card.itemId) },
                                    modifier = Modifier.testTag("deviceDetailRetry"),
                                ) { Text("Retry") }
                            }
                            TextButton(
                                onClick = { viewModel.dismissActionError(card.itemId) },
                                modifier = Modifier.testTag("deviceDetailDismissError"),
                            ) { Text("Dismiss") }
                        }
                    }
            }
            if (card.kind in setOf(DashboardCardKind.Light, DashboardCardKind.Fan, DashboardCardKind.Cover) &&
                card.percentage != null
            ) {
                Text(
                    "${if (card.kind == DashboardCardKind.Light) {
                        "Brightness"
                    } else if (card.kind == DashboardCardKind.Fan) {
                        "Speed"
                    } else {
                        "Position"
                    }} · ${level.roundToInt()}%",
                    style = MaterialTheme.typography.labelLarge,
                )
                Slider(
                    value = level,
                    onValueChange = { level = it },
                    onValueChangeFinished = { viewModel.setPercentage(card.itemId, level.roundToInt()) },
                    valueRange = 0f..100f,
                    enabled = enabled,
                )
            }
            val climate = card.entityCard?.climate
            if (card.kind == DashboardCardKind.Climate && climate != null && climate.supportsTarget) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = {
                        climate.target?.let {
                            viewModel.setTargetTemperature(
                                card.itemId,
                                it - climate.step,
                            )
                        }
                    }, enabled = enabled) { Text("−") }
                    Text(
                        climate.target?.let { "${formatNumber(it)}°" } ?: "—",
                        style = MaterialTheme.typography.displaySmall,
                        modifier = Modifier.weight(1f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                    OutlinedButton(onClick = {
                        climate.target?.let {
                            viewModel.setTargetTemperature(
                                card.itemId,
                                it + climate.step,
                            )
                        }
                    }, enabled = enabled) { Text("+") }
                }
                if (card.modes.isNotEmpty()) {
                    Box {
                        OutlinedButton(
                            onClick = { modeMenu = true },
                            enabled = enabled,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(card.selectedMode?.replace('_', ' ')?.replaceFirstChar(Char::uppercase) ?: "Mode")
                        }
                        DropdownMenu(expanded = modeMenu, onDismissRequest = { modeMenu = false }) {
                            card.modes.forEach { mode ->
                                DropdownMenuItem(text = {
                                    Text(
                                        mode.replace('_', ' ').replaceFirstChar(Char::uppercase),
                                    )
                                }, onClick = {
                                    modeMenu = false
                                    viewModel.setHvacMode(card.itemId, mode)
                                })
                            }
                        }
                    }
                }
            }
            if (card.kind == DashboardCardKind.Cover) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (card.entityCard?.canOpen ==
                        true
                    ) {
                        OutlinedButton(onClick = {
                            viewModel.openCover(card.itemId)
                        }, enabled = enabled, modifier = Modifier.weight(1f)) { Text("Open") }
                    }
                    if (card.entityCard?.canStop ==
                        true
                    ) {
                        OutlinedButton(onClick = {
                            viewModel.stopCover(card.itemId)
                        }, enabled = enabled, modifier = Modifier.weight(1f)) { Text("Stop") }
                    }
                    if (card.entityCard?.canClose ==
                        true
                    ) {
                        OutlinedButton(onClick = {
                            viewModel.closeCover(card.itemId)
                        }, enabled = enabled, modifier = Modifier.weight(1f)) { Text("Close") }
                    }
                }
            }
            pl.onegeekypal.homepilot.dashboard.WidgetSpecs.spec(card).quickAction?.let { action ->
                if (card.kind != DashboardCardKind.Cover) {
                    Button(
                        onClick = {
                            if (action.requiresConfirmation) {
                                confirmUnlock = true
                            } else {
                                viewModel.primaryAction(
                                    card.itemId,
                                )
                            }
                        },
                        enabled = enabled,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) { Text(action.label) }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Home, contentDescription = null)
                Spacer(Modifier.size(12.dp))
                Text("Show on Home", modifier = Modifier.weight(1f))
                Switch(
                    checked = widget.isOnHome,
                    onCheckedChange = { viewModel.setOnHome(card.entityId, it) },
                    modifier = Modifier.testTag("deviceDetailShowOnHome"),
                )
            }
        }
    }
    if (confirmUnlock) {
        UnlockConfirmation(card, onDismiss = { confirmUnlock = false }) {
            confirmUnlock = false
            if (enabled) viewModel.setPower(card.itemId, false)
        }
    }
}

// MARK: - Icons

@Composable
internal fun DashboardCategory.tint(): Color =
    WidgetColors.pick(
        when (this) {
            DashboardCategory.Lights -> WidgetColors.amber
            DashboardCategory.Climate -> WidgetColors.terracotta
            DashboardCategory.Blinds -> WidgetColors.blue
            DashboardCategory.Security -> WidgetColors.sage
            DashboardCategory.Switches -> WidgetColors.teal
        },
    )

internal fun DashboardCategory.icon(): ImageVector =
    when (this) {
        DashboardCategory.Lights -> Icons.Default.Lightbulb
        DashboardCategory.Climate -> Icons.Default.Thermostat
        DashboardCategory.Blinds -> Icons.Default.Blinds
        DashboardCategory.Security -> Icons.Default.Lock
        DashboardCategory.Switches -> Icons.Default.ToggleOn
    }

private fun DashboardAttentionCategory.icon(): ImageVector =
    when (this) {
        DashboardAttentionCategory.Moisture -> Icons.Default.WaterDrop
        DashboardAttentionCategory.LowBattery -> Icons.Default.Battery2Bar
        else -> Icons.Default.Warning
    }

private fun DashboardAttentionCategory.label(): String =
    when (this) {
        DashboardAttentionCategory.Smoke -> "Smoke detected"
        DashboardAttentionCategory.Gas -> "Gas detected"
        DashboardAttentionCategory.Moisture -> "Leak detected"
        DashboardAttentionCategory.LowBattery -> "Battery low"
        DashboardAttentionCategory.Safety -> "Safety alert"
    }

private fun DashboardNavigationEntryUiState.icon(): ImageVector =
    when (route.kind) {
        DashboardRouteKind.Home -> Icons.Default.Home
        DashboardRouteKind.Room -> roomIcon(icon)
        DashboardRouteKind.Category ->
            DashboardCategory.entries.firstOrNull { it.name == route.id }?.icon()
                ?: Icons.Default.Dashboard
        DashboardRouteKind.Custom -> dashboardIcon(icon)
    }

/** Home Assistant area icons (`mdi:…`) to the closest Material icon. */
internal fun roomIcon(mdi: String?): ImageVector =
    when (mdi?.removePrefix("mdi:")) {
        "sofa" -> Icons.Default.Weekend
        "bed" -> Icons.Default.Bed
        "silverware-fork-knife", "stove" -> Icons.Default.Restaurant
        "shower" -> Icons.Default.Shower
        "toilet" -> Icons.Default.Wc
        "car" -> Icons.Default.DirectionsCar
        "office-building" -> Icons.Default.Business
        "tree", "flower", "sprout", "balcony" -> Icons.Default.Park
        "door", "door-open", "door-closed" -> Icons.Default.DoorFront
        "fridge", "fridge-outline", "countertop" -> Icons.Default.Kitchen
        "garage", "garage-variant" -> Icons.Default.Garage
        "desk", "laptop", "monitor" -> Icons.Default.Computer
        "baby", "baby-carriage", "teddy-bear" -> Icons.Default.ChildCare
        "washing-machine" -> Icons.Default.LocalLaundryService
        "stairs" -> Icons.Default.Stairs
        "dumbbell" -> Icons.Default.FitnessCenter
        "television", "tv" -> Icons.Default.Tv
        else -> Icons.Default.Home
    }

/** Custom dashboard icon keys are shared with iOS (SF Symbol names); Android shows the closest Material icon. */
internal val dashboardIconKeys =
    listOf(
        "rectangle.grid.2x2",
        "sun.max",
        "moon",
        "sofa",
        "bed.double",
        "fork.knife",
        "tv",
        "car",
        "leaf",
        "bolt",
        "shield",
        "figure.child",
    )

internal fun dashboardIcon(key: String?): ImageVector =
    when (key) {
        "sun.max" -> Icons.Default.LightMode
        "moon" -> Icons.Default.Bedtime
        "sofa" -> Icons.Default.Weekend
        "bed.double" -> Icons.Default.Bed
        "fork.knife" -> Icons.Default.Restaurant
        "tv" -> Icons.Default.Tv
        "car" -> Icons.Default.DirectionsCar
        "leaf" -> Icons.Default.Eco
        "bolt" -> Icons.Default.Bolt
        "shield" -> Icons.Default.Shield
        "figure.child" -> Icons.Default.ChildCare
        else -> Icons.Default.Dashboard
    }

private fun plural(
    count: Int,
    noun: String,
): String = "$count $noun${if (count == 1) "" else "s"}"

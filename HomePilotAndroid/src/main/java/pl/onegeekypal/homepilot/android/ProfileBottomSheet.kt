package pl.onegeekypal.homepilot.android

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.CalendarViewDay
import androidx.compose.material.icons.filled.CalendarViewMonth
import androidx.compose.material.icons.filled.CalendarViewWeek
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import coil.compose.SubcomposeAsyncImage
import pl.onegeekypal.homepilot.auth.AuthViewModel
import pl.onegeekypal.homepilot.background.BackgroundViewModel
import pl.onegeekypal.homepilot.dashboard.DashboardViewModel
import pl.onegeekypal.homepilot.discovery.DiscoveryViewModel
import pl.onegeekypal.homepilot.homeassistant.dataModels.ConnectionState
import pl.onegeekypal.homepilot.homeassistant.presentation.HomeAssistantViewModel
import pl.onegeekypal.homepilot.mainTabs.agenda.AgendaPreferences
import pl.onegeekypal.homepilot.mainTabs.agenda.AgendaSettingsViewModel
import pl.onegeekypal.homepilot.mainTabs.agenda.CalendarViewMode
import pl.onegeekypal.homepilot.profile.ProfileViewModel

// ── Avatar helpers ────────────────────────────────────────────────────────────

@Composable
private fun InitialsOrIcon(
    initials: String,
    size: Dp,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier
                .size(size)
                .background(
                    if (initials.isEmpty()) {
                        MaterialTheme.colorScheme.surfaceVariant
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    CircleShape,
                ),
    ) {
        if (initials.isEmpty()) {
            Icon(
                imageVector = Icons.Default.Person,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(size * 0.55f),
            )
        } else {
            Text(
                text = initials,
                color = MaterialTheme.colorScheme.onPrimary,
                fontSize = (size.value * 0.36f).sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
        }
    }
}

// ── Avatar ────────────────────────────────────────────────────────────────────

/**
 * Circular avatar composable. Loads [imageUrl] via Coil when provided; falls back to
 * initials derived from [name] on a filled circle, or a generic person icon when no
 * name is available.
 */
@Composable
fun UserAvatarView(
    name: String?,
    modifier: Modifier = Modifier,
    imageUrl: String? = null,
    size: Dp = 44.dp,
) {
    val initials =
        remember(name) {
            if (name.isNullOrBlank()) return@remember ""
            val parts = name.trim().split(" ")
            if (parts.size >= 2) {
                "${parts[0].first()}${parts[1].first()}".uppercase()
            } else {
                name.take(2).uppercase()
            }
        }

    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .size(size)
                .clip(CircleShape),
    ) {
        if (imageUrl != null) {
            SubcomposeAsyncImage(
                model = imageUrl,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier =
                    Modifier
                        .size(size)
                        .clip(CircleShape),
                loading = { InitialsOrIcon(initials, size) },
                error = { InitialsOrIcon(initials, size) },
            )
        } else {
            InitialsOrIcon(initials, size)
        }
    }
}

// ── Profile bottom sheet ──────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileBottomSheet(
    profileViewModel: ProfileViewModel,
    homeAssistantViewModel: HomeAssistantViewModel,
    discoveryViewModel: DiscoveryViewModel,
    appViewModel: AuthViewModel,
    dashboardViewModel: DashboardViewModel,
    backgroundViewModel: BackgroundViewModel,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val currentUser by profileViewModel.currentUser.collectAsState()
    val personState by profileViewModel.personState.collectAsState()
    val isLoading by profileViewModel.isLoading.collectAsState()
    val isConfigured by homeAssistantViewModel.isConfigured.collectAsState()
    val connectionState by homeAssistantViewModel.connectionState.collectAsState()
    val dashboardPage by dashboardViewModel.pageState.collectAsState()
    val scope = rememberCoroutineScope()

    var showLogoutDialog by remember { mutableStateOf(false) }
    var showDiscovery by remember { mutableStateOf(false) }
    var showLicences by remember { mutableStateOf(false) }
    val agendaSettingsViewModel = remember { AgendaSettingsViewModel() }
    val agendaPrefs by agendaSettingsViewModel.preferences.collectAsState()
    val backgroundState by backgroundViewModel.state.collectAsState()

    // A connection change ends layout editing, so unfinished edits are saved or discarded first.
    var pendingConnectionChange by remember { mutableStateOf<(() -> Unit)?>(null) }

    fun requestConnectionChange(action: () -> Unit) {
        if (!dashboardPage.isEditing) action() else pendingConnectionChange = action
    }

    pendingConnectionChange?.let { action ->
        DashboardEditExitDialog(
            viewModel = dashboardViewModel,
            message = "Finish dashboard editing before changing connection.",
            onContinue = {
                pendingConnectionChange = null
                action()
            },
            onDismiss = { pendingConnectionChange = null },
        )
    }

    // ── Logout confirmation ────────────────────────────────────────────────
    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("Sign out of this connection?") },
            text = {
                Text(
                    "Removes this connection's sign-in from this device and attempts server revocation. Other saved connections and local layouts are retained.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        profileViewModel.clearProfile()
                        appViewModel.logout()
                        showLogoutDialog = false
                        onDismiss()
                    },
                    colors =
                        ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                ) { Text("Sign out") }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) { Text("Cancel") }
            },
        )
    }

    // ── Discovery sheet ────────────────────────────────────────────────────
    if (showDiscovery) {
        DiscoveryBottomSheet(
            discoveryViewModel = discoveryViewModel,
            appViewModel = appViewModel,
            onDismiss = { showDiscovery = false },
        )
    }

    // ── Open source licences ───────────────────────────────────────────────
    if (showLicences) {
        OpenSourceLicencesSheet(onDismiss = { showLicences = false })
    }

    // ── Main sheet ─────────────────────────────────────────────────────────
    ModalBottomSheet(
        onDismissRequest = { onDismiss() },
        sheetState = sheetState,
    ) {
        SheetSystemBarIcons()
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 32.dp)
                    .testTag("profileSheetList"),
            verticalArrangement = Arrangement.spacedBy(Space.x16),
        ) {
            item {
                // ── User identity ────────────────────────────────────────
                if (isLoading && currentUser == null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(Space.x12),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(44.dp))
                        Text(
                            "Loading profile…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else if (currentUser != null) {
                    val user = currentUser!!
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(Space.x16),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        UserAvatarView(name = user.name, imageUrl = profileViewModel.avatarUrl, size = 64.dp)

                        Column(verticalArrangement = Arrangement.spacedBy(Space.x4)) {
                            Text(
                                text = user.name,
                                style = MaterialTheme.typography.titleMedium,
                            )

                            // Role / MFA badges
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (user.isOwner) {
                                    SmallBadge("Owner", MaterialTheme.colorScheme.tertiary)
                                }
                                if (user.isAdmin) {
                                    SmallBadge("Admin", MaterialTheme.colorScheme.primary)
                                }
                                if (user.mfaModules.any { it.enabled }) {
                                    SmallBadge("2FA", HomePilotTheme.colors.secure.glyph)
                                }
                            }

                            // Presence
                            personState?.let { ps ->
                                val label =
                                    when (ps.presenceState) {
                                        "home" -> "● Home"
                                        "not_home" -> "○ Away"
                                        else -> "○ ${ps.presenceState.replace('_', ' ')}"
                                    }
                                val color =
                                    // Presence has no colour of its own (DESIGN.md): text, quieter when away.
                                    if (ps.presenceState == "home") {
                                        HomePilotTheme.colors.text
                                    } else {
                                        HomePilotTheme.colors.textSecondary
                                    }
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = color,
                                )
                            }

                            // Auth provider
                            user.credentials.firstOrNull()?.let { cred ->
                                Text(
                                    text =
                                        cred.authProviderType
                                            .replace('_', ' ')
                                            .replaceFirstChar { it.uppercaseChar() },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(Space.x12),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        UserAvatarView(name = null, size = 44.dp)
                        Text(
                            "Not signed in",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item { HorizontalDivider() }

            item { ConnectionsPanel(appViewModel, ::requestConnectionChange) { showDiscovery = true } }

            backgroundSettingsItems(backgroundState, backgroundViewModel)

            item { HorizontalDivider() }

            // ── Agenda settings ───────────────────────────────────────────────
            item {
                Text(
                    text = "AGENDA",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }

            item {
                AgendaViewModePreferenceRow(
                    prefs = agendaPrefs,
                    onSelectDefault = { agendaSettingsViewModel.setDefaultViewMode(it) },
                    onPersist = { agendaSettingsViewModel.setPersistViewMode() },
                )
            }

            item {
                AgendaShowTodosPreferenceRow(
                    prefs = agendaPrefs,
                    onSelectDefault = { agendaSettingsViewModel.setDefaultShowTodos(it) },
                    onPersist = { agendaSettingsViewModel.setPersistShowTodos() },
                )
            }

            item { HorizontalDivider() }

            item {
                // ── Home Assistant connection ────────────────────────────
                Text(
                    text = "HOME ASSISTANT",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }

            if (isConfigured) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Space.x8),
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text("Integration connected", style = MaterialTheme.typography.bodyLarge)
                    }
                }

                item {
                    val statusText =
                        when (connectionState) {
                            is ConnectionState.Connected -> "Connected"
                            is ConnectionState.Connecting -> "Connecting…"
                            is ConnectionState.DataLoading -> "Loading data…"
                            is ConnectionState.Error -> "Connection error"
                            else -> "Disconnected"
                        }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            "Status",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(statusText, style = MaterialTheme.typography.bodyMedium)
                    }
                }

                item {
                    OutlinedButton(
                        onClick = { homeAssistantViewModel.restartSession() },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Reconnect") }
                }

                item {
                    OutlinedButton(
                        onClick = { requestConnectionChange { showDiscovery = true } },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Reconfigure") }
                }

                item {
                    Button(
                        onClick = { requestConnectionChange { showLogoutDialog = true } },
                        modifier = Modifier.fillMaxWidth(),
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            ),
                    ) { Text("Sign out") }
                }
            } else {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Space.x8),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            "Not configured",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                item {
                    Button(
                        onClick = { showDiscovery = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Set Up Home Assistant") }
                }
            }

            item { HorizontalDivider() }

            aboutItems(onOpenLicences = { showLicences = true })

            item { Spacer(Modifier.height(Space.x8)) }
        }
    }
}

// ── Agenda preference rows ────────────────────────────────────────────────────

private val viewModeOptions: List<Triple<CalendarViewMode, String, androidx.compose.ui.graphics.vector.ImageVector>>
    @Composable get() =
        listOf(
            Triple(CalendarViewMode.SINGLE_DAY, "Day", Icons.Default.CalendarViewDay),
            Triple(CalendarViewMode.WEEK, "Week", Icons.Default.CalendarViewWeek),
            Triple(CalendarViewMode.MONTH, "Month", Icons.Default.CalendarViewMonth),
            Triple(CalendarViewMode.YEAR, "Year", Icons.Default.DateRange),
            Triple(CalendarViewMode.AGENDA, "Agenda", Icons.AutoMirrored.Filled.FormatListBulleted),
        )

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AgendaViewModePreferenceRow(
    prefs: AgendaPreferences,
    onSelectDefault: (String) -> Unit,
    onPersist: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel =
        if (prefs.persistViewMode) {
            "Remember last"
        } else {
            viewModeOptions.firstOrNull { it.first.name == prefs.defaultViewModeKey }?.second ?: "Day"
        }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text("Default view", style = MaterialTheme.typography.bodyMedium)
        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
            OutlinedButton(
                onClick = {},
                modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
            ) {
                Text(selectedLabel, style = MaterialTheme.typography.bodySmall)
                ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
            }
            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                viewModeOptions.forEach { (mode, label, _) ->
                    DropdownMenuItem(
                        text = { Text(label) },
                        onClick = {
                            onSelectDefault(mode.name)
                            expanded = false
                        },
                    )
                }
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text("Remember last") },
                    leadingIcon = {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    onClick = {
                        onPersist()
                        expanded = false
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AgendaShowTodosPreferenceRow(
    prefs: AgendaPreferences,
    onSelectDefault: (Boolean) -> Unit,
    onPersist: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel =
        when {
            prefs.persistShowTodos -> "Remember last"
            prefs.defaultShowTodos -> "Always on"
            else -> "Always off"
        }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text("Show To-Dos", style = MaterialTheme.typography.bodyMedium)
        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
            OutlinedButton(
                onClick = {},
                modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
            ) {
                Text(selectedLabel, style = MaterialTheme.typography.bodySmall)
                ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
            }
            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                DropdownMenuItem(text = { Text("Always on") }, onClick = {
                    onSelectDefault(true)
                    expanded = false
                })
                DropdownMenuItem(text = { Text("Always off") }, onClick = {
                    onSelectDefault(false)
                    expanded = false
                })
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text("Remember last") },
                    leadingIcon = {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    onClick = {
                        onPersist()
                        expanded = false
                    },
                )
            }
        }
    }
}

// ── Badge composable ──────────────────────────────────────────────────────────

@Composable
private fun SmallBadge(
    label: String,
    color: Color,
) {
    Box(
        modifier =
            Modifier
                .clip(Radius.pill)
                .background(color.copy(alpha = 0.12f))
                .padding(horizontal = Space.x8, vertical = 3.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = color,
        )
    }
}

/**
 * The sheet has its own window and picks the bar icon colour only when it opens, so follow
 * the theme here: Appearance can change while this sheet is showing.
 */
@Composable
internal fun SheetSystemBarIcons() {
    val view = LocalView.current
    val light = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    SideEffect {
        val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = light
            isAppearanceLightNavigationBars = light
        }
    }
}

package pl.onegeekypal.homepilot.android

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import pl.onegeekypal.homepilot.dashboard.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DashboardCardCatalogSheet(
    containerId: String,
    viewModel: DashboardViewModel,
    onAdded: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val editor by viewModel.editorState.collectAsState()
    val ui by viewModel.uiState.collectAsState()
    val scope = rememberCoroutineScope()
    var route by remember { mutableStateOf("picker") }
    var search by remember { mutableStateOf("") }
    var advanced by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(emptySet<String>()) }
    var selectedEntry by remember { mutableStateOf<DashboardCardRecipe?>(null) }
    var draft by remember { mutableStateOf<DashboardCardDraft?>(null) }
    var configuring by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }
    val target = ui.allContainers.firstOrNull { it.id == containerId }
    val candidates =
        editor.catalogCandidates.filter {
            (advanced || !it.isAdvanced) &&
                (
                    search.isEmpty() ||
                        it.title.contains(search, true) ||
                        it.entityId.contains(search, true) ||
                        it.deviceName?.contains(search, true) == true ||
                        it.areaName?.contains(search, true) == true
                )
        }
    val roomNames =
        candidates
            .map { it.areaName ?: "Unassigned" }
            .distinct()
            .sortedWith(compareBy<String> { it == "Unassigned" }.thenBy { it })
    val hasRoom =
        target != null && (target.cardCapacity == null || target.cards.size + selectedIds.size <= target.cardCapacity!!)

    fun back() {
        if (configuring) {
            configuring = false
        } else if (route == "gallerySources" || route == "galleryDevices") {
            route = "gallery"
            selectedEntry = null
        } else {
            route = "picker"
            selectedIds = emptySet()
        }
        search = ""
    }
    BackHandler(configuring || route != "picker") { back() }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            if (configuring || route != "picker") TextButton(onClick = { back() }) { Text("Back") }
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
        if (configuring && draft != null) {
            DashboardCardConfiguration(containerId, "", draft!!, { draft = it }, viewModel, onAdded)
        } else {
            LazyColumn(
                Modifier.fillMaxWidth().testTag("dashboardCardCatalog"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    Text(
                        when (route) {
                            "home" -> "Your Home"
                            "gallery", "gallerySources", "galleryDevices" -> "Card Gallery"
                            else -> "Add Cards"
                        },
                        style = MaterialTheme.typography.headlineSmall,
                    )
                }
                if (editor.registryLoading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                editor.registryError?.let { error ->
                    item {
                        Text(error)
                        TextButton({ viewModel.refreshCardSources() }) { Text("Retry refresh") }
                    }
                }
                if (draft != null) item { TextButton({ configuring = true }) { Text("Resume Customization") } }
                if (route != "picker") {
                    item {
                        OutlinedTextField(
                            search,
                            { search = it },
                            label = { Text(if (route == "gallery") "Search card types" else "Search your home") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                when (route) {
                    "picker" -> {
                        item {
                            OutlinedButton(
                                onClick = { route = "home" },
                                modifier = Modifier.fillMaxWidth().testTag("dashboardCatalogRoute_home"),
                            ) { Text("Your Home") }
                        }
                        item { Text("Pick entities or devices, then add the recommended cards or customize one.") }
                        item {
                            OutlinedButton(
                                onClick = { route = "gallery" },
                                modifier = Modifier.fillMaxWidth().testTag("dashboardCatalogRoute_gallery"),
                            ) { Text("Card Gallery") }
                        }
                        item { Text("Choose a presentation first, then connect it to your home.") }
                    }

                    "home" -> {
                        item {
                            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                Checkbox(advanced, { advanced = it })
                                Text("Include diagnostic entities")
                            }
                        }
                        item { Text("Devices", style = MaterialTheme.typography.titleMedium) }
                        items(
                            editor.devices.filter { search.isEmpty() || it.title.contains(search, true) },
                            key = { "device-${it.id}" },
                        ) { device ->
                            TextButton({
                                draft =
                                    DashboardCardCatalog
                                        .newDraft(DashboardCardContentType.DeviceOverview)
                                        .choosingDevice(device, editor.catalogCandidates)
                                configuring = true
                            }) { Text(device.title) }
                        }
                        roomNames.forEach { room ->
                            item(key = "room-$room") { Text(room, style = MaterialTheme.typography.titleMedium) }
                            items(
                                candidates.filter { (it.areaName ?: "Unassigned") == room && !it.isGroup },
                                key = { "entity-${it.entityId}" },
                            ) { candidate ->
                                val recommendation = DashboardCardComposer.recommendations(candidate).first()
                                Row(
                                    Modifier.fillMaxWidth(),
                                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                                ) {
                                    Checkbox(
                                        candidate.entityId in selectedIds,
                                        {
                                            selectedIds =
                                                if (candidate.entityId in selectedIds) {
                                                    selectedIds - candidate.entityId
                                                } else {
                                                    selectedIds + candidate.entityId
                                                }
                                        },
                                    )
                                    Column(Modifier.weight(1f)) {
                                        Text(candidate.title)
                                        Text(
                                            buildString {
                                                append(candidate.entityId)
                                                if (candidate.entityId in
                                                    editor.usedEntityIds
                                                ) {
                                                    append(" · On dashboard")
                                                }
                                                if (!candidate.isAvailable) append(" · Unavailable")
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                        )
                                        Text(
                                            "Recommended: ${recommendation.recipe.title} · ${recommendation.reason}",
                                            style = MaterialTheme.typography.bodySmall,
                                        )
                                    }
                                    TextButton({
                                        draft =
                                            DashboardCardComposer.draftFor(
                                                DashboardCardComposer.recommended(candidate),
                                                candidate,
                                            )
                                        configuring = true
                                    }) { Text("Customize") }
                                }
                            }
                        }
                        item {
                            Button(
                                onClick = {
                                    val drafts =
                                        editor.catalogCandidates
                                            .filter { it.entityId in selectedIds }
                                            .map {
                                                DashboardCardComposer.draftFor(
                                                    DashboardCardComposer.recommended(it),
                                                    it,
                                                )
                                            }
                                    saving = true
                                    saveError = null
                                    scope.launch {
                                        try {
                                            viewModel
                                                .saveConfiguredCards(
                                                    containerId,
                                                    drafts,
                                                )?.firstOrNull()
                                                ?.let(onAdded)
                                                ?: run {
                                                    saveError =
                                                        viewModel.editorState.value.error ?: "Cards could not be added"
                                                }
                                        } finally {
                                            saving = false
                                        }
                                    }
                                },
                                enabled = selectedIds.isNotEmpty() && hasRoom && !saving,
                                modifier = Modifier.fillMaxWidth().testTag("dashboardConfirmAddCards"),
                            ) { Text("Add ${selectedIds.size} Recommended Cards") }
                        }
                        if (selectedIds.size == 1) {
                            item {
                                TextButton({
                                    val candidate = editor.catalogCandidates.first { it.entityId in selectedIds }
                                    draft =
                                        DashboardCardComposer.draftFor(
                                            DashboardCardComposer.recommended(candidate),
                                            candidate,
                                        )
                                    configuring = true
                                }) { Text("Customize Selected") }
                            }
                        }
                        if (!hasRoom) {
                            item {
                                Text(
                                    "The destination block does not have enough space.",
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }

                    "gallery" -> {
                        DashboardCardCatalog.archetypes.forEach { archetype ->
                            val recipes =
                                DashboardCardCatalog.recipes.filter { recipe ->
                                    recipe.archetype == archetype &&
                                        (
                                            search.isEmpty() ||
                                                recipe.title.contains(search, true) ||
                                                recipe.keywords.any { it.contains(search, true) }
                                        )
                                }
                            if (recipes.isNotEmpty()) {
                                item(key = "archetype-${archetype.name}") {
                                    Column {
                                        Text(
                                            archetype.title,
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                        Text(
                                            archetype.description,
                                            style = MaterialTheme.typography.bodySmall,
                                        )
                                    }
                                }
                                items(recipes, key = { it.id }) { recipe ->
                                    OutlinedButton({
                                        selectedEntry = recipe
                                        when (recipe.family) {
                                            DashboardCardContentType.DeviceOverview -> route = "galleryDevices"
                                            DashboardCardContentType.EntitiesList,
                                            DashboardCardContentType.GroupControl,
                                            -> {
                                                draft = DashboardCardComposer.draftFor(recipe)
                                                configuring = true
                                            }
                                            else -> route = "gallerySources"
                                        }
                                        search = ""
                                    }, Modifier.fillMaxWidth().testTag("dashboardCatalog_${recipe.id}")) {
                                        Column {
                                            Text(recipe.title)
                                            Text(recipe.description, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    "galleryDevices" -> {
                        items(
                            editor.devices.filter { search.isEmpty() || it.title.contains(search, true) },
                            key = { it.id },
                        ) { device ->
                            OutlinedButton({
                                draft =
                                    DashboardCardCatalog
                                        .newDraft(DashboardCardContentType.DeviceOverview)
                                        .choosingDevice(device, editor.catalogCandidates)
                                configuring = true
                            }) { Text(device.title) }
                        }
                    }

                    else -> {
                        item {
                            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                Checkbox(advanced, { advanced = it })
                                Text("Include diagnostic entities")
                            }
                        }
                        selectedEntry?.let { entry ->
                            items(
                                candidates.filter { DashboardCardComposer.compatible(entry, it) },
                                key = { it.entityId },
                            ) { candidate ->
                                OutlinedButton({
                                    draft = DashboardCardComposer.draftFor(entry, candidate)
                                    configuring = true
                                }, Modifier.fillMaxWidth()) {
                                    Column {
                                        Text(candidate.title)
                                        Text(
                                            "${candidate.entityId} · ${candidate.areaName ?: "Unassigned"}",
                                            style = MaterialTheme.typography.bodySmall,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                saveError?.let { item { Text(it, color = MaterialTheme.colorScheme.error) } }
            }
        }
    }
}

@Composable
internal fun DashboardCardConfiguration(
    containerId: String,
    itemId: String,
    draft: DashboardCardDraft,
    onChange: (DashboardCardDraft) -> Unit,
    viewModel: DashboardViewModel,
    onSaved: (String) -> Unit,
) {
    val editor by viewModel.editorState.collectAsState()
    val ui by viewModel.uiState.collectAsState()
    val scope = rememberCoroutineScope()
    var advanced by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }
    val target = ui.allContainers.firstOrNull { it.id == containerId }
    val selection = draft.family in listOf(DashboardCardContentType.EntitiesList, DashboardCardContentType.GroupControl)
    val candidates =
        editor.catalogCandidates.filter {
            advanced ||
                !it.isAdvanced ||
                it.entityId in draft.memberIds ||
                it.entityId == draft.entityId
        }
    val error = viewModel.configurationError(draft, itemId)

    fun title(id: String) = editor.catalogCandidates.firstOrNull { it.entityId == id }?.title ?: "$id (unavailable)"
    LazyColumn(
        Modifier.fillMaxWidth().testTag("dashboardCardConfiguration"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { Text("Configure & Preview", style = MaterialTheme.typography.headlineSmall) }
        item {
            Row {
                Checkbox(advanced, { advanced = it })
                Text("Include diagnostic entities")
            }
        }
        if (draft.family == DashboardCardContentType.DeviceOverview) {
            item {
                CatalogChoice("Device", draft.deviceId, editor.devices.map { it.id to it.title }) { id ->
                    editor.devices.firstOrNull { it.id == id }?.let {
                        onChange(
                            draft.choosingDevice(it, editor.catalogCandidates),
                        )
                    }
                }
            }
        }
        if (selection) {
            item {
                CatalogChoice(
                    "Membership",
                    draft.mode.name,
                    listOf(
                        "Fixed" to "Fixed members",
                        "HomeAssistantGroup" to "Home Assistant group",
                        "Live" to "Live selection",
                    ),
                ) {
                    onChange(draft.withMode(DashboardSelectionMode.valueOf(it)))
                }
            }
        }
        if (!selection || draft.mode == DashboardSelectionMode.HomeAssistantGroup) {
            item {
                val sources =
                    candidates.filter {
                        when {
                            draft.family == DashboardCardContentType.DeviceOverview -> it.deviceId == draft.deviceId
                            draft.family == DashboardCardContentType.Gauge -> it.numeric
                            selection ->
                                it.isGroup &&
                                    (draft.family != DashboardCardContentType.GroupControl || it.canToggle)
                            else -> true
                        }
                    }
                CatalogChoice(
                    if (draft.family ==
                        DashboardCardContentType.DeviceOverview
                    ) {
                        "Primary entity"
                    } else {
                        "Entity"
                    },
                    draft.entityId,
                    sources.map { it.entityId to it.title } +
                        if (draft.entityId.isNotEmpty() &&
                            sources.none { it.entityId == draft.entityId }
                        ) {
                            listOf(draft.entityId to title(draft.entityId))
                        } else {
                            emptyList()
                        },
                ) { id ->
                    candidates.firstOrNull { it.entityId == id }?.let { onChange(draft.choosingEntity(it)) }
                }
            }
        }
        if (selection && draft.mode == DashboardSelectionMode.Live) {
            item {
                Text(
                    "Live selection automatically includes future matching entities. No Home Assistant helper is created.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            item {
                CatalogChoice(
                    "Area",
                    draft.areaId,
                    listOf("" to "All areas") +
                        editor.areas.map {
                            it.id to it.name
                        },
                ) { onChange(draft.withArea(it)) }
            }
            item {
                CatalogChoice(
                    "Device type",
                    draft.deviceType,
                    listOf("" to "All types") + DashboardCardCatalog.deviceTypes.map { it to it },
                ) { onChange(draft.withDeviceType(it)) }
            }
            item { Text("Exclude from live selection") }
            items(
                candidates.filter {
                    !it.isAdvanced &&
                        !it.isGroup &&
                        (draft.areaId.isEmpty() || it.areaId == draft.areaId) &&
                        (draft.deviceType.isEmpty() || it.deviceType == draft.deviceType)
                },
                key = { "exclude-${it.entityId}" },
            ) { candidate ->
                Row {
                    Checkbox(
                        candidate.entityId in draft.excludedIds,
                        { onChange(draft.toggleExclusion(candidate.entityId)) },
                    )
                    Text(candidate.title)
                }
            }
        }
        if (draft.family == DashboardCardContentType.DeviceOverview ||
            (selection && draft.mode == DashboardSelectionMode.Fixed)
        ) {
            item { Text("Members (display order)") }
            items(draft.memberIds, key = { "member-$it" }) { id ->
                Column {
                    Text(title(id))
                    Row {
                        TextButton({ onChange(draft.moveMember(id, true)) }) { Text("Earlier") }
                        TextButton({ onChange(draft.moveMember(id, false)) }) { Text("Later") }
                        TextButton({ onChange(draft.toggleMember(id)) }) { Text("Remove") }
                    }
                }
            }
            items(
                candidates.filter {
                    it.entityId !in draft.memberIds &&
                        (
                            draft.family != DashboardCardContentType.DeviceOverview ||
                                (it.deviceId == draft.deviceId && it.entityId != draft.entityId)
                        ) &&
                        (draft.family != DashboardCardContentType.GroupControl || it.canToggle)
                },
                key = { "add-${it.entityId}" },
            ) { candidate ->
                TextButton({ onChange(draft.toggleMember(candidate.entityId)) }) { Text("Add ${candidate.title}") }
            }
        }
        if (draft.family == DashboardCardContentType.Entity) {
            item {
                CatalogChoice(
                    "Presentation",
                    draft.variant.name,
                    viewModel.entityVariants(draft.entityId).map {
                        it.name to
                            it.name
                    },
                ) { onChange(draft.withVariant(CardVariant.valueOf(it))) }
            }
        }
        if (draft.family == DashboardCardContentType.Gauge) {
            item { OutlinedTextField(draft.minimum, { onChange(draft.withMinimum(it)) }, label = { Text("Minimum") }) }
            item { OutlinedTextField(draft.maximum, { onChange(draft.withMaximum(it)) }, label = { Text("Maximum") }) }
            item {
                OutlinedTextField(
                    draft.warning,
                    { onChange(draft.withWarning(it)) },
                    label = { Text("Warning from (optional)") },
                )
            }
            item {
                OutlinedTextField(
                    draft.critical,
                    { onChange(draft.withCritical(it)) },
                    label = { Text("Critical from (optional)") },
                )
            }
        }
        item { OutlinedTextField(draft.title, { onChange(draft.withTitle(it)) }, label = { Text("Name (optional)") }) }
        item {
            Row {
                Checkbox(draft.showName, { onChange(draft.withShowName(it)) })
                Text("Show name")
            }
        }
        item {
            Row {
                Checkbox(draft.showState, { onChange(draft.withShowState(it)) })
                Text("Show state")
            }
        }
        item {
            Text("Preview", style = MaterialTheme.typography.titleMedium)
            viewModel.previewCard(draft)?.let { preview ->
                target?.let { block ->
                    DashboardCardFrame(
                        preview,
                        block.cardSize,
                    ) { DashboardCardFace(preview, block.cardSize, true, viewModel) }
                    Text(
                        "Destination ${block.cardSize.name} size. Controls disabled.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
        if (selection) {
            item {
                Text("Matching entities: " + viewModel.configurationMembers(draft).joinToString { title(it) })
            }
        }
        if (error != null) item { Text(error, color = MaterialTheme.colorScheme.error) }
        if (saveError != null) item { Text(saveError!!, color = MaterialTheme.colorScheme.error) }
        if (target == null ||
            (itemId.isEmpty() && target.isCardCapacityReached)
        ) {
            item {
                Text(
                    if (target ==
                        null
                    ) {
                        "Destination block no longer exists"
                    } else {
                        "Destination block is full"
                    },
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
        item {
            Button(
                {
                    saving = true
                    scope.launch {
                        try {
                            val id = viewModel.saveConfiguredCard(containerId, itemId, draft)
                            if (id !=
                                null
                            ) {
                                onSaved(id)
                            } else {
                                saveError =
                                    viewModel.editorState.value.error ?: "Card could not be saved"
                            }
                        } finally {
                            saving = false
                        }
                    }
                },
                enabled =
                    !saving &&
                        error == null &&
                        target != null &&
                        (itemId.isNotEmpty() || !target.isCardCapacityReached),
                modifier = Modifier.testTag("dashboardConfirmAddCard"),
            ) {
                Text(if (itemId.isEmpty()) "Add Card" else "Save Card")
            }
        }
    }
}

@Composable
private fun CatalogChoice(
    label: String,
    value: String,
    choices: List<Pair<String, String>>,
    onSelect: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(
            { expanded = true },
        ) { Text("$label: ${choices.firstOrNull { it.first == value }?.second ?: "Choose"}") }
        DropdownMenu(expanded, { expanded = false }) {
            choices.forEach { (id, name) ->
                DropdownMenuItem(text = { Text(name) }, onClick = {
                    onSelect(id)
                    expanded =
                        false
                })
            }
        }
    }
}

package pl.onegeekypal.homepurser.android

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pl.onegeekypal.homepurser.licences.ThirdPartyNotice
import pl.onegeekypal.homepurser.licences.ThirdPartyNotices

/** Profile → About: the app version and the way to the open source licences. */
fun LazyListScope.aboutItems(onOpenLicences: () -> Unit) {
    item {
        Text(
            text = "ABOUT",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary,
        )
    }
    item {
        val context = LocalContext.current
        val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                stringResource(R.string.app_name),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(version.orEmpty(), style = MaterialTheme.typography.bodyMedium)
        }
    }
    item {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClick = onOpenLicences)
                    .minimumInteractiveComponentSize()
                    .testTag("openSourceLicencesButton"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Open source licences", style = MaterialTheme.typography.bodyMedium)
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpenSourceLicencesSheet(onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        SheetSystemBarIcons()
        OpenSourceLicences()
    }
}

/** The bundled third-party notices: a searchable list, then one component with its licence texts. */
@Composable
internal fun OpenSourceLicences() {
    val context = LocalContext.current
    val notices by produceState<List<ThirdPartyNotice>>(emptyList()) {
        value =
            withContext(Dispatchers.IO) {
                ThirdPartyNotices.forPlatform(context.readNoticeAsset("notices.json"), "android")
            }
    }
    var query by rememberSaveable { mutableStateOf("") }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    // Kept here so that going back returns to the same place in the list.
    val listState = rememberLazyListState()

    val selected = notices.firstOrNull { it.id == selectedId }
    if (selected == null) {
        LicenceList(notices, query, { query = it }, listState) { selectedId = it.id }
    } else {
        BackHandler { selectedId = null }
        LicenceDetail(selected) { selectedId = null }
    }
}

@Composable
private fun LicenceList(
    notices: List<ThirdPartyNotice>,
    query: String,
    onQueryChange: (String) -> Unit,
    listState: LazyListState,
    onSelect: (ThirdPartyNotice) -> Unit,
) {
    val shown = remember(notices, query) { notices.filter { it.matches(query) } }
    Column(Modifier.fillMaxSize().padding(horizontal = Space.x16)) {
        Text(
            "Open source licences",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() },
        )
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            label = { Text("Search by name or licence") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(vertical = Space.x8).testTag("licenceSearch"),
        )
        LazyColumn(state = listState, modifier = Modifier.testTag("licenceList")) {
            items(shown, key = { it.id }) { notice ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button) { onSelect(notice) }
                        .padding(vertical = Space.x12),
                ) {
                    Text(notice.name, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "${notice.version} · ${notice.licence}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                HorizontalDivider()
            }
            if (notices.isNotEmpty() && shown.isEmpty()) {
                item {
                    Text(
                        "No matches",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = Space.x16),
                    )
                }
            }
        }
    }
}

@Composable
private fun LicenceDetail(
    notice: ThirdPartyNotice,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val texts by produceState(emptyList<String>(), notice) {
        value = withContext(Dispatchers.IO) { notice.texts.map { context.readNoticeAsset("texts/$it") } }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = Space.x16)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text(
                notice.name,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
        }
        SelectionContainer {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(Space.x12),
                modifier = Modifier.testTag("licenceDetail"),
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(Space.x4)) {
                        val small = MaterialTheme.typography.bodySmall
                        Text("${notice.version} · ${notice.licence}", style = small)
                        notice.partOf?.let { Text("Part of $it", style = small) }
                        notice.copyright?.let { Text(it, style = small) }
                        Text(
                            buildAnnotatedString { withLink(LinkAnnotation.Url(notice.url)) { append(notice.url) } },
                            style = small,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        notice.remark?.let { Text(it, style = small) }
                    }
                }
                items(texts) { text ->
                    HorizontalDivider(Modifier.padding(bottom = Space.x12))
                    Text(text, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

/** The build adds `third-party/` to the assets, so paths are relative to that folder. */
private fun Context.readNoticeAsset(path: String): String = assets.open(path).bufferedReader().use { it.readText() }

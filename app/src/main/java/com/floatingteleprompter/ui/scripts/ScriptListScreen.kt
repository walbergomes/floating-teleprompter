package com.floatingteleprompter.ui.scripts

import android.content.ClipboardManager
import android.content.Context
import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.floatingteleprompter.R
import com.floatingteleprompter.domain.model.TeleprompterMode
import com.floatingteleprompter.importing.ImportResult
import com.floatingteleprompter.permissions.openOverlayPermissionSettings
import com.floatingteleprompter.ui.format.estimatedDuration
import com.floatingteleprompter.ui.theme.TeleprompterTheme

@Composable
fun ScriptListScreen(
    onNewScriptClick: () -> Unit,
    onScriptClick: (scriptId: Long) -> Unit,
    onStartFullScreen: (scriptId: Long) -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ScriptListViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val showOverlayPermissionDialog by viewModel.showOverlayPermissionDialog.collectAsStateWithLifecycle()
    val importResult by viewModel.importResult.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::importFile)
    }

    val emptyMessage = stringResource(R.string.import_empty)
    val tooLargeMessage = stringResource(R.string.import_too_large)
    val unreadableMessage = stringResource(R.string.import_unreadable)
    LaunchedEffect(importResult) {
        val result = importResult ?: return@LaunchedEffect
        viewModel.onImportResultHandled()
        when (result) {
            // Opens the new script in the editor for a review of its title and text.
            is ImportResult.Imported -> onScriptClick(result.scriptId)
            ImportResult.Empty -> snackbarHostState.showSnackbar(emptyMessage)
            ImportResult.TooLarge -> snackbarHostState.showSnackbar(tooLargeMessage)
            ImportResult.Unreadable -> snackbarHostState.showSnackbar(unreadableMessage)
        }
    }

    ScriptListContent(
        uiState = uiState,
        onNewScriptClick = onNewScriptClick,
        onScriptClick = onScriptClick,
        onStartTeleprompter = { scriptId, mode ->
            when (mode) {
                TeleprompterMode.FloatingWindow -> viewModel.startTeleprompter(scriptId)
                TeleprompterMode.FullScreen -> onStartFullScreen(scriptId)
            }
        },
        onSettingsClick = onSettingsClick,
        onQueryChange = viewModel::onQueryChange,
        onImportClipboard = { viewModel.importFromClipboard(context.clipboardText()) },
        onImportFile = { filePicker.launch(arrayOf("text/plain")) },
        snackbarHostState = snackbarHostState,
        modifier = modifier,
    )

    if (showOverlayPermissionDialog) {
        OverlayPermissionDialog(
            onOpenSettings = {
                viewModel.dismissOverlayPermissionDialog()
                context.openOverlayPermissionSettings()
            },
            onDismiss = viewModel::dismissOverlayPermissionDialog,
        )
    }
}

@Composable
fun ScriptListContent(
    uiState: ScriptListUiState,
    onNewScriptClick: () -> Unit,
    onScriptClick: (scriptId: Long) -> Unit,
    onStartTeleprompter: (scriptId: Long, mode: TeleprompterMode) -> Unit,
    onSettingsClick: () -> Unit,
    onQueryChange: (String) -> Unit,
    onImportClipboard: () -> Unit,
    onImportFile: () -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    var searching by rememberSaveable { mutableStateOf(false) }
    // Typed text lives here (TextField needs synchronous state); the ViewModel only filters with it.
    var query by rememberSaveable { mutableStateOf("") }
    val closeSearch = {
        searching = false
        query = ""
        onQueryChange("")
    }
    BackHandler(enabled = searching, onBack = closeSearch)
    // The script whose ▶ was tapped, while the user picks how to read it.
    var startSheetScriptId by rememberSaveable { mutableStateOf<Long?>(null) }
    startSheetScriptId?.let { scriptId ->
        StartModeSheet(
            onSelect = { mode -> onStartTeleprompter(scriptId, mode) },
            onDismiss = { startSheetScriptId = null },
        )
    }

    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            if (searching) {
                SearchHeader(
                    query = query,
                    onQueryChange = {
                        query = it
                        onQueryChange(it)
                    },
                    onClose = closeSearch,
                )
            } else {
                ListHeader(
                    onSearchClick = { searching = true },
                    onImportClipboard = onImportClipboard,
                    onImportFile = onImportFile,
                    onSettingsClick = onSettingsClick,
                )
            }
        },
        floatingActionButton = {
            if (!searching) {
                ExtendedFloatingActionButton(
                    onClick = onNewScriptClick,
                    icon = { Icon(painterResource(R.drawable.ic_add), contentDescription = null) },
                    text = { Text(stringResource(R.string.scripts_new)) },
                )
            }
        },
    ) { innerPadding ->
        when (uiState) {
            // Room answers in a few ms; showing a spinner would only flash on screen.
            ScriptListUiState.Loading -> Unit
            is ScriptListUiState.Loaded -> when {
                uiState.totalCount == 0 -> EmptyScripts(
                    modifier = Modifier
                        .padding(innerPadding)
                        .fillMaxSize(),
                )
                uiState.scripts.isEmpty() -> CenteredMessage(
                    text = stringResource(R.string.scripts_no_results),
                    modifier = Modifier
                        .padding(innerPadding)
                        .fillMaxSize(),
                )
                else -> ScriptList(
                    scripts = uiState.scripts,
                    totalCount = uiState.totalCount,
                    showCount = !searching,
                    onScriptClick = onScriptClick,
                    onStartTeleprompterClick = { startSheetScriptId = it },
                    contentPadding = innerPadding,
                )
            }
        }
    }
}

@Composable
private fun ListHeader(
    onSearchClick: () -> Unit,
    onImportClipboard: () -> Unit,
    onImportFile: () -> Unit,
    onSettingsClick: () -> Unit,
) {
    var importMenuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 24.dp, end = 12.dp, top = 16.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.scripts_title),
            style = MaterialTheme.typography.headlineLarge,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onSearchClick) {
            Icon(painterResource(R.drawable.ic_search), contentDescription = stringResource(R.string.scripts_search))
        }
        Box {
            IconButton(onClick = { importMenuOpen = true }) {
                Icon(painterResource(R.drawable.ic_import), contentDescription = stringResource(R.string.scripts_import))
            }
            DropdownMenu(expanded = importMenuOpen, onDismissRequest = { importMenuOpen = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.scripts_import_clipboard)) },
                    onClick = {
                        importMenuOpen = false
                        onImportClipboard()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.scripts_import_file)) },
                    onClick = {
                        importMenuOpen = false
                        onImportFile()
                    },
                )
            }
        }
        IconButton(onClick = onSettingsClick) {
            Icon(painterResource(R.drawable.ic_settings), contentDescription = stringResource(R.string.settings_title))
        }
    }
}

@Composable
private fun SearchHeader(query: String, onQueryChange: (String) -> Unit, onClose: () -> Unit) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onClose) {
            Icon(
                painter = painterResource(R.drawable.ic_arrow_back),
                contentDescription = stringResource(R.string.scripts_search_close),
            )
        }
        TextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text(stringResource(R.string.scripts_search_hint)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester),
        )
    }
}

@Composable
private fun ScriptList(
    scripts: List<ScriptListItem>,
    totalCount: Int,
    showCount: Boolean,
    onScriptClick: (scriptId: Long) -> Unit,
    onStartTeleprompterClick: (scriptId: Long) -> Unit,
    contentPadding: PaddingValues,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding(),
            // Extra room so the last row can scroll above the floating action button.
            bottom = contentPadding.calculateBottomPadding() + 88.dp,
        ),
    ) {
        if (showCount) {
            item(key = "count") {
                Text(
                    text = pluralStringResource(R.plurals.scripts_count, totalCount, totalCount),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 12.dp),
                )
            }
        }
        items(items = scripts, key = { it.id }) { script ->
            Column(modifier = Modifier.animateItem()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ScriptRow(
                    item = script,
                    onClick = { onScriptClick(script.id) },
                    onStartClick = { onStartTeleprompterClick(script.id) },
                )
            }
        }
    }
}

@Composable
private fun ScriptRow(
    item: ScriptListItem,
    onClick: () -> Unit,
    onStartClick: () -> Unit,
) {
    val context = LocalContext.current
    val edited = remember(item.updatedAt) { editedText(context, item.updatedAt) }
    val duration = if (item.estimatedSeconds > 0) estimatedDuration(item.estimatedSeconds) else null
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 24.dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = item.title.ifBlank { stringResource(R.string.script_untitled) },
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (item.preview.isNotEmpty()) {
                Text(
                    text = item.preview,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = listOfNotNull(duration, edited).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        OutlinedIconButton(
            onClick = onStartClick,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_play),
                contentDescription = stringResource(R.string.scripts_start_teleprompter),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

/** First clipboard item as text (Android shows its "pasted from" notice); null when there is none. */
private fun Context.clipboardText(): String? =
    getSystemService(ClipboardManager::class.java)?.primaryClip
        ?.takeIf { it.itemCount > 0 }
        ?.getItemAt(0)
        ?.coerceToText(this)
        ?.toString()

/** "editado hoje, 20:41", "editado ontem" or "editado 25 de nov." (the year only when it isn't this one). */
private fun editedText(context: Context, epochMillis: Long): String = when {
    DateUtils.isToday(epochMillis) -> context.getString(
        R.string.script_edited_today,
        DateUtils.formatDateTime(context, epochMillis, DateUtils.FORMAT_SHOW_TIME),
    )
    DateUtils.isToday(epochMillis + DateUtils.DAY_IN_MILLIS) -> context.getString(R.string.script_edited_yesterday)
    else -> context.getString(
        R.string.script_edited_on,
        DateUtils.formatDateTime(context, epochMillis, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH),
    )
}

@Composable
private fun OverlayPermissionDialog(
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.overlay_permission_dialog_title)) },
        text = { Text(stringResource(R.string.overlay_permission_dialog_message)) },
        confirmButton = {
            TextButton(onClick = onOpenSettings) {
                Text(stringResource(R.string.action_open_settings))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun EmptyScripts(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(horizontal = 32.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.scripts_empty_title),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.scripts_empty_message),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun CenteredMessage(text: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(horizontal = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ScriptListEmptyPreview() {
    TeleprompterTheme(dynamicColor = false) {
        ScriptListContent(
            uiState = ScriptListUiState.Loaded(emptyList()),
            onNewScriptClick = {},
            onScriptClick = {},
            onStartTeleprompter = { _, _ -> },
            onSettingsClick = {},
            onQueryChange = {},
            onImportClipboard = {},
            onImportFile = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ScriptListPreview() {
    TeleprompterTheme(dynamicColor = false) {
        ScriptListContent(
            uiState = ScriptListUiState.Loaded(
                listOf(
                    ScriptListItem(1, "Abertura do canal", "Fala, pessoal! Hoje eu vou mostrar como...", 0L, 120),
                    ScriptListItem(2, "", "Roteiro sem título com um texto bem longo para ver as reticências", 0L, 25),
                ),
            ),
            onNewScriptClick = {},
            onScriptClick = {},
            onStartTeleprompter = { _, _ -> },
            onSettingsClick = {},
            onQueryChange = {},
            onImportClipboard = {},
            onImportFile = {},
        )
    }
}

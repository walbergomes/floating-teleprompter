package com.floatingteleprompter.ui.scripts

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.floatingteleprompter.R
import com.floatingteleprompter.permissions.openOverlayPermissionSettings
import com.floatingteleprompter.ui.theme.TeleprompterTheme

@Composable
fun ScriptListScreen(
    onNewScriptClick: () -> Unit,
    onScriptClick: (scriptId: Long) -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ScriptListViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val showOverlayPermissionDialog by viewModel.showOverlayPermissionDialog.collectAsStateWithLifecycle()
    val context = LocalContext.current

    ScriptListContent(
        uiState = uiState,
        onNewScriptClick = onNewScriptClick,
        onScriptClick = onScriptClick,
        onStartTeleprompterClick = viewModel::startTeleprompter,
        onSettingsClick = onSettingsClick,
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScriptListContent(
    uiState: ScriptListUiState,
    onNewScriptClick: () -> Unit,
    onScriptClick: (scriptId: Long) -> Unit,
    onStartTeleprompterClick: (scriptId: Long) -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.scripts_title)) },
                actions = {
                    IconButton(onClick = onSettingsClick) {
                        Icon(
                            painter = painterResource(R.drawable.ic_settings),
                            contentDescription = stringResource(R.string.settings_title),
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onNewScriptClick,
                icon = { Icon(painterResource(R.drawable.ic_add), contentDescription = null) },
                text = { Text(stringResource(R.string.scripts_new)) },
            )
        },
    ) { innerPadding ->
        when (uiState) {
            // Room answers in a few ms; showing a spinner would only flash on screen.
            ScriptListUiState.Loading -> Unit
            is ScriptListUiState.Loaded ->
                if (uiState.scripts.isEmpty()) {
                    EmptyScripts(
                        modifier = Modifier
                            .padding(innerPadding)
                            .fillMaxSize(),
                    )
                } else {
                    ScriptList(
                        scripts = uiState.scripts,
                        onScriptClick = onScriptClick,
                        onStartTeleprompterClick = onStartTeleprompterClick,
                        contentPadding = innerPadding,
                    )
                }
        }
    }
}

@Composable
private fun ScriptList(
    scripts: List<ScriptListItem>,
    onScriptClick: (scriptId: Long) -> Unit,
    onStartTeleprompterClick: (scriptId: Long) -> Unit,
    contentPadding: PaddingValues,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            // Extra room so the last card can scroll above the floating action button.
            bottom = contentPadding.calculateBottomPadding() + 88.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(items = scripts, key = { it.id }) { script ->
            ScriptCard(
                item = script,
                onClick = { onScriptClick(script.id) },
                onStartClick = { onStartTeleprompterClick(script.id) },
                modifier = Modifier.animateItem(),
            )
        }
    }
}

@Composable
private fun ScriptCard(
    item: ScriptListItem,
    onClick: () -> Unit,
    onStartClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(onClick = onClick, modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 16.dp, top = 16.dp, bottom = 16.dp),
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
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = stringResource(R.string.script_updated_at, rememberFormattedDateTime(item.updatedAt)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FilledTonalIconButton(
                onClick = onStartClick,
                modifier = Modifier.padding(horizontal = 8.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_play),
                    contentDescription = stringResource(R.string.scripts_start_teleprompter),
                )
            }
        }
    }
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

/** Localized short date and time, e.g. "27 de nov. 17:56" (the year only appears if it isn't the current one). */
@Composable
private fun rememberFormattedDateTime(epochMillis: Long): String {
    val context = LocalContext.current
    return remember(epochMillis) {
        DateUtils.formatDateTime(
            context,
            epochMillis,
            DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH or DateUtils.FORMAT_SHOW_TIME,
        )
    }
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

@Preview(showBackground = true)
@Composable
private fun ScriptListEmptyPreview() {
    TeleprompterTheme(dynamicColor = false) {
        ScriptListContent(
            uiState = ScriptListUiState.Loaded(emptyList()),
            onNewScriptClick = {},
            onScriptClick = {},
            onStartTeleprompterClick = {},
            onSettingsClick = {},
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
                    ScriptListItem(1, "Abertura do canal", "Fala, pessoal! Hoje eu vou mostrar como...", 0L),
                    ScriptListItem(2, "", "Roteiro sem título com um texto bem longo para ver as reticências", 0L),
                ),
            ),
            onNewScriptClick = {},
            onScriptClick = {},
            onStartTeleprompterClick = {},
            onSettingsClick = {},
        )
    }
}

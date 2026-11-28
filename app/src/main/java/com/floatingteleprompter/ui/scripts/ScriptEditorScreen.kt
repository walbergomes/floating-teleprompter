package com.floatingteleprompter.ui.scripts

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.floatingteleprompter.R
import com.floatingteleprompter.domain.model.TeleprompterMode
import com.floatingteleprompter.permissions.openOverlayPermissionSettings
import com.floatingteleprompter.ui.format.estimatedDuration
import com.floatingteleprompter.ui.theme.TeleprompterTheme

@Composable
fun ScriptEditorScreen(
    scriptId: Long?,
    onClose: () -> Unit,
    onStartFullScreen: (scriptId: Long) -> Unit,
) {
    val viewModel = hiltViewModel<ScriptEditorViewModel, ScriptEditorViewModel.Factory>(
        creationCallback = { factory -> factory.create(scriptId) },
    )
    val uiState = viewModel.uiState
    val context = LocalContext.current

    LaunchedEffect(uiState.isFinished) {
        if (uiState.isFinished) onClose()
    }
    LaunchedEffect(uiState.openFullScreenScriptId) {
        val id = uiState.openFullScreenScriptId ?: return@LaunchedEffect
        viewModel.onFullScreenOpened()
        onStartFullScreen(id)
    }

    ScriptEditorContent(
        uiState = uiState,
        onTitleChange = viewModel::onTitleChange,
        onContentChange = viewModel::onContentFieldChange,
        onInsertMarker = viewModel::insertMarker,
        onSave = viewModel::save,
        onStart = { mode ->
            when (mode) {
                TeleprompterMode.FloatingWindow -> viewModel.startTeleprompter()
                TeleprompterMode.FullScreen -> viewModel.startFullScreen()
            }
        },
        onDelete = viewModel::delete,
        onClose = onClose,
    )

    if (uiState.showOverlayPermissionDialog) {
        AlertDialog(
            onDismissRequest = viewModel::dismissOverlayPermissionDialog,
            title = { Text(stringResource(R.string.overlay_permission_dialog_title)) },
            text = { Text(stringResource(R.string.overlay_permission_dialog_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.dismissOverlayPermissionDialog()
                        context.openOverlayPermissionSettings()
                    },
                ) {
                    Text(stringResource(R.string.action_open_settings))
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissOverlayPermissionDialog) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
fun ScriptEditorContent(
    uiState: ScriptEditorUiState,
    onTitleChange: (String) -> Unit,
    onContentChange: (TextFieldValue) -> Unit,
    onInsertMarker: (EditorMarker) -> Unit,
    onSave: () -> Unit,
    onStart: (TeleprompterMode) -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showDiscardDialog by rememberSaveable { mutableStateOf(false) }
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }
    var showStartSheet by rememberSaveable { mutableStateOf(false) }
    val requestClose = {
        if (uiState.hasUnsavedChanges) showDiscardDialog = true else onClose()
    }
    BackHandler(enabled = uiState.hasUnsavedChanges && !uiState.isFinished) {
        showDiscardDialog = true
    }

    if (showDiscardDialog) {
        ConfirmDialog(
            title = stringResource(R.string.dialog_discard_title),
            message = stringResource(R.string.dialog_discard_message),
            confirmLabel = stringResource(R.string.dialog_discard_confirm),
            dismissLabel = stringResource(R.string.dialog_discard_dismiss),
            onConfirm = {
                showDiscardDialog = false
                onClose()
            },
            onDismiss = { showDiscardDialog = false },
        )
    }
    if (showDeleteDialog) {
        ConfirmDialog(
            title = stringResource(R.string.dialog_delete_title),
            message = stringResource(R.string.dialog_delete_message),
            confirmLabel = stringResource(R.string.action_delete),
            dismissLabel = stringResource(R.string.action_cancel),
            onConfirm = {
                showDeleteDialog = false
                onDelete()
            },
            onDismiss = { showDeleteDialog = false },
        )
    }
    if (showStartSheet) {
        StartModeSheet(onSelect = onStart, onDismiss = { showStartSheet = false })
    }

    Surface(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 8.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = requestClose) {
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_back),
                        contentDescription = stringResource(R.string.action_back),
                    )
                }
                Spacer(Modifier.weight(1f))
                if (!uiState.isNewScript && !uiState.isLoading) {
                    IconButton(onClick = { showDeleteDialog = true }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_delete),
                            contentDescription = stringResource(R.string.action_delete),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                TextButton(onClick = onSave, enabled = uiState.canSave) {
                    Text(stringResource(R.string.action_save))
                }
            }

            if (uiState.isLoading) return@Column

            val titleFocusRequester = remember { FocusRequester() }
            if (uiState.isNewScript) {
                LaunchedEffect(Unit) { titleFocusRequester.requestFocus() }
            }
            BorderlessField(
                value = uiState.title,
                onValueChange = onTitleChange,
                placeholder = stringResource(R.string.editor_field_title),
                textStyle = MaterialTheme.typography.headlineMedium,
                singleLine = true,
                imeAction = ImeAction.Next,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(titleFocusRequester),
            )
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
            var contentFocused by remember { mutableStateOf(false) }
            TextField(
                value = uiState.contentField,
                onValueChange = onContentChange,
                placeholder = { Text(stringResource(R.string.editor_content_placeholder)) },
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 18.sp, lineHeight = 30.sp),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                colors = borderlessColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 8.dp)
                    .onFocusChanged { contentFocused = it.isFocused },
            )
            // While typing the text: shortcuts for the markers, right above the keyboard.
            if (contentFocused) {
                MarkerShortcuts(onInsertMarker = onInsertMarker)
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (uiState.wordCount == 0) {
                        ""
                    } else {
                        pluralStringResource(R.plurals.editor_word_count, uiState.wordCount, uiState.wordCount) +
                            " · " + estimatedDuration(uiState.estimatedSeconds)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Button(onClick = { showStartSheet = true }, enabled = uiState.canStart) {
                    Icon(
                        painter = painterResource(R.drawable.ic_play),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(stringResource(R.string.editor_start))
                }
            }
        }
    }
}

/** Text field without box or underline: the text itself is the focus, as in the Estúdio style. */
@Composable
private fun BorderlessField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    textStyle: TextStyle,
    singleLine: Boolean,
    imeAction: ImeAction,
    modifier: Modifier = Modifier,
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder, style = textStyle) },
        textStyle = textStyle,
        singleLine = singleLine,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences,
            imeAction = imeAction,
        ),
        colors = borderlessColors(),
        modifier = modifier.padding(horizontal = 8.dp),
    )
}

@Composable
private fun borderlessColors() = TextFieldDefaults.colors(
    focusedContainerColor = Color.Transparent,
    unfocusedContainerColor = Color.Transparent,
    disabledContainerColor = Color.Transparent,
    focusedIndicatorColor = Color.Transparent,
    unfocusedIndicatorColor = Color.Transparent,
)

/** Inserts `[pausa]`, `[pausa 3s]` or `[lembrete]` at the cursor, so the user doesn't need to know the syntax. */
@Composable
private fun MarkerShortcuts(onInsertMarker: (EditorMarker) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MarkerChip(stringResource(R.string.editor_insert_pause), R.drawable.ic_pause) {
            onInsertMarker(EditorMarker.Pause)
        }
        MarkerChip(stringResource(R.string.editor_insert_timed_pause), R.drawable.ic_pause) {
            onInsertMarker(EditorMarker.TimedPause)
        }
        MarkerChip(stringResource(R.string.editor_insert_reminder), iconRes = null) {
            onInsertMarker(EditorMarker.Reminder)
        }
    }
}

@Composable
private fun MarkerChip(label: String, @DrawableRes iconRes: Int?, onClick: () -> Unit) {
    AssistChip(
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = iconRes?.let {
            { Icon(painterResource(it), contentDescription = null, modifier = Modifier.size(AssistChipDefaults.IconSize)) }
        },
    )
}

@Composable
private fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    dismissLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirmLabel) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(dismissLabel) } },
    )
}

@Preview(showBackground = true)
@Composable
private fun ScriptEditorPreview() {
    TeleprompterTheme(dynamicColor = false) {
        ScriptEditorContent(
            uiState = ScriptEditorUiState(
                isNewScript = false,
                title = "Abertura do canal",
                contentField = TextFieldValue("Fala, pessoal! [sorria] Hoje eu vou mostrar como gravar. [pausa 2s]"),
                savedTitle = "Abertura",
            ),
            onTitleChange = {},
            onContentChange = {},
            onInsertMarker = {},
            onSave = {},
            onStart = {},
            onDelete = {},
            onClose = {},
        )
    }
}

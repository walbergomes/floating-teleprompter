package com.floatingteleprompter.ui.scripts

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.floatingteleprompter.data.repository.ScriptRepository
import com.floatingteleprompter.domain.model.ScriptMarkup
import com.floatingteleprompter.overlay.TeleprompterLauncher
import com.floatingteleprompter.permissions.AppPermissions
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch

data class ScriptEditorUiState(
    val isNewScript: Boolean,
    val isLoading: Boolean = false,
    val title: String = "",
    /** The text with its selection and IME composition, so markers can be inserted at the cursor. */
    val contentField: TextFieldValue = TextFieldValue(""),
    /** Values currently stored in the database, used to detect unsaved changes. */
    val savedTitle: String = "",
    val savedContent: String = "",
    val isSaving: Boolean = false,
    /** Set once the editor should close (saved, deleted or script not found). */
    val isFinished: Boolean = false,
    /** Shown after trying to start the teleprompter without the overlay permission. */
    val showOverlayPermissionDialog: Boolean = false,
    /** Set once the script is saved and the full-screen teleprompter should open with it. */
    val openFullScreenScriptId: Long? = null,
) {
    val content: String get() = contentField.text

    val hasUnsavedChanges: Boolean
        get() = title != savedTitle || content != savedContent

    val canSave: Boolean
        get() = !isLoading && !isSaving && hasUnsavedChanges && (title.isNotBlank() || content.isNotBlank())

    /** There must be something to read. */
    val canStart: Boolean
        get() = !isLoading && !isSaving && content.isNotBlank()

    /** Words read aloud (markers excluded). */
    val wordCount: Int get() = ScriptMarkup.parse(content).spokenWordCount

    /** Speaking time plus timed pauses. */
    val estimatedSeconds: Int get() = ScriptMarkup.parse(content).estimatedSeconds
}

/** Markers the editor inserts at the cursor. */
enum class EditorMarker(val text: String) {
    Pause("[pausa]"),
    TimedPause("[pausa 3s]"),

    /** Inserted with its placeholder word selected, so the user types right over it. */
    Reminder("[lembrete]"),
}

/**
 * Creates a script when [scriptId] is null, otherwise edits the existing one.
 *
 * The state is Compose snapshot state instead of a StateFlow on purpose: it backs TextFields, which must
 * be updated synchronously or the IME can drop characters while typing fast.
 *
 * Unsaved text is mirrored into [SavedStateHandle], so the draft survives the system killing the app while
 * the user is elsewhere (e.g. copying text from another app).
 */
@HiltViewModel(assistedFactory = ScriptEditorViewModel.Factory::class)
class ScriptEditorViewModel @AssistedInject constructor(
    @Assisted scriptId: Long?,
    private val scriptRepository: ScriptRepository,
    private val savedStateHandle: SavedStateHandle,
    private val appPermissions: AppPermissions,
    private val teleprompterLauncher: TeleprompterLauncher,
) : ViewModel() {

    // A new script gets an id once "Iniciar" saves it; from then on the editor edits that script, even after
    // the system kills and restores the app (the id is kept in the saved state).
    private var currentScriptId: Long? = scriptId ?: savedStateHandle[KEY_CREATED_SCRIPT_ID]

    var uiState by mutableStateOf(
        ScriptEditorUiState(
            isNewScript = currentScriptId == null,
            isLoading = currentScriptId != null,
            title = savedStateHandle[KEY_DRAFT_TITLE] ?: "",
            contentField = (savedStateHandle.get<String>(KEY_DRAFT_CONTENT) ?: "").asFieldWithCursorAtEnd(),
        ),
    )
        private set

    init {
        currentScriptId?.let(::loadScript)
    }

    fun onTitleChange(title: String) {
        uiState = uiState.copy(title = title)
        saveDraft(KEY_DRAFT_TITLE, title)
    }

    fun onContentChange(content: String) = onContentFieldChange(content.asFieldWithCursorAtEnd())

    fun onContentFieldChange(field: TextFieldValue) {
        uiState = uiState.copy(contentField = field)
        saveDraft(KEY_DRAFT_CONTENT, field.text)
    }

    /**
     * Inserts [marker] at the cursor (replacing any selected text), separated from the surrounding words by
     * spaces. The cursor ends after it, except for a reminder, whose placeholder word is selected.
     */
    fun insertMarker(marker: EditorMarker) {
        val field = uiState.contentField
        val before = field.text.substring(0, field.selection.min)
        val after = field.text.substring(field.selection.max)
        val prefix = if (before.isNotEmpty() && !before.last().isWhitespace()) " " else ""
        val suffix = if (after.isNotEmpty() && !after.first().isWhitespace()) " " else ""
        val markerStart = before.length + prefix.length
        val markerEnd = markerStart + marker.text.length
        val selection = if (marker == EditorMarker.Reminder) {
            TextRange(markerStart + 1, markerEnd - 1) // inside the brackets
        } else {
            TextRange(markerEnd + suffix.length)
        }
        onContentFieldChange(TextFieldValue(before + prefix + marker.text + suffix + after, selection))
    }

    /** Saves and closes the editor. */
    fun save() {
        if (!uiState.canSave) return
        viewModelScope.launch {
            persist()
            uiState = uiState.copy(isFinished = true)
        }
    }

    /** Saves pending changes (creating the script if it is new) and opens the floating teleprompter with it. */
    fun startTeleprompter() {
        if (!uiState.canStart) return
        if (!appPermissions.canDrawOverlays()) {
            uiState = uiState.copy(showOverlayPermissionDialog = true)
            return
        }
        viewModelScope.launch {
            teleprompterLauncher.start(persist())
        }
    }

    /** Saves pending changes (creating the script if it is new) and asks to open the full-screen teleprompter. */
    fun startFullScreen() {
        if (!uiState.canStart) return
        viewModelScope.launch {
            val id = persist()
            uiState = uiState.copy(openFullScreenScriptId = id)
        }
    }

    fun onFullScreenOpened() {
        uiState = uiState.copy(openFullScreenScriptId = null)
    }

    fun dismissOverlayPermissionDialog() {
        uiState = uiState.copy(showOverlayPermissionDialog = false)
    }

    fun delete() {
        val id = currentScriptId ?: return
        viewModelScope.launch {
            scriptRepository.deleteScript(id)
            uiState = uiState.copy(isFinished = true)
        }
    }

    /** Writes the current text if needed and returns the script id. */
    private suspend fun persist(): Long {
        val state = uiState
        val title = state.title.trim()
        uiState = state.copy(isSaving = true)
        val id = currentScriptId
        val savedId = when {
            id == null -> scriptRepository.createScript(title = title, content = state.content).also {
                currentScriptId = it
                savedStateHandle[KEY_CREATED_SCRIPT_ID] = it
            }
            state.hasUnsavedChanges -> id.also {
                scriptRepository.updateScript(id = it, title = title, content = state.content)
            }
            else -> id
        }
        uiState = uiState.copy(
            isNewScript = false,
            title = title,
            savedTitle = title,
            savedContent = state.content,
            isSaving = false,
        )
        return savedId
    }

    private fun loadScript(id: Long) {
        viewModelScope.launch {
            val script = scriptRepository.getScript(id)
            uiState = if (script == null) {
                // Deleted elsewhere: nothing to edit.
                uiState.copy(isLoading = false, isFinished = true)
            } else {
                uiState.copy(
                    isLoading = false,
                    // A restored draft wins over the stored version, which is kept to detect changes.
                    title = savedStateHandle[KEY_DRAFT_TITLE] ?: script.title,
                    contentField = (savedStateHandle[KEY_DRAFT_CONTENT] ?: script.content).asFieldWithCursorAtEnd(),
                    savedTitle = script.title,
                    savedContent = script.content,
                )
            }
        }
    }

    private fun saveDraft(key: String, value: String) {
        // Saved state travels through a Binder transaction (~1 MB limit); a huge pasted text would crash
        // the app when it goes to the background, so such drafts are simply not preserved.
        if (value.length <= MAX_SAVED_DRAFT_LENGTH) {
            savedStateHandle[key] = value
        } else {
            savedStateHandle.remove<String>(key)
        }
    }

    private fun String.asFieldWithCursorAtEnd() = TextFieldValue(this, TextRange(length))

    @AssistedFactory
    interface Factory {
        fun create(scriptId: Long?): ScriptEditorViewModel
    }

    companion object {
        internal const val KEY_DRAFT_TITLE = "draft_title"
        internal const val KEY_DRAFT_CONTENT = "draft_content"
        internal const val KEY_CREATED_SCRIPT_ID = "created_script_id"
        internal const val MAX_SAVED_DRAFT_LENGTH = 100_000
    }
}

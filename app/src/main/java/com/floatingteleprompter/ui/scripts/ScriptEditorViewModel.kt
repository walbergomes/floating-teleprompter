package com.floatingteleprompter.ui.scripts

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.floatingteleprompter.data.repository.ScriptRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch

data class ScriptEditorUiState(
    val isNewScript: Boolean,
    val isLoading: Boolean = false,
    val title: String = "",
    val content: String = "",
    /** Values currently stored in the database, used to detect unsaved changes. */
    val savedTitle: String = "",
    val savedContent: String = "",
    val isSaving: Boolean = false,
    /** Set once the editor should close (saved, deleted or script not found). */
    val isFinished: Boolean = false,
) {
    val hasUnsavedChanges: Boolean
        get() = title != savedTitle || content != savedContent

    val canSave: Boolean
        get() = !isLoading && !isSaving && hasUnsavedChanges && (title.isNotBlank() || content.isNotBlank())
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
    @Assisted private val scriptId: Long?,
    private val scriptRepository: ScriptRepository,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {

    var uiState by mutableStateOf(
        ScriptEditorUiState(
            isNewScript = scriptId == null,
            isLoading = scriptId != null,
            title = savedStateHandle[KEY_DRAFT_TITLE] ?: "",
            content = savedStateHandle[KEY_DRAFT_CONTENT] ?: "",
        ),
    )
        private set

    init {
        if (scriptId != null) loadScript(scriptId)
    }

    fun onTitleChange(title: String) {
        uiState = uiState.copy(title = title)
        saveDraft(KEY_DRAFT_TITLE, title)
    }

    fun onContentChange(content: String) {
        uiState = uiState.copy(content = content)
        saveDraft(KEY_DRAFT_CONTENT, content)
    }

    fun save() {
        val state = uiState
        if (!state.canSave) return
        val title = state.title.trim()
        uiState = state.copy(isSaving = true)
        viewModelScope.launch {
            if (scriptId == null) {
                scriptRepository.createScript(title = title, content = state.content)
            } else {
                scriptRepository.updateScript(id = scriptId, title = title, content = state.content)
            }
            uiState = uiState.copy(
                title = title,
                savedTitle = title,
                savedContent = state.content,
                isSaving = false,
                isFinished = true,
            )
        }
    }

    fun delete() {
        val id = scriptId ?: return
        viewModelScope.launch {
            scriptRepository.deleteScript(id)
            uiState = uiState.copy(isFinished = true)
        }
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
                    content = savedStateHandle[KEY_DRAFT_CONTENT] ?: script.content,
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

    @AssistedFactory
    interface Factory {
        fun create(scriptId: Long?): ScriptEditorViewModel
    }

    companion object {
        internal const val KEY_DRAFT_TITLE = "draft_title"
        internal const val KEY_DRAFT_CONTENT = "draft_content"
        internal const val MAX_SAVED_DRAFT_LENGTH = 100_000
    }
}

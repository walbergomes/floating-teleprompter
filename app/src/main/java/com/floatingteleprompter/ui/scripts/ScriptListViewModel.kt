package com.floatingteleprompter.ui.scripts

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.floatingteleprompter.data.repository.ScriptRepository
import com.floatingteleprompter.domain.model.Script
import com.floatingteleprompter.domain.model.ScriptMarkup
import com.floatingteleprompter.importing.ImportResult
import com.floatingteleprompter.importing.ScriptImporter
import com.floatingteleprompter.overlay.TeleprompterLauncher
import com.floatingteleprompter.permissions.AppPermissions
import dagger.hilt.android.lifecycle.HiltViewModel
import java.text.Normalizer
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ScriptListUiState {
    data object Loading : ScriptListUiState

    /**
     * @property scripts the scripts matching [query] (all of them when it is blank).
     * @property totalCount how many scripts exist, regardless of the search.
     */
    data class Loaded(
        val scripts: List<ScriptListItem>,
        val totalCount: Int = scripts.size,
        val query: String = "",
    ) : ScriptListUiState
}

data class ScriptListItem(
    val id: Long,
    val title: String,
    /** Single-line excerpt of the content, already trimmed to [PREVIEW_MAX_LENGTH]. */
    val preview: String,
    val updatedAt: Long,
    /** Rough time to read the script aloud; 0 when it has no text. */
    val estimatedSeconds: Int = 0,
)

@HiltViewModel
class ScriptListViewModel @Inject constructor(
    scriptRepository: ScriptRepository,
    private val appPermissions: AppPermissions,
    private val teleprompterLauncher: TeleprompterLauncher,
    private val scriptImporter: ScriptImporter,
) : ViewModel() {

    private val query = MutableStateFlow("")

    val uiState: StateFlow<ScriptListUiState> = combine(scriptRepository.observeScripts(), query) { scripts, query ->
        ScriptListUiState.Loaded(
            scripts = scripts.filter { it.matches(query) }.map(Script::toListItem),
            totalCount = scripts.size,
            query = query,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
        initialValue = ScriptListUiState.Loading,
    )

    private val _showOverlayPermissionDialog = MutableStateFlow(false)

    /** True after trying to start the teleprompter without the overlay permission (e.g. revoked later). */
    val showOverlayPermissionDialog: StateFlow<Boolean> = _showOverlayPermissionDialog.asStateFlow()

    fun onQueryChange(query: String) {
        this.query.value = query
    }

    fun startTeleprompter(scriptId: Long) {
        if (appPermissions.canDrawOverlays()) {
            teleprompterLauncher.start(scriptId)
        } else {
            _showOverlayPermissionDialog.value = true
        }
    }

    fun dismissOverlayPermissionDialog() {
        _showOverlayPermissionDialog.value = false
    }

    private val _importResult = MutableStateFlow<ImportResult?>(null)

    /** Outcome of the last import: open the new script, or explain why nothing was imported. */
    val importResult: StateFlow<ImportResult?> = _importResult.asStateFlow()

    /** [text] is the clipboard content, read by the screen (null when the clipboard is empty). */
    fun importFromClipboard(text: String?) {
        if (text.isNullOrBlank()) {
            _importResult.value = ImportResult.Empty
            return
        }
        viewModelScope.launch { _importResult.value = scriptImporter.importText(text) }
    }

    fun importFile(uri: Uri) {
        viewModelScope.launch { _importResult.value = scriptImporter.importFile(uri) }
    }

    fun onImportResultHandled() {
        _importResult.value = null
    }
}

internal const val PREVIEW_MAX_LENGTH = 160

private val whitespace = Regex("\\s+")
private val diacritics = Regex("\\p{Mn}+")

internal fun Script.toListItem() = ScriptListItem(
    id = id,
    title = title,
    preview = content.replace(whitespace, " ").trim().truncate(PREVIEW_MAX_LENGTH),
    updatedAt = updatedAt,
    // Reminders are not read aloud; timed pauses add their seconds.
    estimatedSeconds = ScriptMarkup.parse(content).estimatedSeconds,
)

/** Case- and accent-insensitive search in the title and the text ("camera" finds "câmera"). */
internal fun Script.matches(query: String): Boolean {
    val needle = query.normalizedForSearch()
    if (needle.isEmpty()) return true
    return needle in title.normalizedForSearch() || needle in content.normalizedForSearch()
}

private fun String.normalizedForSearch(): String =
    Normalizer.normalize(trim().lowercase(), Normalizer.Form.NFD).replace(diacritics, "")

/** Cuts to [maxLength] chars without leaving half of a surrogate pair (e.g. an emoji) at the end. */
private fun String.truncate(maxLength: Int): String {
    val cut = take(maxLength)
    return if (cut.lastOrNull()?.isHighSurrogate() == true) cut.dropLast(1) else cut
}

package com.floatingteleprompter.ui.scripts

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.SavedStateHandle
import com.floatingteleprompter.domain.model.Script
import com.floatingteleprompter.testing.FakeAppPermissions
import com.floatingteleprompter.testing.FakeScriptRepository
import com.floatingteleprompter.testing.FakeTeleprompterLauncher
import com.floatingteleprompter.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ScriptEditorViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val existingScript = Script(
        id = 7,
        title = "Intro",
        content = "Olá, pessoal!",
        createdAt = 100,
        updatedAt = 100,
    )
    private val repository = FakeScriptRepository(listOf(existingScript))
    private val permissions = FakeAppPermissions(overlayGranted = true)
    private val launcher = FakeTeleprompterLauncher()

    private fun createViewModel(
        scriptId: Long?,
        savedStateHandle: SavedStateHandle = SavedStateHandle(),
    ) = ScriptEditorViewModel(scriptId, repository, savedStateHandle, permissions, launcher)

    // New script

    @Test
    fun newScript_startsEmptyWithNothingToSave() {
        val state = createViewModel(scriptId = null).uiState

        assertTrue(state.isNewScript)
        assertFalse(state.isLoading)
        assertEquals("", state.title)
        assertEquals("", state.content)
        assertFalse(state.hasUnsavedChanges)
        assertFalse(state.canSave)
    }

    @Test
    fun newScript_canSaveOnlyAfterTypingNonBlankText() {
        val viewModel = createViewModel(scriptId = null)

        viewModel.onContentChange("   \n ")
        assertTrue(viewModel.uiState.hasUnsavedChanges)
        assertFalse(viewModel.uiState.canSave)

        viewModel.onContentChange("Texto")
        assertTrue(viewModel.uiState.canSave)
    }

    @Test
    fun newScript_save_createsScriptWithTrimmedTitleAndFinishes() = runTest {
        val viewModel = createViewModel(scriptId = null)
        viewModel.onTitleChange("  Novo vídeo  ")
        viewModel.onContentChange("Roteiro")

        viewModel.save()
        advanceUntilIdle()

        val created = repository.currentScripts.single { it.id != existingScript.id }
        assertEquals("Novo vídeo", created.title)
        assertEquals("Roteiro", created.content)
        assertTrue(viewModel.uiState.isFinished)
        assertFalse(viewModel.uiState.hasUnsavedChanges)
    }

    @Test
    fun save_isIgnoredWhenThereIsNothingToSave() = runTest {
        val viewModel = createViewModel(scriptId = null)

        viewModel.save()
        advanceUntilIdle()

        assertEquals(listOf(existingScript), repository.currentScripts)
        assertFalse(viewModel.uiState.isFinished)
    }

    // Existing script

    @Test
    fun existingScript_isLoadingUntilTheScriptArrives() = runTest {
        val viewModel = createViewModel(scriptId = existingScript.id)
        assertTrue(viewModel.uiState.isLoading)
        assertFalse(viewModel.uiState.canSave)

        advanceUntilIdle()

        val state = viewModel.uiState
        assertFalse(state.isLoading)
        assertFalse(state.isNewScript)
        assertEquals("Intro", state.title)
        assertEquals("Olá, pessoal!", state.content)
        assertFalse(state.hasUnsavedChanges)
    }

    @Test
    fun existingScript_revertingAnEditLeavesNoUnsavedChanges() = runTest {
        val viewModel = createViewModel(scriptId = existingScript.id)
        advanceUntilIdle()

        viewModel.onTitleChange("Intro 2")
        assertTrue(viewModel.uiState.hasUnsavedChanges)

        viewModel.onTitleChange("Intro")
        assertFalse(viewModel.uiState.hasUnsavedChanges)
    }

    @Test
    fun existingScript_save_updatesItAndFinishes() = runTest {
        repository.now = 5_000
        val viewModel = createViewModel(scriptId = existingScript.id)
        advanceUntilIdle()

        viewModel.onContentChange("Texto revisado")
        viewModel.save()
        advanceUntilIdle()

        val updated = repository.currentScripts.single()
        assertEquals("Texto revisado", updated.content)
        assertEquals(5_000, updated.updatedAt)
        assertTrue(viewModel.uiState.isFinished)
    }

    @Test
    fun existingScript_delete_removesItAndFinishes() = runTest {
        val viewModel = createViewModel(scriptId = existingScript.id)
        advanceUntilIdle()

        viewModel.delete()
        advanceUntilIdle()

        assertTrue(repository.currentScripts.isEmpty())
        assertTrue(viewModel.uiState.isFinished)
    }

    @Test
    fun newScript_delete_doesNothing() = runTest {
        val viewModel = createViewModel(scriptId = null)

        viewModel.delete()
        advanceUntilIdle()

        assertEquals(listOf(existingScript), repository.currentScripts)
        assertFalse(viewModel.uiState.isFinished)
    }

    // Start the teleprompter from the editor

    @Test
    fun start_newScript_savesItOnceAndKeepsEditingIt() = runTest {
        val viewModel = createViewModel(scriptId = null)
        viewModel.onTitleChange("Novo")
        viewModel.onContentChange("Texto para ler")

        viewModel.startTeleprompter()
        advanceUntilIdle()
        viewModel.startTeleprompter()
        advanceUntilIdle()

        val created = repository.currentScripts.single { it.id != existingScript.id }
        assertEquals("Texto para ler", created.content)
        assertEquals(listOf(created.id, created.id), launcher.startedScriptIds)
        assertFalse(viewModel.uiState.isNewScript)
        assertFalse(viewModel.uiState.hasUnsavedChanges)
        assertFalse(viewModel.uiState.isFinished)
    }

    @Test
    fun start_existingScriptWithChanges_savesThemFirst() = runTest {
        val viewModel = createViewModel(scriptId = existingScript.id)
        advanceUntilIdle()
        viewModel.onContentChange("Versão nova")

        viewModel.startTeleprompter()
        advanceUntilIdle()

        assertEquals("Versão nova", repository.currentScripts.single().content)
        assertEquals(listOf(existingScript.id), launcher.startedScriptIds)
    }

    @Test
    fun start_withoutOverlayPermission_asksForItInstead() = runTest {
        permissions.overlayGranted = false
        val viewModel = createViewModel(scriptId = existingScript.id)
        advanceUntilIdle()

        viewModel.startTeleprompter()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.showOverlayPermissionDialog)
        assertTrue(launcher.startedScriptIds.isEmpty())
        viewModel.dismissOverlayPermissionDialog()
        assertFalse(viewModel.uiState.showOverlayPermissionDialog)
    }

    @Test
    fun start_isDisabledWithoutText() {
        val viewModel = createViewModel(scriptId = null)
        viewModel.onTitleChange("Só o título")

        assertFalse(viewModel.uiState.canStart)
    }

    // Full screen

    @Test
    fun startFullScreen_newScript_createsItAndAsksToOpenIt() = runTest {
        val viewModel = createViewModel(scriptId = null)
        viewModel.onContentChange("Texto para ler")

        viewModel.startFullScreen()
        advanceUntilIdle()

        val created = repository.currentScripts.single { it.id != existingScript.id }
        assertEquals("Texto para ler", created.content)
        assertEquals(created.id, viewModel.uiState.openFullScreenScriptId)
        assertFalse(viewModel.uiState.hasUnsavedChanges)
        assertTrue(launcher.startedScriptIds.isEmpty())

        viewModel.onFullScreenOpened()
        assertNull(viewModel.uiState.openFullScreenScriptId)
    }

    @Test
    fun startFullScreen_existingScriptWithChanges_savesThemFirst() = runTest {
        val viewModel = createViewModel(scriptId = existingScript.id)
        advanceUntilIdle()
        viewModel.onContentChange("Versão nova")

        viewModel.startFullScreen()
        advanceUntilIdle()

        assertEquals("Versão nova", repository.currentScripts.single().content)
        assertEquals(existingScript.id, viewModel.uiState.openFullScreenScriptId)
    }

    @Test
    fun startFullScreen_doesNotNeedTheOverlayPermission() = runTest {
        permissions.overlayGranted = false
        val viewModel = createViewModel(scriptId = existingScript.id)
        advanceUntilIdle()

        viewModel.startFullScreen()
        advanceUntilIdle()

        assertFalse(viewModel.uiState.showOverlayPermissionDialog)
        assertEquals(existingScript.id, viewModel.uiState.openFullScreenScriptId)
    }

    @Test
    fun startFullScreen_isIgnoredWithoutText() = runTest {
        val viewModel = createViewModel(scriptId = null)
        viewModel.onTitleChange("Só o título")

        viewModel.startFullScreen()
        advanceUntilIdle()

        assertNull(viewModel.uiState.openFullScreenScriptId)
        assertEquals(listOf(existingScript), repository.currentScripts)
    }

    @Test
    fun wordCountAndDuration_followTheText() {
        val viewModel = createViewModel(scriptId = null)

        viewModel.onContentChange(List(150) { "palavra" }.joinToString(" "))

        assertEquals(150, viewModel.uiState.wordCount)
        assertEquals(60, viewModel.uiState.estimatedSeconds)
    }

    @Test
    fun scriptCreatedByStart_isEditedAgainAfterProcessDeath() = runTest {
        val savedStateHandle = SavedStateHandle()
        val viewModel = createViewModel(scriptId = null, savedStateHandle = savedStateHandle)
        viewModel.onContentChange("Texto")
        viewModel.startTeleprompter()
        advanceUntilIdle()

        // The route still says "new script", but the restored editor must not create a second one.
        val restored = createViewModel(scriptId = null, savedStateHandle = savedStateHandle)
        advanceUntilIdle()

        assertFalse(restored.uiState.isNewScript)
        assertEquals(2, repository.currentScripts.size)
    }

    // Markers

    @Test
    fun insertPause_atTheCursor_separatedBySpaces() {
        val viewModel = createViewModel(scriptId = null)
        viewModel.onContentFieldChange(TextFieldValue("Fala pessoal", TextRange(4)))

        viewModel.insertMarker(EditorMarker.Pause)

        val field = viewModel.uiState.contentField
        assertEquals("Fala [pausa] pessoal", field.text)
        assertEquals(TextRange(12), field.selection) // right after the marker (the space was already there)
    }

    @Test
    fun insertTimedPause_replacesTheSelection() {
        val viewModel = createViewModel(scriptId = null)
        viewModel.onContentFieldChange(TextFieldValue("Oi XXX tchau", TextRange(3, 6)))

        viewModel.insertMarker(EditorMarker.TimedPause)

        assertEquals("Oi [pausa 3s] tchau", viewModel.uiState.content)
    }

    @Test
    fun insertReminder_selectsThePlaceholderToTypeOverIt() {
        val viewModel = createViewModel(scriptId = null)
        viewModel.onContentChange("Fala, pessoal!")

        viewModel.insertMarker(EditorMarker.Reminder)

        val field = viewModel.uiState.contentField
        assertEquals("Fala, pessoal! [lembrete]", field.text)
        assertEquals("lembrete", field.text.substring(field.selection.min, field.selection.max))
    }

    @Test
    fun markers_areNotCountedAsSpokenWords() {
        val viewModel = createViewModel(scriptId = null)

        viewModel.onContentChange("[sorria] Fala pessoal [pausa 2s]")

        assertEquals(2, viewModel.uiState.wordCount)
        assertEquals(1 + 2, viewModel.uiState.estimatedSeconds)
    }

    // Drafts (process death)

    @Test
    fun typing_mirrorsTheDraftIntoSavedState() {
        val savedStateHandle = SavedStateHandle()
        val viewModel = createViewModel(scriptId = null, savedStateHandle = savedStateHandle)

        viewModel.onTitleChange("Título")
        viewModel.onContentChange("Texto")

        assertEquals("Título", savedStateHandle.get<String>(ScriptEditorViewModel.KEY_DRAFT_TITLE))
        assertEquals("Texto", savedStateHandle.get<String>(ScriptEditorViewModel.KEY_DRAFT_CONTENT))
    }

    @Test
    fun hugeContent_isNotMirroredIntoSavedState() {
        val savedStateHandle = SavedStateHandle()
        val viewModel = createViewModel(scriptId = null, savedStateHandle = savedStateHandle)

        viewModel.onContentChange("a".repeat(ScriptEditorViewModel.MAX_SAVED_DRAFT_LENGTH + 1))

        assertNull(savedStateHandle.get<String>(ScriptEditorViewModel.KEY_DRAFT_CONTENT))
    }

    @Test
    fun newScript_restoresDraftAfterProcessDeath() {
        val savedStateHandle = SavedStateHandle(
            mapOf(
                ScriptEditorViewModel.KEY_DRAFT_TITLE to "Rascunho",
                ScriptEditorViewModel.KEY_DRAFT_CONTENT to "Texto não salvo",
            ),
        )

        val state = createViewModel(scriptId = null, savedStateHandle = savedStateHandle).uiState

        assertEquals("Rascunho", state.title)
        assertEquals("Texto não salvo", state.content)
        assertTrue(state.canSave)
    }

    @Test
    fun existingScript_restoresDraftButComparesAgainstTheStoredVersion() = runTest {
        val savedStateHandle = SavedStateHandle(
            mapOf(ScriptEditorViewModel.KEY_DRAFT_CONTENT to "Olá, pessoal! (editado)"),
        )
        val viewModel = createViewModel(scriptId = existingScript.id, savedStateHandle = savedStateHandle)

        advanceUntilIdle()

        val state = viewModel.uiState
        assertEquals("Intro", state.title)
        assertEquals("Olá, pessoal! (editado)", state.content)
        assertEquals("Olá, pessoal!", state.savedContent)
        assertTrue(state.hasUnsavedChanges)
    }

    @Test
    fun missingScript_finishesInsteadOfShowingAnEmptyEditor() = runTest {
        val viewModel = createViewModel(scriptId = 404)

        advanceUntilIdle()

        assertTrue(viewModel.uiState.isFinished)
    }
}

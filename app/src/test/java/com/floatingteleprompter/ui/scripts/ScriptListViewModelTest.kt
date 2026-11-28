package com.floatingteleprompter.ui.scripts

import app.cash.turbine.test
import com.floatingteleprompter.domain.model.Script
import com.floatingteleprompter.testing.FakeAppPermissions
import com.floatingteleprompter.importing.ImportResult
import com.floatingteleprompter.testing.FakeScriptImporter
import com.floatingteleprompter.testing.FakeScriptRepository
import com.floatingteleprompter.testing.FakeTeleprompterLauncher
import com.floatingteleprompter.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ScriptListViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val permissions = FakeAppPermissions(overlayGranted = true)
    private val launcher = FakeTeleprompterLauncher()

    private fun createViewModel(repository: FakeScriptRepository = FakeScriptRepository()) =
        ScriptListViewModel(repository, permissions, launcher, FakeScriptImporter(repository))

    @Test
    fun uiState_startsLoadingThenListsScriptsMostRecentFirst() = runTest {
        val repository = FakeScriptRepository(
            listOf(
                script(id = 1, title = "Older", updatedAt = 1_000),
                script(id = 2, title = "Newer", updatedAt = 2_000),
            ),
        )
        val viewModel = createViewModel(repository)

        viewModel.uiState.test {
            assertEquals(ScriptListUiState.Loading, awaitItem())
            val loaded = awaitItem() as ScriptListUiState.Loaded
            assertEquals(listOf("Newer", "Older"), loaded.scripts.map { it.title })
        }
    }

    @Test
    fun uiState_updatesWhenAScriptIsCreated() = runTest {
        val repository = FakeScriptRepository()
        val viewModel = createViewModel(repository)

        viewModel.uiState.test {
            skipItems(1) // Loading
            assertEquals(ScriptListUiState.Loaded(emptyList()), awaitItem())

            repository.createScript(title = "Brand new", content = "")

            val loaded = awaitItem() as ScriptListUiState.Loaded
            assertEquals(listOf("Brand new"), loaded.scripts.map { it.title })
        }
    }

    @Test
    fun startTeleprompter_withOverlayPermission_startsTheService() {
        val viewModel = createViewModel()

        viewModel.startTeleprompter(scriptId = 42)

        assertEquals(listOf(42L), launcher.startedScriptIds)
        assertFalse(viewModel.showOverlayPermissionDialog.value)
    }

    @Test
    fun startTeleprompter_withoutOverlayPermission_asksForItInsteadOfStarting() {
        permissions.overlayGranted = false
        val viewModel = createViewModel()

        viewModel.startTeleprompter(scriptId = 42)

        assertTrue(launcher.startedScriptIds.isEmpty())
        assertTrue(viewModel.showOverlayPermissionDialog.value)

        viewModel.dismissOverlayPermissionDialog()
        assertFalse(viewModel.showOverlayPermissionDialog.value)
    }

    @Test
    fun search_filtersByTitleOrText_ignoringCaseAndAccents() = runTest {
        val repository = FakeScriptRepository(
            listOf(
                script(id = 1, title = "Abertura", content = "Olhe para a câmera", updatedAt = 3_000),
                script(id = 2, title = "Câmera nova", content = "Review", updatedAt = 2_000),
                script(id = 3, title = "Encerramento", content = "Até a próxima", updatedAt = 1_000),
            ),
        )
        val viewModel = createViewModel(repository)

        viewModel.uiState.test {
            skipItems(1) // Loading
            assertEquals(3, (awaitItem() as ScriptListUiState.Loaded).scripts.size)

            viewModel.onQueryChange("  CAMERA ")
            val filtered = awaitItem() as ScriptListUiState.Loaded
            assertEquals(listOf("Abertura", "Câmera nova"), filtered.scripts.map { it.title })
            assertEquals(3, filtered.totalCount)

            viewModel.onQueryChange("")
            assertEquals(3, (awaitItem() as ScriptListUiState.Loaded).scripts.size)
        }
    }

    @Test
    fun importFromClipboard_createsTheScriptAndAsksToOpenIt() = runTest {
        val repository = FakeScriptRepository()
        val viewModel = createViewModel(repository)

        viewModel.importFromClipboard("Texto colado")
        advanceUntilIdle()

        val created = repository.currentScripts.single()
        assertEquals("Texto colado", created.content)
        assertEquals(ImportResult.Imported(created.id), viewModel.importResult.value)
        viewModel.onImportResultHandled()
        assertEquals(null, viewModel.importResult.value)
    }

    @Test
    fun importFromClipboard_withNothingToPaste_reportsEmpty() {
        val viewModel = createViewModel()

        viewModel.importFromClipboard(null)
        assertEquals(ImportResult.Empty, viewModel.importResult.value)

        viewModel.importFromClipboard("   ")
        assertEquals(ImportResult.Empty, viewModel.importResult.value)
    }

    @Test
    fun toListItem_estimatesTheReadingTime() {
        val words = List(300) { "palavra" }.joinToString(" ")

        assertEquals(120, script(content = words).toListItem().estimatedSeconds)
        assertEquals(0, script(content = "  ").toListItem().estimatedSeconds)
    }

    @Test
    fun toListItem_collapsesWhitespaceIntoASingleLinePreview() {
        val item = script(content = "  Primeira linha\n\n  segunda\tlinha  ").toListItem()

        assertEquals("Primeira linha segunda linha", item.preview)
    }

    @Test
    fun toListItem_truncatesLongContent() {
        val item = script(content = "a".repeat(PREVIEW_MAX_LENGTH + 50)).toListItem()

        assertEquals(PREVIEW_MAX_LENGTH, item.preview.length)
    }

    @Test
    fun toListItem_doesNotSplitAnEmojiAtTheCut() {
        // The emoji is a surrogate pair that would straddle the cut point.
        val content = "a".repeat(PREVIEW_MAX_LENGTH - 1) + "🎬"

        val preview = script(content = content).toListItem().preview

        assertEquals("a".repeat(PREVIEW_MAX_LENGTH - 1), preview)
    }

    private fun script(
        id: Long = 1,
        title: String = "Title",
        content: String = "",
        updatedAt: Long = 1_000,
    ) = Script(id = id, title = title, content = content, createdAt = updatedAt, updatedAt = updatedAt)
}

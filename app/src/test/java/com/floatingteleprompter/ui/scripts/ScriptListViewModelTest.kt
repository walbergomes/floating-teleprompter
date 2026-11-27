package com.floatingteleprompter.ui.scripts

import app.cash.turbine.test
import com.floatingteleprompter.domain.model.Script
import com.floatingteleprompter.testing.FakeScriptRepository
import com.floatingteleprompter.testing.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ScriptListViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun uiState_startsLoadingThenListsScriptsMostRecentFirst() = runTest {
        val repository = FakeScriptRepository(
            listOf(
                script(id = 1, title = "Older", updatedAt = 1_000),
                script(id = 2, title = "Newer", updatedAt = 2_000),
            ),
        )
        val viewModel = ScriptListViewModel(repository)

        viewModel.uiState.test {
            assertEquals(ScriptListUiState.Loading, awaitItem())
            val loaded = awaitItem() as ScriptListUiState.Loaded
            assertEquals(listOf("Newer", "Older"), loaded.scripts.map { it.title })
        }
    }

    @Test
    fun uiState_updatesWhenAScriptIsCreated() = runTest {
        val repository = FakeScriptRepository()
        val viewModel = ScriptListViewModel(repository)

        viewModel.uiState.test {
            skipItems(1) // Loading
            assertEquals(ScriptListUiState.Loaded(emptyList()), awaitItem())

            repository.createScript(title = "Brand new", content = "")

            val loaded = awaitItem() as ScriptListUiState.Loaded
            assertEquals(listOf("Brand new"), loaded.scripts.map { it.title })
        }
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

package com.floatingteleprompter.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import com.floatingteleprompter.data.db.TeleprompterDatabase
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoomScriptRepositoryTest {

    private lateinit var database: TeleprompterDatabase
    private lateinit var repository: RoomScriptRepository
    private val clock = FakeClock(startMillis = 1_000L)

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            TeleprompterDatabase::class.java,
        ).build()
        repository = RoomScriptRepository(database.scriptDao(), clock)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun createScript_storesContentAndSetsBothTimestampsToNow() = runTest {
        val id = repository.createScript(title = "Intro", content = "Olá, pessoal!")

        val script = repository.getScript(id)!!
        assertEquals("Intro", script.title)
        assertEquals("Olá, pessoal!", script.content)
        assertEquals(1_000L, script.createdAt)
        assertEquals(1_000L, script.updatedAt)
    }

    @Test
    fun updateScript_changesFieldsAndUpdatedAtButKeepsCreatedAt() = runTest {
        val id = repository.createScript(title = "Draft", content = "v1")
        clock.millis = 5_000L

        repository.updateScript(id, title = "Final", content = "v2")

        val script = repository.getScript(id)!!
        assertEquals("Final", script.title)
        assertEquals("v2", script.content)
        assertEquals(1_000L, script.createdAt)
        assertEquals(5_000L, script.updatedAt)
    }

    @Test
    fun updateScript_withUnknownId_doesNothing() = runTest {
        repository.updateScript(id = 42L, title = "Ghost", content = "")

        assertTrue(repository.observeScripts().first().isEmpty())
    }

    @Test
    fun observeScripts_ordersByMostRecentlyUpdatedFirst() = runTest {
        val first = repository.createScript(title = "First", content = "")
        clock.millis = 2_000L
        repository.createScript(title = "Second", content = "")
        clock.millis = 3_000L
        repository.updateScript(first, title = "First (edited)", content = "")

        val titles = repository.observeScripts().first().map { it.title }

        assertEquals(listOf("First (edited)", "Second"), titles)
    }

    @Test
    fun observeScripts_emitsAgainWhenScriptsChange() = runTest {
        repository.observeScripts().test {
            assertEquals(emptyList<Any>(), awaitItem())

            val id = repository.createScript(title = "New", content = "")
            assertEquals(listOf("New"), awaitItem().map { it.title })

            repository.deleteScript(id)
            assertEquals(emptyList<Any>(), awaitItem())
        }
    }

    @Test
    fun deleteScript_removesOnlyThatScript() = runTest {
        val keep = repository.createScript(title = "Keep", content = "")
        val remove = repository.createScript(title = "Remove", content = "")

        repository.deleteScript(remove)

        assertNull(repository.getScript(remove))
        assertEquals("Keep", repository.getScript(keep)?.title)
    }

    @Test
    fun getScript_withUnknownId_returnsNull() = runTest {
        assertNull(repository.getScript(99L))
    }

    private class FakeClock(startMillis: Long) : Clock() {
        var millis: Long = startMillis

        override fun instant(): Instant = Instant.ofEpochMilli(millis)
        override fun millis(): Long = millis
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId?): Clock = this
    }
}

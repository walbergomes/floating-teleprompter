package com.floatingteleprompter.data.repository

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import app.cash.turbine.test
import com.floatingteleprompter.domain.model.FullScreenOrientation
import com.floatingteleprompter.domain.model.ReadingPreferences
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DataStoreReadingPreferencesRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun TestScope.createRepository() = DataStoreReadingPreferencesRepository(
        PreferenceDataStoreFactory.create(scope = backgroundScope) {
            File(tempFolder.root, "test.preferences_pb")
        },
    )

    @Test
    fun emitsDefaults_whenNothingIsStored() = runTest {
        val repository = createRepository()

        assertEquals(ReadingPreferences(), repository.readingPreferences.first())
    }

    @Test
    fun setters_persistEveryPreference() = runTest {
        val repository = createRepository()

        repository.setFontSizeSp(40)
        repository.setScrollSpeed(55.5f)
        repository.setTextColor(0xFFFFEB3B.toInt())
        repository.setBackgroundOpacity(0.25f)
        repository.setMirrored(true)
        repository.setCountdownSeconds(5)
        repository.adjustFullScreenFontSizeSp(8)
        repository.setFullScreenScrollSpeed(70f)
        repository.setFullScreenOrientation(FullScreenOrientation.Landscape)

        assertEquals(
            ReadingPreferences(
                fontSizeSp = 40,
                scrollSpeedDpPerSecond = 55.5f,
                textColorArgb = 0xFFFFEB3B.toInt(),
                backgroundOpacity = 0.25f,
                mirrored = true,
                countdownSeconds = 5,
                fullScreenFontSizeSp = ReadingPreferences.DEFAULT_FULL_SCREEN_FONT_SIZE_SP + 8,
                fullScreenScrollSpeedDpPerSecond = 70f,
                fullScreenOrientation = FullScreenOrientation.Landscape,
            ),
            repository.readingPreferences.first(),
        )
    }

    @Test
    fun setFontSizeSp_clampsToAllowedRange() = runTest {
        val repository = createRepository()
        val range = ReadingPreferences.FONT_SIZE_SP_RANGE

        repository.setFontSizeSp(1)
        assertEquals(range.first, repository.readingPreferences.first().fontSizeSp)

        repository.setFontSizeSp(1_000)
        assertEquals(range.last, repository.readingPreferences.first().fontSizeSp)
    }

    @Test
    fun setScrollSpeed_clampsToAllowedRange() = runTest {
        val repository = createRepository()
        val range = ReadingPreferences.SCROLL_SPEED_DP_PER_SECOND_RANGE

        repository.setScrollSpeed(0f)
        assertEquals(range.start, repository.readingPreferences.first().scrollSpeedDpPerSecond)

        repository.setScrollSpeed(10_000f)
        assertEquals(range.endInclusive, repository.readingPreferences.first().scrollSpeedDpPerSecond)
    }

    @Test
    fun setBackgroundOpacity_clampsBetweenZeroAndOne() = runTest {
        val repository = createRepository()

        repository.setBackgroundOpacity(-0.5f)
        assertEquals(0f, repository.readingPreferences.first().backgroundOpacity)

        repository.setBackgroundOpacity(1.5f)
        assertEquals(1f, repository.readingPreferences.first().backgroundOpacity)
    }

    @Test
    fun setCountdownSeconds_clampsToAllowedRange() = runTest {
        val repository = createRepository()
        val range = ReadingPreferences.COUNTDOWN_SECONDS_RANGE

        repository.setCountdownSeconds(-3)
        assertEquals(range.first, repository.readingPreferences.first().countdownSeconds)

        repository.setCountdownSeconds(99)
        assertEquals(range.last, repository.readingPreferences.first().countdownSeconds)
    }

    @Test
    fun adjustFullScreenFontSizeSp_addsUpQuickStepsAndClampsToAllowedRange() = runTest {
        val repository = createRepository()
        val range = ReadingPreferences.FULL_SCREEN_FONT_SIZE_SP_RANGE

        repository.adjustFullScreenFontSizeSp(4)
        repository.adjustFullScreenFontSizeSp(4)
        assertEquals(
            ReadingPreferences.DEFAULT_FULL_SCREEN_FONT_SIZE_SP + 8,
            repository.readingPreferences.first().fullScreenFontSizeSp,
        )

        repository.adjustFullScreenFontSizeSp(-1_000)
        assertEquals(range.first, repository.readingPreferences.first().fullScreenFontSizeSp)

        repository.adjustFullScreenFontSizeSp(1_000)
        assertEquals(range.last, repository.readingPreferences.first().fullScreenFontSizeSp)
    }

    @Test
    fun setFullScreenScrollSpeed_clampsToAllowedRange() = runTest {
        val repository = createRepository()
        val range = ReadingPreferences.SCROLL_SPEED_DP_PER_SECOND_RANGE

        repository.setFullScreenScrollSpeed(0f)
        assertEquals(range.start, repository.readingPreferences.first().fullScreenScrollSpeedDpPerSecond)

        repository.setFullScreenScrollSpeed(10_000f)
        assertEquals(range.endInclusive, repository.readingPreferences.first().fullScreenScrollSpeedDpPerSecond)
    }

    @Test
    fun save_writesEveryPreferenceAndClampsOutOfRangeValues() = runTest {
        val repository = createRepository()

        repository.save(
            ReadingPreferences(
                fontSizeSp = 1_000,
                scrollSpeedDpPerSecond = 42f,
                textColorArgb = 0xFF81D4FA.toInt(),
                backgroundOpacity = -1f,
                mirrored = true,
                countdownSeconds = 4,
                fullScreenFontSizeSp = 1,
                fullScreenScrollSpeedDpPerSecond = 80f,
                fullScreenOrientation = FullScreenOrientation.Portrait,
            ),
        )

        assertEquals(
            ReadingPreferences(
                fontSizeSp = ReadingPreferences.FONT_SIZE_SP_RANGE.last,
                scrollSpeedDpPerSecond = 42f,
                textColorArgb = 0xFF81D4FA.toInt(),
                backgroundOpacity = 0f,
                mirrored = true,
                countdownSeconds = 4,
                fullScreenFontSizeSp = ReadingPreferences.FULL_SCREEN_FONT_SIZE_SP_RANGE.first,
                fullScreenScrollSpeedDpPerSecond = 80f,
                fullScreenOrientation = FullScreenOrientation.Portrait,
            ),
            repository.readingPreferences.first(),
        )
    }

    @Test
    fun readingPreferences_emitsOnlyWhenAValueActuallyChanges() = runTest {
        val repository = createRepository()

        repository.readingPreferences.test {
            assertFalse(awaitItem().mirrored)

            repository.setMirrored(true)
            assertTrue(awaitItem().mirrored)

            // Writing the same value again must not produce a new emission.
            repository.setMirrored(true)
            repository.setCountdownSeconds(7)
            assertEquals(7, awaitItem().countdownSeconds)
        }
    }
}

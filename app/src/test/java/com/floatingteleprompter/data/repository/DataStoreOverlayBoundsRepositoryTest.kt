package com.floatingteleprompter.data.repository

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import com.floatingteleprompter.domain.model.OverlayBounds
import com.floatingteleprompter.domain.model.ScreenOrientation
import java.io.File
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DataStoreOverlayBoundsRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun TestScope.createDataStore() =
        PreferenceDataStoreFactory.create(scope = backgroundScope) { File(tempFolder.root, "test.preferences_pb") }

    @Test
    fun nothingSaved_returnsNull() = runTest {
        val repository = DataStoreOverlayBoundsRepository(createDataStore())

        assertNull(repository.getBounds(ScreenOrientation.Portrait))
        assertNull(repository.getBounds(ScreenOrientation.Landscape))
    }

    @Test
    fun savedBounds_areReadBack() = runTest {
        val repository = DataStoreOverlayBoundsRepository(createDataStore())
        val bounds = OverlayBounds(xDp = 12f, yDp = 40.5f, widthDp = 320f, heightDp = 180f)

        repository.saveBounds(ScreenOrientation.Portrait, bounds)

        assertEquals(bounds, repository.getBounds(ScreenOrientation.Portrait))
    }

    @Test
    fun portraitAndLandscape_areRememberedSeparately() = runTest {
        val repository = DataStoreOverlayBoundsRepository(createDataStore())
        val portrait = OverlayBounds(0f, 30f, 400f, 200f)
        val landscape = OverlayBounds(100f, 10f, 500f, 150f)

        repository.saveBounds(ScreenOrientation.Portrait, portrait)
        repository.saveBounds(ScreenOrientation.Landscape, landscape)

        assertEquals(portrait, repository.getBounds(ScreenOrientation.Portrait))
        assertEquals(landscape, repository.getBounds(ScreenOrientation.Landscape))
    }

    @Test
    fun clearBounds_forgetsBothOrientations() = runTest {
        val repository = DataStoreOverlayBoundsRepository(createDataStore())
        repository.saveBounds(ScreenOrientation.Portrait, OverlayBounds(0f, 30f, 400f, 200f))
        repository.saveBounds(ScreenOrientation.Landscape, OverlayBounds(100f, 10f, 500f, 150f))

        repository.clearBounds()

        assertNull(repository.getBounds(ScreenOrientation.Portrait))
        assertNull(repository.getBounds(ScreenOrientation.Landscape))
    }

    @Test
    fun incompleteBounds_areIgnored() = runTest {
        val dataStore = createDataStore()
        dataStore.edit { it[floatPreferencesKey("overlayPortraitX")] = 10f }

        assertNull(DataStoreOverlayBoundsRepository(dataStore).getBounds(ScreenOrientation.Portrait))
    }
}

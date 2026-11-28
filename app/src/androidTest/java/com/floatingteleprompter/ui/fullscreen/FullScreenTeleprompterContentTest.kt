package com.floatingteleprompter.ui.fullscreen

import android.view.KeyEvent as NativeKeyEvent
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyPress
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.floatingteleprompter.R
import com.floatingteleprompter.domain.model.ReadingPreferences
import com.floatingteleprompter.scroll.ScrollPhase
import com.floatingteleprompter.scroll.ScrollState
import com.floatingteleprompter.teleprompter.TeleprompterUiState
import com.floatingteleprompter.ui.theme.TeleprompterTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FullScreenTeleprompterContentTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var speedUps = 0
    private var speedDowns = 0

    @Before
    fun setUp() {
        composeRule.setContent {
            TeleprompterTheme(dynamicColor = false) {
                FullScreenTeleprompterContent(
                    state = TeleprompterUiState("Intro", "Olá, pessoal! Hoje tem novidade.", ReadingPreferences()),
                    scrollState = remember { mutableStateOf(ScrollState(ScrollPhase.Ready, 0f, 30f)) },
                    onFrame = {},
                    onMaxOffsetChange = {},
                    onPausePointsChange = {},
                    onTogglePlayPause = {},
                    onPause = {},
                    onRestart = {},
                    onSpeedDown = { speedDowns++ },
                    onSpeedUp = { speedUps++ },
                    onFontSmaller = {},
                    onFontLarger = {},
                    onOrientationChange = {},
                    onClose = {},
                )
            }
        }
    }

    @Test
    fun volumeUp_speedsUp_andTheSystemVolumeIsLeftAlone() {
        assertTrue(press(NativeKeyEvent.ACTION_DOWN, NativeKeyEvent.KEYCODE_VOLUME_UP))
        assertTrue(press(NativeKeyEvent.ACTION_UP, NativeKeyEvent.KEYCODE_VOLUME_UP))

        assertEquals(1, speedUps)
        assertEquals(0, speedDowns)
    }

    @Test
    fun volumeDown_slowsDown() {
        assertTrue(press(NativeKeyEvent.ACTION_DOWN, NativeKeyEvent.KEYCODE_VOLUME_DOWN))
        assertTrue(press(NativeKeyEvent.ACTION_UP, NativeKeyEvent.KEYCODE_VOLUME_DOWN))

        assertEquals(1, speedDowns)
        assertEquals(0, speedUps)
    }

    @Test
    fun holdingAVolumeKey_keepsChangingTheSpeed() {
        repeat(3) { press(NativeKeyEvent.ACTION_DOWN, NativeKeyEvent.KEYCODE_VOLUME_UP, repeatCount = it) }
        press(NativeKeyEvent.ACTION_UP, NativeKeyEvent.KEYCODE_VOLUME_UP)

        assertEquals(3, speedUps)
    }

    @Test
    fun otherKeys_areLeftToTheSystem() {
        assertFalse(press(NativeKeyEvent.ACTION_DOWN, NativeKeyEvent.KEYCODE_SPACE))
        assertFalse(press(NativeKeyEvent.ACTION_DOWN, NativeKeyEvent.KEYCODE_PAGE_DOWN))

        assertEquals(0, speedUps + speedDowns)
    }

    @Test
    fun afterTappingTheControls_volumeKeysStillWork() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        composeRule.onNodeWithContentDescription(context.getString(R.string.fullscreen_display_settings))
            .performClick()
        composeRule.onNodeWithContentDescription(context.getString(R.string.fullscreen_font_larger))
            .performClick()

        assertTrue(press(NativeKeyEvent.ACTION_DOWN, NativeKeyEvent.KEYCODE_VOLUME_UP))

        assertEquals(1, speedUps)
    }

    /** Sends a key to whatever has the focus; returns whether it was consumed. */
    private fun press(action: Int, keyCode: Int, repeatCount: Int = 0): Boolean =
        composeRule.onRoot().performKeyPress(
            KeyEvent(NativeKeyEvent(0L, 0L, action, keyCode, repeatCount)),
        )
}

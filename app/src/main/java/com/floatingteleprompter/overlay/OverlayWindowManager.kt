package com.floatingteleprompter.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.util.Log
import android.view.Gravity
import android.view.WindowInsets
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import kotlin.math.roundToInt

/**
 * Adds and removes the floating teleprompter window.
 *
 * The window is a full-width strip right below the status bar, i.e. next to the front camera. It is not
 * focusable, so the camera app keeps the focus and receives every touch outside the strip.
 */
class OverlayWindowManager(private val context: Context) {

    private val windowManager = context.getSystemService(WindowManager::class.java)
    private var composeView: ComposeView? = null
    private var lifecycleOwner: OverlayLifecycleOwner? = null

    val isShowing: Boolean get() = composeView != null

    /** Returns false if the window could not be added (e.g. the overlay permission was revoked). */
    fun show(content: @Composable () -> Unit): Boolean {
        if (isShowing) return true
        val owner = OverlayLifecycleOwner().apply { onCreate() }
        val view = ComposeView(context).apply {
            owner.attachTo(this)
            setContent(content)
        }
        return try {
            windowManager.addView(view, layoutParams())
            owner.onResume()
            composeView = view
            lifecycleOwner = owner
            true
        } catch (e: WindowManager.BadTokenException) {
            Log.w(TAG, "Overlay window rejected; is the overlay permission granted?", e)
            owner.onDestroy()
            false
        } catch (e: SecurityException) {
            Log.w(TAG, "Overlay window rejected; is the overlay permission granted?", e)
            owner.onDestroy()
            false
        }
    }

    /** Recomputes position and size, e.g. after a rotation. */
    fun updateLayout() {
        composeView?.let { windowManager.updateViewLayout(it, layoutParams()) }
    }

    fun remove() {
        composeView?.let { windowManager.removeViewImmediate(it) }
        lifecycleOwner?.onDestroy()
        composeView = null
        lifecycleOwner = null
    }

    private fun layoutParams() = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        dpToPx(DEFAULT_HEIGHT_DP),
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // Position relative to the screen top ourselves instead of letting the system fit the insets.
            fitInsetsTypes = 0
            y = topInsetPx()
        }
    }

    /** Height of the status bar / camera cutout, so the strip starts right below the front camera. */
    private fun topInsetPx(): Int {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return 0
        return windowManager.currentWindowMetrics.windowInsets
            .getInsetsIgnoringVisibility(WindowInsets.Type.statusBars() or WindowInsets.Type.displayCutout())
            .top
    }

    private fun dpToPx(dp: Int): Int = (dp * context.resources.displayMetrics.density).roundToInt()

    private companion object {
        const val TAG = "OverlayWindowManager"
        const val DEFAULT_HEIGHT_DP = 180
    }
}

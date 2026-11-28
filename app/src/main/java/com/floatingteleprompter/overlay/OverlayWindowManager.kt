package com.floatingteleprompter.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.os.Build
import android.util.Log
import android.view.Display
import android.view.Gravity
import android.view.WindowInsets
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import com.floatingteleprompter.domain.model.OverlayBounds
import com.floatingteleprompter.domain.model.ScreenOrientation
import kotlin.math.roundToInt

/**
 * Adds, moves, resizes and removes the floating teleprompter window.
 *
 * The window is not focusable, so the camera app keeps the focus and receives every touch outside it. It
 * always stays inside the safe area (screen minus status bar, navigation bar and camera cutout); by default
 * it is a full-width strip right below the front camera.
 */
class OverlayWindowManager(context: Context) {

    // Android 11+: a window context is the supported way to add overlays from a Service, and keeps the
    // window metrics right after rotations.
    private val windowContext: Context =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val display = context.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
            context.createDisplayContext(display)
                .createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
        } else {
            context
        }
    private val windowManager = windowContext.getSystemService(WindowManager::class.java)
    private val density: Float get() = windowContext.resources.displayMetrics.density
    private val geometry: OverlayGeometry
        get() = OverlayGeometry(minWidth = MIN_WIDTH_DP * density, minHeight = MIN_HEIGHT_DP * density)

    private var composeView: ComposeView? = null
    private var lifecycleOwner: OverlayLifecycleOwner? = null
    private var rect = WindowRect(0f, 0f, 0f, 0f)
    private val layoutParams = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // Coordinates relative to the whole screen; the safe area keeps the window off the bars and cutout.
            fitInsetsTypes = 0
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
    }

    val isShowing: Boolean get() = composeView != null

    val orientation: ScreenOrientation
        get() = screenSize().let { (width, height) ->
            if (width > height) ScreenOrientation.Landscape else ScreenOrientation.Portrait
        }

    /**
     * Shows the window at [bounds] (or the default place when null). Returns false if the window could not
     * be added, e.g. the overlay permission was revoked.
     */
    fun show(bounds: OverlayBounds?, content: @Composable () -> Unit): Boolean {
        if (isShowing) return true
        rect = resolve(bounds)
        val owner = OverlayLifecycleOwner().apply { onCreate() }
        val view = ComposeView(windowContext).apply {
            owner.attachTo(this)
            setContent(content)
        }
        return try {
            windowManager.addView(view, layoutParams.withRect())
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

    /** Re-places the window, e.g. after a rotation, using the bounds saved for the current orientation. */
    fun setBounds(bounds: OverlayBounds?) {
        rect = resolve(bounds)
        updateLayout()
    }

    /** Follows a drag, in screen pixels. */
    fun moveBy(dx: Float, dy: Float) {
        rect = geometry.move(rect, dx, dy, safeArea())
        updateLayout()
    }

    /** Follows a drag on the resize knob, in screen pixels; the window stays horizontally centered. */
    fun resizeCenteredBy(dWidth: Float, dHeight: Float) {
        rect = geometry.resizeCentered(rect, dWidth, dHeight, safeArea())
        updateLayout()
    }

    /** Current position and size in dp, to be saved for the current orientation. */
    fun currentBounds(): OverlayBounds = OverlayBounds(
        xDp = rect.x / density,
        yDp = rect.y / density,
        widthDp = rect.width / density,
        heightDp = rect.height / density,
    )

    fun remove() {
        composeView?.let { windowManager.removeViewImmediate(it) }
        lifecycleOwner?.onDestroy()
        composeView = null
        lifecycleOwner = null
    }

    private fun resolve(bounds: OverlayBounds?): WindowRect {
        val area = safeArea()
        return if (bounds == null) {
            geometry.defaultRect(area, defaultHeight = DEFAULT_HEIGHT_DP * density)
        } else {
            geometry.fit(
                WindowRect(bounds.xDp * density, bounds.yDp * density, bounds.widthDp * density, bounds.heightDp * density),
                area,
            )
        }
    }

    private fun updateLayout() {
        composeView?.let { windowManager.updateViewLayout(it, layoutParams.withRect()) }
    }

    private fun WindowManager.LayoutParams.withRect() = apply {
        x = rect.x.roundToInt()
        y = rect.y.roundToInt()
        width = rect.width.roundToInt()
        height = rect.height.roundToInt()
    }

    private fun safeArea(): WindowRect {
        val (width, height) = screenSize()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return WindowRect(0f, 0f, width.toFloat(), height.toFloat())
        }
        val insets = windowManager.currentWindowMetrics.windowInsets.getInsetsIgnoringVisibility(
            WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars() or WindowInsets.Type.displayCutout(),
        )
        return WindowRect(
            x = insets.left.toFloat(),
            y = insets.top.toFloat(),
            width = (width - insets.left - insets.right).toFloat(),
            height = (height - insets.top - insets.bottom).toFloat(),
        )
    }

    private fun screenSize(): Pair<Int, Int> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            windowManager.currentWindowMetrics.bounds.let { it.width() to it.height() }
        } else {
            windowContext.resources.displayMetrics.let { it.widthPixels to it.heightPixels }
        }

    private companion object {
        const val TAG = "OverlayWindowManager"
        const val DEFAULT_HEIGHT_DP = 200
        const val MIN_WIDTH_DP = 300
        const val MIN_HEIGHT_DP = 100
    }
}

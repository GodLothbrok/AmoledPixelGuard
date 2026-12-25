package com.hafid.pixelguard

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent

class PixelAccessibilityService : AccessibilityService() {

    companion object {
        var instance: PixelAccessibilityService? = null
        var isRunning: Boolean = false
        var intervalMs: Long = 2000L
        var blockSize: Int = 2
        var alphaLevel: Int = 255
        var barsOnlyMode: Boolean = true
    }

    private lateinit var windowManager: WindowManager
    private var fullOverlayView: PixelGridView? = null
    private var statusBarOverlayView: PixelGridView? = null
    private var navBarOverlayView: PixelGridView? = null

    private val handler = Handler(Looper.getMainLooper())
    private var phase: Int = 0

    private val shiftRunnable = object : Runnable {
        override fun run() {
            phase = if (phase == 0) 1 else 0
            fullOverlayView?.updatePhase(phase)
            statusBarOverlayView?.updatePhase(phase)
            navBarOverlayView?.updatePhase(phase)
            handler.postDelayed(this, intervalMs)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        if (isRunning) {
            applyOverlayConfig()
        }
    }

    fun applyOverlayConfig() {
        removeAllOverlays()
        if (!isRunning) {
            handler.removeCallbacks(shiftRunnable)
            return
        }

        if (barsOnlyMode) {
            setupBarsOnlyOverlays()
        } else {
            setupFullScreenOverlay()
        }

        handler.removeCallbacks(shiftRunnable)
        handler.post(shiftRunnable)
    }

    private fun removeAllOverlays() {
        listOf(fullOverlayView, statusBarOverlayView, navBarOverlayView).forEach { view ->
            view?.let {
                if (it.isAttachedToWindow) {
                    try {
                        windowManager.removeView(it)
                    } catch (_: Exception) {}
                }
            }
        }
        fullOverlayView = null
        statusBarOverlayView = null
        navBarOverlayView = null
    }

    private fun createAccessibilityParams(width: Int, height: Int, gravity: Int): WindowManager.LayoutParams {
        return WindowManager.LayoutParams(
            width,
            height,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            this.gravity = gravity
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }

    private fun setupFullScreenOverlay() {
        fullOverlayView = PixelGridView(this).apply {
            configure(blockSize, alphaLevel)
        }
        val params = createAccessibilityParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            Gravity.TOP or Gravity.START
        )
        windowManager.addView(fullOverlayView, params)
    }

    private fun setupBarsOnlyOverlays() {
        val statusHeight = getSystemDimenPx("status_bar_height", 96)
        val navHeight = getSystemDimenPx("navigation_bar_height", 72)

        if (statusHeight > 0) {
            statusBarOverlayView = PixelGridView(this).apply {
                configure(blockSize, alphaLevel)
            }
            val topParams = createAccessibilityParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                statusHeight,
                Gravity.TOP or Gravity.START
            )
            windowManager.addView(statusBarOverlayView, topParams)
        }

        if (navHeight > 0) {
            navBarOverlayView = PixelGridView(this).apply {
                configure(blockSize, alphaLevel)
            }
            val bottomParams = createAccessibilityParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                navHeight,
                Gravity.BOTTOM or Gravity.START
            )
            windowManager.addView(navBarOverlayView, bottomParams)
        }
    }

    private fun getSystemDimenPx(name: String, fallbackPx: Int): Int {
        val resId = resources.getIdentifier(name, "dimen", "android")
        return if (resId > 0) resources.getDimensionPixelSize(resId) else fallbackPx
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Tidak perlu memproses event apa pun; cukup menjaga window tetap terpasang
    }

    override fun onInterrupt() {
        handler.removeCallbacks(shiftRunnable)
        removeAllOverlays()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        handler.removeCallbacks(shiftRunnable)
        removeAllOverlays()
        instance = null
        return super.onUnbind(intent)
    }

    private class PixelGridView(context: Context) : View(context) {
        private val paint = Paint().apply {
            isAntiAlias = false
            isFilterBitmap = false
            isDither = false
        }

        private var currentBlockSize = 2
        private var currentAlpha = 255
        private var currentPhase = 0

        fun configure(blockSize: Int, alpha: Int) {
            currentBlockSize = blockSize
            currentAlpha = alpha
            rebuildShader()
            invalidate()
        }

        fun updatePhase(phase: Int) {
            currentPhase = phase
            rebuildShader()
            invalidate()
        }

        private fun rebuildShader() {
            val tileSize = currentBlockSize * 2
            val bitmap = Bitmap.createBitmap(tileSize, tileSize, Bitmap.Config.ARGB_8888)
            val offColor = Color.argb(currentAlpha, 0, 0, 0)
            val onColor = Color.TRANSPARENT

            for (y in 0 until tileSize) {
                val by = y / currentBlockSize
                for (x in 0 until tileSize) {
                    val bx = x / currentBlockSize
                    val isBlocked = ((bx + by) % 2) == currentPhase
                    bitmap.setPixel(x, y, if (isBlocked) offColor else onColor)
                }
            }

            paint.shader = BitmapShader(bitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        }
    }
}

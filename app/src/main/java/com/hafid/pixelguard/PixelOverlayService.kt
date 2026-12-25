package com.hafid.pixelguard

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import androidx.core.app.NotificationCompat

class PixelOverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private var fullOverlayView: PixelGridView? = null
    private var statusBarOverlayView: PixelGridView? = null
    private var navBarOverlayView: PixelGridView? = null

    private val handler = Handler(Looper.getMainLooper())

    private var intervalMs: Long = 2000L
    private var blockSize: Int = 2
    private var alphaLevel: Int = 255
    private var barsOnlyMode: Boolean = false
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

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        startForegroundNotification()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        intent?.let {
            intervalMs = it.getLongExtra("INTERVAL_MS", 2000L).coerceAtLeast(250L)
            blockSize = it.getIntExtra("BLOCK_SIZE", 2).coerceIn(1, 8)
            alphaLevel = it.getIntExtra("ALPHA_LEVEL", 255).coerceIn(50, 255)
            barsOnlyMode = it.getBooleanExtra("BARS_ONLY", false)
        }

        removeAllOverlays()
        if (barsOnlyMode) {
            setupBarsOnlyOverlays()
        } else {
            setupFullScreenOverlay()
        }

        startForegroundNotification()
        handler.removeCallbacks(shiftRunnable)
        handler.post(shiftRunnable)
        return START_STICKY
    }

    private fun removeAllOverlays() {
        listOf(fullOverlayView, statusBarOverlayView, navBarOverlayView).forEach { view ->
            view?.let {
                if (it.isAttachedToWindow) {
                    windowManager.removeView(it)
                }
            }
        }
        fullOverlayView = null
        statusBarOverlayView = null
        navBarOverlayView = null
    }

    private fun createBaseLayoutParams(width: Int, height: Int, gravity: Int): WindowManager.LayoutParams {
        return WindowManager.LayoutParams(
            width,
            height,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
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
        val params = createBaseLayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            Gravity.TOP or Gravity.START
        )
        windowManager.addView(fullOverlayView, params)
    }

    private fun setupBarsOnlyOverlays() {
        val metrics = windowManager.currentWindowMetrics
        val insets = metrics.windowInsets.getInsetsIgnoringVisibility(
            WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars() or WindowInsets.Type.displayCutout()
        )

        val statusHeight = insets.top.coerceAtLeast(getFallbackDimension("status_bar_height", 96))
        val navHeight = insets.bottom.coerceAtLeast(getFallbackDimension("navigation_bar_height", 72))

        if (statusHeight > 0) {
            statusBarOverlayView = PixelGridView(this).apply {
                configure(blockSize, alphaLevel)
            }
            val topParams = createBaseLayoutParams(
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
            val bottomParams = createBaseLayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                navHeight,
                Gravity.BOTTOM or Gravity.START
            )
            windowManager.addView(navBarOverlayView, bottomParams)
        }
    }

    private fun getFallbackDimension(name: String, defaultPx: Int): Int {
        val resId = resources.getIdentifier(name, "dimen", "android")
        return if (resId > 0) resources.getDimensionPixelSize(resId) else defaultPx
    }

    private fun startForegroundNotification() {
        val channelId = "amoled_pixel_guard_channel"
        val channel = NotificationChannel(
            channelId,
            "AMOLED Pixel Guard Service",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Menjaga rotasi sub-piksel AMOLED agar tetap aktif"
        }

        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)

        val openAppIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, openAppIntent, PendingIntent.FLAG_IMMUTABLE
        )

        val modeText = if (barsOnlyMode) "Status & Nav Bar" else "Layar Penuh"
        val notification: Notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("AMOLED Pixel Guard ($modeText)")
            .setContentText("Rotasi piksel setiap ${intervalMs / 1000.0} detik")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()

        startForeground(101, notification)
    }

    override fun onDestroy() {
        handler.removeCallbacks(shiftRunnable)
        removeAllOverlays()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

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

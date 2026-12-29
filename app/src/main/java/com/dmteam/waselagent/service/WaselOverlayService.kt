package com.dmteam.waselagent.service

import android.animation.ValueAnimator
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import com.dmteam.waselagent.WaselApp
import com.dmteam.waselagent.core.AgentMode
import com.dmteam.waselagent.core.AgentState
import com.dmteam.waselagent.core.OrbStatus
import com.dmteam.waselagent.live.AudioEngine
import com.dmteam.waselagent.live.WaselLiveClient
import com.dmteam.waselagent.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class WaselOverlayService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var wm: WindowManager
    private lateinit var container: LinearLayout
    private lateinit var orbView: TextView
    private lateinit var statusPill: TextView
    private lateinit var audio: AudioEngine
    private lateinit var liveClient: WaselLiveClient

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        audio = AudioEngine()
        liveClient = WaselLiveClient(this, scope, audio)

        startForeground(201, buildNotification())
        attachOrbWithPill()
        AgentState.setOverlayRunning(true)

        scope.launch {
            AgentState.status.collectLatest { st ->
                val (emoji, hex) = when (st) {
                    OrbStatus.IDLE -> "W" to "#0F172A"
                    OrbStatus.LISTENING -> "●" to "#00E5FF"
                    OrbStatus.THINKING -> "◌" to "#8B5CF6"
                    OrbStatus.ACTING -> "⚡" to "#10B981"
                    OrbStatus.NEEDS_CONFIRMATION -> "!" to "#F59E0B"
                    OrbStatus.ERROR -> "×" to "#EF4444"
                }
                orbView.text = emoji
                (orbView.background as? GradientDrawable)?.setColor(Color.parseColor(hex))
                statusPill.visibility = if (st == OrbStatus.IDLE) View.GONE else View.VISIBLE
            }
        }

        scope.launch {
            AgentState.lastTranscript.collectLatest { txt ->
                statusPill.text = txt.take(44)
            }
        }

        scope.launch {
            AgentState.rippleEvents.collectLatest { ev ->
                showTapRipple(ev.x, ev.y)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val customKey = intent?.getStringExtra(EXTRA_GEMINI_KEY)
        if (intent?.action == ACTION_TOGGLE_LIVE) {
            toggleSession(customKey)
        }
        return START_STICKY
    }

    private fun toggleSession(customKey: String? = null) {
        if (AgentState.mode.value == AgentMode.LOCAL_ONLY) {
            AgentState.setTranscript("وضع سريع أوفلاين — اكتب الأمر جوه التطبيق")
            return
        }
        if (AgentState.status.value == OrbStatus.IDLE || AgentState.status.value == OrbStatus.ERROR) {
            liveClient.connect(customKey)
        } else {
            liveClient.disconnect()
        }
    }

    private fun attachOrbWithPill() {
        val d = resources.displayMetrics.density
        container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        statusPill = TextView(this).apply {
            text = "سامعك..."
            textSize = 11f
            setTextColor(Color.WHITE)
            setPadding((10 * d).toInt(), (6 * d).toInt(), (10 * d).toInt(), (6 * d).toInt())
            visibility = View.GONE
            background = GradientDrawable().apply {
                cornerRadius = 24 * d
                setColor(Color.parseColor("#E60F172A"))
                setStroke(2, Color.parseColor("#00E5FF"))
            }
        }

        val sizePx = (56 * d).toInt()
        orbView = TextView(this).apply {
            text = "W"
            textSize = 20f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#0F172A"))
                setStroke(4, Color.parseColor("#00E5FF"))
            }
            elevation = 18f
        }

        container.addView(statusPill)
        val lp = LinearLayout.LayoutParams(sizePx, sizePx).apply {
            marginStart = (6 * d).toInt()
        }
        container.addView(orbView, lp)

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = 20
            y = 400
        }

        var initX = 0
        var initY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false

        orbView.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    initX = params.x
                    initY = params.y
                    touchX = e.rawX
                    touchY = e.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (touchX - e.rawX).toInt()
                    val dy = (e.rawY - touchY).toInt()
                    if (kotlin.math.abs(dx) > 10 || kotlin.math.abs(dy) > 10) moved = true
                    params.x = initX + dx
                    params.y = initY + dy
                    wm.updateViewLayout(container, params)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        toggleSession()
                    } else {
                        // Magnetic edge snap
                        params.x = if (params.x < resources.displayMetrics.widthPixels / 2) 20 else resources.displayMetrics.widthPixels - 180
                        runCatching { wm.updateViewLayout(container, params) }
                    }
                    true
                }
                else -> false
            }
        }

        wm.addView(container, params)
    }

    private fun showTapRipple(x: Float, y: Float) {
        val size = (96 * resources.displayMetrics.density).toInt()
        val ripple = object : View(this) {
            var progress = 0f
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 6f
                color = Color.parseColor("#00E5FF")
            }

            override fun onDraw(canvas: Canvas) {
                val r = (size / 2f) * (0.25f + 0.7f * progress)
                paint.alpha = ((1f - progress) * 255).toInt()
                canvas.drawCircle(width / 2f, height / 2f, r, paint)
            }
        }

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val lp = WindowManager.LayoutParams(
            size,
            size,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            this.x = (x - size / 2f).toInt()
            this.y = (y - size / 2f).toInt()
        }

        runCatching { wm.addView(ripple, lp) }.onFailure { return }
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 380L
            addUpdateListener {
                ripple.progress = it.animatedValue as Float
                ripple.invalidate()
                if (ripple.progress >= 1f) {
                    runCatching { wm.removeView(ripple) }
                }
            }
            start()
        }
    }

    private fun buildNotification(): Notification {
        val pi = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Builder(this, WaselApp.CHANNEL_ID)
            .setContentTitle("WASEL Agent v2 شغال في الخلفية")
            .setContentText("اضغط على WASEL Orb أو من لوحة الإشعارات")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentIntent(pi)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        super.onDestroy()
        liveClient.disconnect()
        runCatching { wm.removeView(container) }
        AgentState.setOverlayRunning(false)
        scope.cancel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_TOGGLE_LIVE = "com.dmteam.waselagent.TOGGLE_LIVE"
        const val EXTRA_GEMINI_KEY = "gemini_api_key"
    }
}

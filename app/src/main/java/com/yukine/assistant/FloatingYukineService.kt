package com.yukine.assistant

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.abs

class FloatingYukineService : Service() {

    private data class MoodState(val drawableRes: Int, val line: String)

    companion object {
        const val CHANNEL_ID = "yukine_overlay_channel"
        const val NOTIFICATION_ID = 101
        const val ACTION_STOP = "com.yukine.assistant.ACTION_STOP"
        const val ACTION_RESIZE = "com.yukine.assistant.ACTION_RESIZE"
        @Volatile
        var isRunning = false
    }

    private lateinit var windowManager: WindowManager
    private lateinit var params: WindowManager.LayoutParams
    private lateinit var container: LinearLayout
    private lateinit var avatarView: ImageView
    private lateinit var bubbleView: TextView

    private val handler = Handler(Looper.getMainLooper())
    private val hideBubbleRunnable = Runnable {
        bubbleView.visibility = View.GONE
        avatarView.setImageResource(R.drawable.yukine_smile)
    }

    private val moods = listOf(
        MoodState(R.drawable.yukine_smile, "你好呀！终于见到你啦，今天也让我陪着你吧！♪"),
        MoodState(R.drawable.yukine_happy, "おはよう～今天也要元气满满哦！"),
        MoodState(R.drawable.yukine_wink, "需要我帮你查资料、整理想法，还是只是聊聊天呀？"),
        MoodState(R.drawable.yukine_shy, "一直这么看着雪音的话……会有点害羞的啦。えへへ～"),
        MoodState(R.drawable.yukine_happy, "ありがとう！一直陪伴在你身边，我很开心呢。")
    )
    private var moodIndex = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification())
        setupFloatingView()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_RESIZE -> {
                if (::avatarView.isInitialized) {
                    applyAvatarSize()
                    windowManager.updateViewLayout(container, params)
                }
            }
        }
        return START_STICKY
    }

    private fun setupFloatingView() {
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }

        val bubbleBg = GradientDrawable().apply {
            setColor(Color.parseColor("#EBF4FF"))
            cornerRadius = 28f
            setStroke(2, Color.parseColor("#9CC2FF"))
        }

        bubbleView = TextView(this).apply {
            text = moods[0].line
            textSize = 12f
            setTextColor(Color.parseColor("#2A3B5C"))
            background = bubbleBg
            setPadding(24, 14, 24, 14)
            maxWidth = dp(190)
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(4)
            }
        }

        avatarView = ImageView(this).apply {
            setImageResource(R.drawable.yukine_smile)
            adjustViewBounds = true
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        applyAvatarSize()

        container.addView(bubbleView)
        container.addView(avatarView)

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.END
            x = dp(8)
            y = dp(48)
        }

        attachTouchListener()
        windowManager.addView(container, params)
        showNextMood()
    }

    private fun applyAvatarSize() {
        val prefs = getSharedPreferences("yukine_prefs", MODE_PRIVATE)
        val heightDp = prefs.getInt("size_dp", 180)
        val widthDp = (heightDp * 3) / 4
        avatarView.layoutParams = LinearLayout.LayoutParams(dp(widthDp), dp(heightDp))
    }

    private fun attachTouchListener() {
        var initialX = 0
        var initialY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false
        var downTime = 0L

        avatarView.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    downTime = System.currentTimeMillis()
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (touchX - event.rawX).toInt()
                    val dy = (touchY - event.rawY).toInt()
                    if (abs(dx) > 10 || abs(dy) > 10) {
                        moved = true
                    }
                    params.x = (initialX + dx).coerceAtLeast(0)
                    params.y = (initialY + dy).coerceAtLeast(0)
                    windowManager.updateViewLayout(container, params)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val elapsed = System.currentTimeMillis() - downTime
                    if (!moved) {
                        if (elapsed > 600) {
                            val openIntent = Intent(this, MainActivity::class.java).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            startActivity(openIntent)
                        } else {
                            showNextMood()
                        }
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun showNextMood() {
                handler.removeCallbacks(hideBubbleRunnable)
        val mood = moods[moodIndex % moods.size]
        moodIndex++
        avatarView.setImageResource(mood.drawableRes)
        bubbleView.text = mood.line
        bubbleView.visibility = View.VISIBLE
        handler.postDelayed(hideBubbleRunnable, 4000)
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "雪音悬浮助手",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openPending = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val stopPending = PendingIntent.getService(
            this, 1,
            Intent(this, FloatingYukineService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE
        )

        return Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("雪音正在屏幕右下角陪着你")
            .setContentText("点击打开设置，或从这里关闭悬浮窗")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentIntent(openPending)
            .addAction(Notification.Action.Builder(null, "关闭雪音", stopPending).build())
            .build()
    }

    override fun onDestroy() {
        super.onDestroy()
        isRunning = false
        handler.removeCallbacks(hideBubbleRunnable)
        if (::container.isInitialized) {
            windowManager.removeView(container)
        }
    }
}


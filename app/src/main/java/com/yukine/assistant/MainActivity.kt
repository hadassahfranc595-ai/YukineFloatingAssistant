package com.yukine.assistant

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("yukine_prefs", MODE_PRIVATE)
        val savedSizeDp = prefs.getInt("size_dp", 180)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(64, 96, 64, 64)
            setBackgroundColor(Color.parseColor("#F3F7FC"))
        }

        val avatar = ImageView(this).apply {
            setImageResource(R.drawable.yukine_smile)
            adjustViewBounds = true
            layoutParams = LinearLayout.LayoutParams(420, 560).apply {
                bottomMargin = 28
            }
        }

        val title = TextView(this).apply {
            text = "雪音（Yukine）悬浮助手"
            textSize = 22f
            setTextColor(Color.parseColor("#2A3B5C"))
            paint.isFakeBoldText = true
            gravity = Gravity.CENTER
        }

        val subtitle = TextView(this).apply {
            text = "银白如雪，温柔如风。（v1.1 · 4 表情切换）"
            textSize = 14f
            setTextColor(Color.parseColor("#6B7D9E"))
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 28)
        }

        statusText = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.parseColor("#4B6085"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 28)
        }

        val sizeLabel = TextView(this).apply {
            text = "人物大小：${savedSizeDp} dp"
            textSize = 14f
            setTextColor(Color.parseColor("#3B4E70"))
        }

        val seekBar = SeekBar(this).apply {
            max = 180
            progress = (savedSizeDp - 120).coerceIn(0, 180)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 8
                bottomMargin = 36
            }
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    val dp = progress + 120
                    sizeLabel.text = "人物大小：${dp} dp"
                    prefs.edit().putInt("size_dp", dp).apply()
                    if (FloatingYukineService.isRunning) {
                        val intent = Intent(this@MainActivity, FloatingYukineService::class.java)
                        intent.action = FloatingYukineService.ACTION_RESIZE
                        startService(intent)
                    }
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }

        val startBtn = makeButton("召唤雪音（开启悬浮窗）", "#6C9EFF") {
            if (!Settings.canDrawOverlays(this)) {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
                return@makeButton
            }
            requestNotificationIfNeeded()
            val intent = Intent(this, FloatingYukineService::class.java)
            ContextCompat.startForegroundService(this, intent)
            updateStatus()
        }

        val stopBtn = makeButton("让雪音先休息（关闭悬浮窗）", "#94A3B8") {
            stopService(Intent(this, FloatingYukineService::class.java))
            updateStatus()
        }

        val tips = TextView(this).apply {
            text = "提示：开启后雪音会出现在右下角。\n拖动可移动位置，轻点可同步切换表情和台词，\n长按可打开设置页。"
            textSize = 12f
            setTextColor(Color.parseColor("#6B7D9E"))
            gravity = Gravity.CENTER
            setPadding(0, 32, 0, 0)
        }

        root.addView(avatar)
        root.addView(title)
        root.addView(subtitle)
        root.addView(statusText)
        root.addView(sizeLabel)
        root.addView(seekBar)
        root.addView(startBtn)
        root.addView(stopBtn)
        root.addView(tips)

        setContentView(root)
        updateStatus()
    }

    override fun onResume() {
        super.onResume()
        updateStatus()
    }

    private fun updateStatus() {
        val hasOverlay = Settings.canDrawOverlays(this)
        statusText.text = when {
            !hasOverlay -> "状态：还没有悬浮窗权限，点击上方按钮前往授权"
            FloatingYukineService.isRunning -> "状态：雪音正在屏幕右下角陪着你 ♪"
            else -> "状态：已就绪，点击下方按钮即可召唤雪音"
        }
    }

    private fun requestNotificationIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    1001
                )
            }
        }
    }

    private fun makeButton(label: String, hexColor: String, onClick: () -> Unit): Button {
        val bg = GradientDrawable().apply {
            setColor(Color.parseColor(hexColor))
            cornerRadius = 32f
        }
        return Button(this).apply {
            text = label
            setTextColor(Color.WHITE)
            textSize = 15f
            isAllCaps = false
            background = bg
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = 20
            }
            setOnClickListener { onClick() }
        }
    }
}

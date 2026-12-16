package com.cozychat

import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.WindowManager
import android.view.View
import android.view.MotionEvent
import android.widget.LinearLayout
import android.widget.TextView
import android.graphics.Color
import kotlin.math.abs

class FloatingCallPillService : Service() {
    private lateinit var wm: WindowManager
    private var pill: View? = null
    private var timer: TextView? = null
    private var caller: TextView? = null
    private val handler = Handler(Looper.getMainLooper())
    private val update = object : Runnable {
        override fun run() {
            val c = appHolder?.call
            if (c == null || appHolder?.callMinimized != true) { stopSelf(); return }
            caller?.text = c.name
            timer?.text = if (c.ok) fmtDur(c.secs) else c.status
            handler.postDelayed(this, 1000)
        }
    }
    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT < 26 || !android.provider.Settings.canDrawOverlays(this)) { stopSelf(); return }
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(14, 9, 18, 9); elevation = 12f
            background = GradientDrawable().apply { shape = GradientDrawable.RECTANGLE; cornerRadius = 70f; setColor(0xEDEFE9F7.toInt()); setStroke(1, 0x55FFFFFF) }
        }
        val avatar = TextView(this).apply {
            text = appHolder?.call?.emoji ?: "📞"; textSize = 22f; gravity = Gravity.CENTER; setTextColor(Color.BLACK)
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0xFFFFD9E8.toInt()) }
        }
        row.addView(avatar, LinearLayout.LayoutParams(44,44))
        val labels = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(12,0,0,0) }
        caller = TextView(this).apply { textSize = 14f; setTextColor(0xFF30283A.toInt()); setTypeface(null,1) }
        timer = TextView(this).apply { textSize = 11f; setTextColor(0xFF665D70.toInt()) }
        labels.addView(caller); labels.addView(timer); row.addView(labels)
        row.setOnClickListener {
            startActivity(Intent(this, MainActivity::class.java).apply {
                putExtra("cozy_call_action","open")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            })
            stopSelf()
        }
        val p = WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL; y = 90 }
        var downX=0f; var downY=0f; var sx=0; var sy=0
        row.setOnTouchListener { v,e -> when(e.action) {
            MotionEvent.ACTION_DOWN -> { downX=e.rawX; downY=e.rawY; sx=p.x; sy=p.y; true }
            MotionEvent.ACTION_MOVE -> { p.x=sx+(e.rawX-downX).toInt(); p.y=sy+(e.rawY-downY).toInt(); wm.updateViewLayout(row,p); true }
            MotionEvent.ACTION_UP -> { if(abs(e.rawX-downX)<8 && abs(e.rawY-downY)<8) v.performClick(); true }
            else -> false
        } }
        pill=row; wm.addView(row,p); handler.post(update)
    }
    override fun onDestroy() { handler.removeCallbacks(update); pill?.let { try { wm.removeView(it) } catch (_:Exception){} }; pill=null; super.onDestroy() }
    override fun onBind(intent: Intent?): IBinder? = null
}
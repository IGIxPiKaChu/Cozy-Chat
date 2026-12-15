package com.cozychat

import android.app.*
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.delay

/** Permission-gated call overlay. Does not inspect other apps or request Accessibility access. */
class CallOverlayService : LifecycleService() {
    private lateinit var wm: WindowManager
    private var root: ComposeView? = null
    private var name = "Call"
    private var avatar = "👤"
    private var seconds by mutableIntStateOf(0)
    private var connected = false
    private var held by mutableStateOf(false)
    private var expanded by mutableStateOf(false)

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(NotificationChannel("cozy_overlay", "Floating call", NotificationManager.IMPORTANCE_LOW))
        }
        val open = PendingIntent.getActivity(this, 6201, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(this, "cozy_overlay")
            .setSmallIcon(android.R.drawable.sym_action_call).setContentTitle("CozyChat call")
            .setContentText("Floating call controls are active").setContentIntent(open)
            .setOngoing(true).setCategory(NotificationCompat.CATEGORY_CALL).build()
        startForeground(6201, notification)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            sendBroadcast(Intent(CallIslandAccessibilityService.ACTION_HIDE).setPackage(packageName))
            removeWindow()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        name = intent?.getStringExtra(EXTRA_NAME) ?: name
        avatar = intent?.getStringExtra(EXTRA_AVATAR) ?: avatar
        seconds = intent?.getIntExtra(EXTRA_SECONDS, seconds) ?: seconds
        connected = intent?.getBooleanExtra(EXTRA_CONNECTED, connected) ?: connected
        held = intent?.getBooleanExtra(EXTRA_HELD, held) ?: held
        val islandIntent = Intent(CallIslandAccessibilityService.ACTION_SHOW)
            .setPackage(packageName)
            .putExtra(EXTRA_NAME, name)
            .putExtra(EXTRA_AVATAR, avatar)
            .putExtra(EXTRA_SECONDS, seconds)
            .putExtra(EXTRA_CONNECTED, connected)
            .putExtra(EXTRA_HELD, held)
            .putExtra(CallIslandAccessibilityService.EXTRA_INCOMING, intent?.getBooleanExtra(CallIslandAccessibilityService.EXTRA_INCOMING, false) ?: false)
        if (CallIslandAccessibilityService.isEnabled(this)) {
            removeWindow()
            sendBroadcast(islandIntent)
            return START_NOT_STICKY
        }
        sendBroadcast(Intent(CallIslandAccessibilityService.ACTION_HIDE).setPackage(packageName))
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return START_NOT_STICKY }
        if (root == null) {
            val view = ComposeView(this)
            view.setViewTreeLifecycleOwner(this)
            view.setContent { Pill() }
            val p = WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                y = (resources.displayMetrics.density * 42).toInt()
            }
            try {
                wm.addView(view, p)
                root = view
                if (Build.VERSION.SDK_INT >= 28) {
                    view.setOnApplyWindowInsetsListener { v, insets ->
                        val width = resources.displayMetrics.widthPixels
                        val centered = insets.displayCutout?.boundingRects?.any { rect ->
                            rect.width() > 0 && rect.centerX() in (width * 0.35f).toInt()..(width * 0.65f).toInt()
                        } == true
                        p.gravity = if (centered) Gravity.TOP or Gravity.CENTER_HORIZONTAL else Gravity.BOTTOM or Gravity.END
                        p.y = (resources.displayMetrics.density * if (centered) 4 else 24).toInt()
                        try { wm.updateViewLayout(v, p) } catch (_: Exception) {}
                        insets
                    }
                    view.requestApplyInsets()
                }
            } catch (_: Exception) { stopSelf() }
        } else root?.invalidate()
        return START_NOT_STICKY
    }

    @Composable private fun Pill() {
        LaunchedEffect(connected, held) {
            while (connected && !held) { delay(1000); seconds++ }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.widthIn(min = if (expanded) 280.dp else 118.dp, max = 340.dp)
                .background(Color(0xFF111116), RoundedCornerShape(32.dp))
                .border(1.dp, Color.White.copy(alpha = .15f), RoundedCornerShape(32.dp))
                .clickable { expanded = !expanded }.padding(11.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(34.dp).background(Color(0xFF34313F), CircleShape), contentAlignment = Alignment.Center) { Text(avatar, fontSize = 19.sp) }
                if (expanded) {
                    Column(Modifier.weight(1f)) {
                        Text(name, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text(if (held) "On hold" else if (connected) timeText(seconds) else "Calling…", color = Color.LightGray, fontSize = 12.sp)
                    }
                    PillButton("↗") { sendAction("open") }
                    PillButton("✕", Color(0xFFE94D64)) { sendAction("end") }
                } else Text(if (connected) timeText(seconds) else "Calling…", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
            if (expanded) Row(Modifier.padding(top = 8.dp).background(Color(0xFF191920), RoundedCornerShape(22.dp)).padding(10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PillAction("🔊", "Speaker") { sendAction("speaker") }
                PillAction("🎙", "Mute") { sendAction("mute") }
                PillAction(if (held) "▶" else "Ⅱ", if (held) "Resume" else "Hold") { held = !held; sendAction("hold") }
                PillAction("↗", "Full screen") { sendAction("open") }
            }
        }
    }

    @Composable private fun PillButton(label: String, color: Color = Color(0xFF303039), action: () -> Unit) {
        Box(Modifier.size(34.dp).background(color, CircleShape).clickable(onClick = action), contentAlignment = Alignment.Center) { Text(label, color = Color.White, fontWeight = FontWeight.Bold) }
    }
    @Composable private fun PillAction(icon: String, label: String, action: () -> Unit) {
        Column(Modifier.width(58.dp).clickable(onClick = action), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(icon, color = Color.White, fontSize = 18.sp); Text(label, color = Color.White, fontSize = 10.sp, maxLines = 1)
        }
    }
    private fun sendAction(action: String) {
        if (action == "open") {
            val i = Intent(this, MainActivity::class.java).putExtra("cozy_call_action", action)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            try { startActivity(i) } catch (_: Exception) {}
        } else {
            sendBroadcast(Intent(ACTION_CONTROL).setPackage(packageName).putExtra("cozy_call_action", action))
        }
    }
    private fun removeWindow() { root?.let { try { wm.removeView(it) } catch (_: Exception) {} }; root = null }
    override fun onDestroy() {
        sendBroadcast(Intent(CallIslandAccessibilityService.ACTION_HIDE).setPackage(packageName))
        removeWindow()
        super.onDestroy()
    }

    private fun timeText(s: Int) = "%d:%02d".format(s / 60, s % 60)
    companion object {
        const val ACTION_STOP = "com.cozychat.STOP_CALL_OVERLAY"
        const val ACTION_CONTROL = "com.cozychat.CALL_OVERLAY_CONTROL"
        const val EXTRA_NAME = "call_name"
        const val EXTRA_AVATAR = "call_avatar"
        const val EXTRA_SECONDS = "call_seconds"
        const val EXTRA_CONNECTED = "call_connected"
        const val EXTRA_HELD = "call_held"
    }
}
package com.cozychat

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import kotlinx.coroutines.delay

/**
 * Draws the active CozyChat call island over other apps.
 *
 * This service receives only window-state events and never retrieves app window content.
 * It is enabled explicitly by the user in Android Accessibility settings.
 */
class CallIslandAccessibilityService : AccessibilityService(), LifecycleOwner {
    private val lifecycleRegistry = LifecycleRegistry(this)
    override val lifecycle: Lifecycle get() = lifecycleRegistry

    private lateinit var windowManager: WindowManager
    private var islandView: ComposeView? = null
    private var callState by mutableStateOf(IslandCallState())
    private var receiverRegistered = false

    private val islandReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                ACTION_SHOW, ACTION_UPDATE -> {
                    callState = callState.copy(
                        active = true,
                        name = intent.getStringExtra(CallOverlayService.EXTRA_NAME) ?: callState.name,
                        avatar = intent.getStringExtra(CallOverlayService.EXTRA_AVATAR) ?: callState.avatar,
                        seconds = intent.getIntExtra(CallOverlayService.EXTRA_SECONDS, callState.seconds),
                        connected = intent.getBooleanExtra(CallOverlayService.EXTRA_CONNECTED, callState.connected),
                        held = intent.getBooleanExtra(CallOverlayService.EXTRA_HELD, callState.held),
                        incoming = intent.getBooleanExtra(EXTRA_INCOMING, callState.incoming)
                    )
                    attachIsland()
                }
                CallOverlayService.ACTION_CONTROL -> {
                    appHolder?.handleCallNotificationAction(intent.getStringExtra("cozy_call_action"))
                    val active = appHolder?.call
                    if (active == null) {
                        callState = IslandCallState()
                        detachIsland()
                    } else {
                        callState = callState.copy(
                            name = active.name,
                            avatar = active.emoji,
                            seconds = active.secs,
                            connected = active.ok,
                            held = active.held,
                            incoming = active.incoming,
                            speaker = active.sp,
                            muted = active.mu
                        )
                    }
                }
                ACTION_HIDE -> {
                    callState = IslandCallState()
                    detachIsland()
                }
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        lifecycleRegistry.currentState = Lifecycle.State.CREATED
        lifecycleRegistry.currentState = Lifecycle.State.STARTED
        lifecycleRegistry.currentState = Lifecycle.State.RESUMED
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        val filter = IntentFilter().apply {
            addAction(ACTION_SHOW)
            addAction(ACTION_UPDATE)
            addAction(ACTION_HIDE)
            addAction(CallOverlayService.ACTION_CONTROL)
        }
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(islandReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(islandReceiver, filter)
        }
        receiverRegistered = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Deliberately do not inspect event text, package names, or the active app's UI.
    }

    override fun onInterrupt() = Unit

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        islandView?.let { view ->
            val params = view.layoutParams as? WindowManager.LayoutParams ?: return
            params.y = islandTopOffset()
            try { windowManager.updateViewLayout(view, params) } catch (_: Exception) {}
        }
    }

    private fun attachIsland() {
        val existing = islandView
        if (existing != null) {
            existing.invalidate()
            return
        }

        val view = ComposeView(this)
        view.setViewTreeLifecycleOwner(this)
        view.setContent {
            GlobalCallIsland(
                state = callState,
                onTick = { callState = callState.copy(seconds = callState.seconds + 1) },
                onAction = { action ->
                callState = when (action) {
                    "speaker" -> callState.copy(speaker = !callState.speaker)
                    "mute" -> callState.copy(muted = !callState.muted)
                    "hold" -> callState.copy(held = !callState.held)
                    "answer" -> callState.copy(connected = true, incoming = false, seconds = 0)
                    else -> callState
                }
                performIslandAction(action)
            }
            )
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = islandTopOffset()
            if (Build.VERSION.SDK_INT >= 28) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            }
            title = "CozyChat call island"
        }

        try {
            windowManager.addView(view, params)
            islandView = view
        } catch (_: Exception) {
            islandView = null
        }
    }

    private fun islandTopOffset(): Int {
        val density = resources.displayMetrics.density
        if (Build.VERSION.SDK_INT >= 30) {
            val metrics = windowManager.currentWindowMetrics
            val cutout = metrics.windowInsets.displayCutout
            val centerCutout = cutout?.boundingRects?.any { rect ->
                rect.width() > 0 && rect.centerX() in
                    (metrics.bounds.width() * 0.35f).toInt()..(metrics.bounds.width() * 0.65f).toInt()
            } == true
            if (centerCutout) return 0
        }
        val id = resources.getIdentifier("status_bar_height", "dimen", "android")
        val statusBarHeight = if (id != 0) resources.getDimensionPixelSize(id) else (24 * density).toInt()
        return statusBarHeight + (4 * density).toInt()
    }

    private fun performIslandAction(action: String) {
        when (action) {
            "open" -> {
                val intent = Intent(this, MainActivity::class.java).apply {
                    putExtra("cozy_call_action", "open")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
                try { startActivity(intent) } catch (_: Exception) {}
            }
            else -> sendBroadcast(
                Intent(CallOverlayService.ACTION_CONTROL)
                    .setPackage(packageName)
                    .putExtra("cozy_call_action", action)
            )
        }
    }

    private fun detachIsland() {
        islandView?.let { try { windowManager.removeView(it) } catch (_: Exception) {} }
        islandView = null
    }

    override fun onDestroy() {
        if (receiverRegistered) {
            try { unregisterReceiver(islandReceiver) } catch (_: Exception) {}
            receiverRegistered = false
        }
        detachIsland()
        lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
        super.onDestroy()
    }

    companion object {
        const val ACTION_SHOW = "com.cozychat.CALL_ISLAND_SHOW"
        const val ACTION_UPDATE = "com.cozychat.CALL_ISLAND_UPDATE"
        const val ACTION_HIDE = "com.cozychat.CALL_ISLAND_HIDE"
        const val EXTRA_INCOMING = "call_incoming"

        fun isEnabled(context: Context): Boolean {
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ).orEmpty()
            val target = ComponentName(context, CallIslandAccessibilityService::class.java).flattenToString()
            val shortTarget = ComponentName(context, CallIslandAccessibilityService::class.java).flattenToShortString()
            return enabled.split(':').any {
                it.equals(target, ignoreCase = true) || it.equals(shortTarget, ignoreCase = true)
            }
        }
    }
}

private data class IslandCallState(
    val active: Boolean = false,
    val name: String = "Call",
    val avatar: String = "👤",
    val seconds: Int = 0,
    val connected: Boolean = false,
    val held: Boolean = false,
    val incoming: Boolean = false,
    val speaker: Boolean = false,
    val muted: Boolean = false
)

@Composable
private fun GlobalCallIsland(
    state: IslandCallState,
    onTick: () -> Unit,
    onAction: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    LaunchedEffect(state.connected, state.held, state.incoming) {
        while (state.active && state.connected && !state.held) {
            delay(1000)
            onTick()
        }
    }

    val shape = RoundedCornerShape(if (expanded) 28.dp else 34.dp)
    Column(
        modifier = Modifier
            .widthIn(min = 184.dp, max = 354.dp)
            .animateContentSize(spring(dampingRatio = 0.82f, stiffness = 430f))
            .clip(shape)
            .background(Color(0xFF111116))
            .border(1.dp, Color.White.copy(alpha = 0.16f), shape)
            .clickable { expanded = !expanded }
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier.size(38.dp).background(Color(0xFF34313F), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(state.avatar, fontSize = 21.sp)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    state.name,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    when {
                        state.incoming && !state.connected -> "Incoming call"
                        state.held -> "On hold"
                        state.connected -> timeLabel(state.seconds)
                        else -> "Connecting…"
                    },
                    color = Color(0xFFD0D0D8),
                    fontSize = 12.sp,
                    maxLines = 1
                )
            }
            if (expanded) {
                IslandRoundButton("↗", Color(0xFF303039)) { onAction("open") }
                IslandRoundButton("✕", Color(0xFFE84D64)) { onAction(if (state.incoming && !state.connected) "decline" else "end") }
            } else {
                Text(
                    if (state.connected) timeLabel(state.seconds) else "LIVE",
                    color = Color(0xFFFFC34D),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(140)) + expandVertically(spring(dampingRatio = 0.82f, stiffness = 430f)),
            exit = fadeOut(tween(100)) + shrinkVertically(tween(160))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Spacer(Modifier.size(9.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.12f)))
                Spacer(Modifier.size(8.dp))
                if (state.incoming && !state.connected) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        IslandTextButton("Answer", Color(0xFF2C9B67), Modifier.weight(1f)) { onAction("answer") }
                        IslandTextButton("Decline", Color(0xFFE84D64), Modifier.weight(1f)) { onAction("decline") }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IslandActionButton("🔊", "Speaker", state.speaker) { onAction("speaker") }
                        IslandActionButton("🎙", "Mute", state.muted) { onAction("mute") }
                        IslandActionButton(if (state.held) "▶" else "Ⅱ", if (state.held) "Resume" else "Hold", state.held) { onAction("hold") }
                        IslandActionButton("↗", "Full screen", false) { onAction("open") }
                    }
                }
            }
        }
    }
}

@Composable
private fun IslandRoundButton(label: String, color: Color, onClick: () -> Unit) {
    Box(
        Modifier.size(34.dp).background(color, CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

@Composable
private fun IslandActionButton(icon: String, label: String, active: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier.width(68.dp).clickable(onClick = onClick).padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            Modifier.size(40.dp).background(
                if (active) Color(0xFFFFB52E) else Color(0xFF2C2C35),
                CircleShape
            ),
            contentAlignment = Alignment.Center
        ) {
            Text(icon, color = if (active) Color(0xFF211A12) else Color.White, fontSize = 18.sp)
        }
        Text(label, color = Color(0xFFF4F4F8), fontSize = 10.5.sp, maxLines = 1)
    }
}

@Composable
private fun IslandTextButton(label: String, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier.height(42.dp).clip(RoundedCornerShape(18.dp)).background(color).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}

private fun timeLabel(seconds: Int): String = "%d:%02d".format(seconds / 60, seconds % 60)

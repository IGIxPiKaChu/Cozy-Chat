@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.cozychat

import android.app.Activity
import android.Manifest
import android.content.pm.PackageManager
import android.content.Intent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter
import android.provider.Settings
import androidx.core.content.ContextCompat
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import kotlinx.coroutines.delay

internal var appHolder: AppState? = null

class MainActivity : ComponentActivity() {
    private val overlayActionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (!CallIslandAccessibilityService.isEnabled(context)) {
                appHolder?.handleCallNotificationAction(intent.getStringExtra("cozy_call_action"))
                if (appHolder?.call == null) {
                    sendBroadcast(Intent(CallIslandAccessibilityService.ACTION_HIDE).setPackage(packageName))
                    stopService(Intent(this@MainActivity, CallOverlayService::class.java).setAction(CallOverlayService.ACTION_STOP))
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        appHolder?.clearCallNotification()
        sendBroadcast(Intent(CallIslandAccessibilityService.ACTION_HIDE).setPackage(packageName))
        stopService(Intent(this, CallOverlayService::class.java).setAction(CallOverlayService.ACTION_STOP))
    }

    private fun startBackgroundCallOverlay() {
        val active = appHolder?.call ?: return
        if (CallIslandAccessibilityService.isEnabled(this)) {
            sendBroadcast(
                Intent(CallIslandAccessibilityService.ACTION_SHOW)
                    .setPackage(packageName)
                    .putExtra(CallOverlayService.EXTRA_NAME, active.name)
                    .putExtra(CallOverlayService.EXTRA_AVATAR, active.emoji)
                    .putExtra(CallOverlayService.EXTRA_SECONDS, active.secs)
                    .putExtra(CallOverlayService.EXTRA_CONNECTED, active.ok)
                    .putExtra(CallOverlayService.EXTRA_HELD, active.held)
                    .putExtra(CallIslandAccessibilityService.EXTRA_INCOMING, active.incoming)
            )
            return
        }
        if (!Settings.canDrawOverlays(this)) {
            appHolder?.showCallNotification(active)
            return
        }
        val overlayIntent = Intent(this, CallOverlayService::class.java).apply {
            putExtra(CallOverlayService.EXTRA_NAME, active.name)
            putExtra(CallOverlayService.EXTRA_AVATAR, active.emoji)
            putExtra(CallOverlayService.EXTRA_SECONDS, active.secs)
            putExtra(CallOverlayService.EXTRA_CONNECTED, active.ok)
            putExtra(CallOverlayService.EXTRA_HELD, active.held)
            putExtra(CallIslandAccessibilityService.EXTRA_INCOMING, active.incoming)
        }
        try { ContextCompat.startForegroundService(this, overlayIntent) }
        catch (_: Exception) { appHolder?.showCallNotification(active) }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        // Start while the activity is still visible, before Android applies background FGS limits.
        startBackgroundCallOverlay()
    }

    override fun onStop() {
        val active = appHolder?.call
        if (active != null) appHolder?.showCallNotification(active)
        super.onStop()
    }

    override fun onDestroy() {
        try { unregisterReceiver(overlayActionReceiver) } catch (_: Exception) {}
        super.onDestroy()
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        appHolder?.handleCallNotificationAction(intent.getStringExtra("cozy_call_action"))
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        // The ongoing-call notification is posted only after the app actually backgrounds.
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val filter = IntentFilter(CallOverlayService.ACTION_CONTROL)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(overlayActionReceiver, filter, Context.RECEIVER_NOT_EXPORTED) else registerReceiver(overlayActionReceiver, filter)
        val app = appHolder ?: AppState(applicationContext).also { appHolder = it }
        app.handleCallNotificationAction(intent.getStringExtra("cozy_call_action"))
        setContent { CozyRoot(app) }
    }
}

@Composable
fun CozyRoot(app: AppState) {
    val sysDark = isSystemInDarkTheme()
    val S = app.S
    val mode = app.palMode(sysDark)
    val accent = hex(S.s("ac"))
    val hc = S.b("hc")
    val pal = remember(mode, accent, hc) { makePal(mode, accent, hc) }
    val sp = remember(mode, accent, hc) { makeSPal(mode, accent, hc) }
    val density = LocalDensity.current
    val fz = S.i("fz") / 100f
    val view = LocalView.current

    SideEffect {
        val w = (view.context as? Activity)?.window
        if (w != null) {
            val c = WindowCompat.getInsetsController(w, view)
            c.isAppearanceLightStatusBars = !pal.dark
            c.isAppearanceLightNavigationBars = !pal.dark
        }
    }
    LaunchedEffect(app.loggedIn) {
        if (app.loggedIn) {
            app.startSimulations()
            Updater.get(app).autoCheck()
        }
    }
    LaunchedEffect(app.call?.contactId) {
        val active = app.call
        val activity = view.context as? Activity
        if (active != null && Build.VERSION.SDK_INT >= 33 && activity != null &&
            activity.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            activity.requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 9101)
        }
    }

    CompositionLocalProvider(
        LocalApp provides app,
        LocalPal provides pal,
        LocalSP provides sp,
        LocalDensity provides Density(density.density, density.fontScale * fz)
    ) {
        Box(Modifier.fillMaxSize().background(pal.bg)) {
            if (!app.loggedIn) {
                Backdrop()
                AuthFlow()
            } else {
                MainUI(app)
            }
            CallOverlay()
            SheetHost()
            PopupHost()
            ConfettiHost()
        }
    }
}

/**
 * Keeps a tab composed but only measures/places (= draws and touches) it while it is active.
 * Switching tabs is then instant: nothing has to be rebuilt.
 */
@Composable
private fun KeepAliveTab(active: Boolean, content: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxSize().layout { measurable, constraints ->
            val p = measurable.measure(constraints)
            layout(p.width, p.height) { if (active) p.place(0, 0) }
        }
    ) { content() }
}

@Composable
private fun MainUI(app: AppState) {
    val pal = LocalPal.current
    val S = app.S

    // one place decides what the system Back button does (sheets always win)
    val hasBackWork = app.sheetEntry != null || (app.call != null && !app.callMinimized) || app.settingsOpen || app.contactProfile || app.chatId != null || app.tab != 0
    BackHandler(enabled = hasBackWork) {
        when {
            app.sheetEntry != null -> app.closeSheet()
            app.call != null && !app.callMinimized -> app.endCall("declined")
            app.settingsOpen -> app.settingsBack()
            app.contactProfile -> app.contactProfile = false
            app.chatId != null -> app.closeChat()
            else -> app.tab = 0
        }
    }

    val scrollConn = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < -10f) app.navHidden = true else if (available.y > 10f) app.navHidden = false
                return Offset.Zero
            }
        }
    }
    val navHidden = app.navHidden && S.b("nhide")
    val navOffset by animateDpAsState(if (navHidden) 170.dp else 0.dp, tween(300), label = "navoff")
    val overlayOpen = app.chatId != null || app.settingsOpen

    // tabs that are already composed; the others are warmed up one by one right after start-up
    val warmed = remember { mutableStateListOf(app.tab) }
    LaunchedEffect(Unit) {
        for (t in 0..3) {
            if (t !in warmed) {
                delay(400)
                warmed.add(t)
            }
        }
    }

    Box(Modifier.fillMaxSize().nestedScroll(scrollConn)) {
        Backdrop()
        for (t in 0..3) {
            if (t == app.tab || t in warmed) {
                key(t) {
                    KeepAliveTab(active = app.tab == t) {
                        when (t) {
                            0 -> ChatsScreen()
                            1 -> CallsScreen()
                            2 -> DiscoverScreen()
                            else -> ProfileScreen()
                        }
                    }
                }
            }
        }

        if (!overlayOpen) {
            val styleKey = S.s("nst")
            val floating = navIsFloating(styleKey)
            CozyNav(
                active = when (app.tab) { 0 -> 0; 1 -> 1; 2 -> 3; else -> 4 },
                styleKey = styleKey,
                labels = S.b("nlab"),
                onTap = { i ->
                    app.hap(8)
                    app.navHidden = false
                    when (i) {
                        0 -> app.tab = 0
                        1 -> app.tab = 1
                        3 -> app.tab = 2
                        4 -> app.tab = 3
                        else -> when (app.tab) {
                            0 -> showNewMessageSheet(app, true)
                            1 -> showNewCallSheet(app)
                            2 -> showNewMessageSheet(app, false)
                            else -> app.toast("New chat", "Start it from the Chats tab", "✏")
                        }
                    }
                },
                badges = mapOf(0 to app.unreadTotal, 1 to app.missedTotal),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset(y = navOffset)
                    .then(if (floating) Modifier.padding(start = 14.dp, end = 14.dp, bottom = 12.dp).navigationBarsPadding() else Modifier.fillMaxWidth())
                    .widthIn(max = 560.dp)
            )
        }

        AnimatedVisibility(
            visible = app.chatId != null,
            enter = slideInHorizontally(tween(300)) { it } + fadeIn(tween(200)),
            exit = ExitTransition.None
        ) {
            Box(Modifier.fillMaxSize()) {
                ChatScreen()
                AnimatedVisibility(
                    visible = app.contactProfile,
                    enter = slideInHorizontally(tween(300)) { it } + fadeIn(tween(200)),
                    exit = ExitTransition.None
                ) { ContactProfile() }
            }
        }

        AnimatedVisibility(
            visible = app.settingsOpen,
            enter = slideInHorizontally(tween(300)) { it } + fadeIn(tween(200)),
            exit = ExitTransition.None
        ) { SettingsScreen() }
    }
}

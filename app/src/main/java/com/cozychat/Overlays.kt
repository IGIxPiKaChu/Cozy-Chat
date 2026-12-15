@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.cozychat

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalContext
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.view.ViewCompat
import android.os.Build
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay

// ---------- Emoji -> SVG icon (what the HTML did with its UI emojis) ----------
val EmojiIcons: Map<String, String> = mapOf(
    "💬" to "chat", "📞" to "phone", "🎥" to "video", "🧭" to "compass", "⚙" to "settings", "➕" to "plus",
    "🔍" to "search", "📷" to "camera", "🖼" to "image", "🔗" to "link", "📄" to "file", "📍" to "pin",
    "📌" to "pushpin", "👤" to "user", "👥" to "users", "↩" to "reply", "📋" to "copy", "🗑" to "trash",
    "🎤" to "mic", "🎙" to "mic", "🔊" to "volume", "🔇" to "volume-off", "🔕" to "bell-off", "🔔" to "bell",
    "📅" to "calendar", "🔒" to "lock", "🔐" to "shield", "🔑" to "key", "🌙" to "moon", "🎨" to "palette",
    "☀" to "sun", "👁" to "eye", "🙈" to "eye-off", "🗂" to "archive", "🗄" to "archive", "📁" to "folder",
    "❓" to "help", "🚪" to "logout", "✅" to "check", "✔" to "check", "☁" to "cloud", "⭐" to "star",
    "🔳" to "qr", "😊" to "smile", "📤" to "share", "🔄" to "refresh", "📱" to "smartphone", "🖥" to "monitor",
    "🏷" to "tag", "⏱" to "clock", "⏳" to "clock", "🧹" to "eraser", "🎁" to "gift", "📊" to "bar-chart",
    "❌" to "x", "🚫" to "ban", "⛔" to "ban", "🟢" to "dot", "✏" to "pencil", "📎" to "paperclip",
    "⬇" to "download", "⚠" to "warning", "🌐" to "globe", "✨" to "spark", "🔥" to "flame", "📟" to "tablet",
    "💻" to "monitor", "✉" to "mail"
)

@Composable
fun EmojiIcon(e: String, size: Dp = 20.dp, tint: Color? = null) {
    val pal = LocalPal.current
    val key = e.replace("\uFE0F", "")
    val name = EmojiIcons[key]
    if (name == null) {
        Txt(e, size = size.value * 0.95f, maxLines = 1)
        return
    }
    val c = tint ?: when (key) {
        "✅", "✔" -> DarkGreen
        "❌" -> Red
        "🟢" -> Green
        "⭐" -> pal.ac
        else -> pal.tx
    }
    ZIcon(name, size = size, tint = c, filled = key == "🟢" || key == "⭐")
}

/** Splits "🗑️ Delete" style labels into (emoji, text). */
fun splitLead(label: String): Pair<String, String> {
    val i = label.indexOf(' ')
    if (i <= 0) return "" to label
    val head = label.substring(0, i)
    val lead = head.firstOrNull() ?: return "" to label
    return if (lead.isLetterOrDigit()) "" to label else head to label.substring(i + 1)
}

// ---------- Bottom sheet helpers ----------
@Composable
fun SheetTitle(text: String, center: Boolean = false, modifier: Modifier = Modifier) {
    Head(text, modifier.fillMaxWidth().padding(bottom = 10.dp), size = 17.6f, align = if (center) TextAlign.Center else null)
}

@Composable
fun SheetText(text: String, center: Boolean = false, modifier: Modifier = Modifier) {
    Txt(text, modifier.fillMaxWidth().padding(bottom = 12.dp), color = LocalPal.current.mu, align = if (center) TextAlign.Center else null)
}

@Composable
fun SheetBtn(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: String? = null,
    danger: Boolean = false,
    enabled: Boolean = true,
    trailing: (@Composable () -> Unit)? = null
) {
    val pal = LocalPal.current
    val (lead, text) = if (icon == null) splitLead(label) else "" to label
    Row(
        modifier.fillMaxWidth()
            .alpha(if (enabled) 1f else 0.5f)
            .tap(onClick, down = 0.96f, enabled = enabled)
            .neu(RR(20), fill = pal.c2)
            .padding(13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) { ZIcon(icon, size = 20.dp, tint = if (danger) Red else pal.tx); Spacer(Modifier.width(10.dp)) }
        else if (lead.isNotEmpty()) { EmojiIcon(lead, 20.dp, if (danger) Red else null); Spacer(Modifier.width(10.dp)) }
        Txt(text, Modifier.weight(1f), weight = FontWeight.Bold, color = if (danger) Red else pal.tx)
        if (trailing != null) trailing()
    }
}

/** 3-column tinted tiles (.ag). items = (icon name, label, tint). */
@Composable
fun SheetTiles(items: List<Triple<String, String, Color>>, onTap: (Int) -> Unit, columns: Int = 3) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items.chunked(columns).forEachIndexed { rowI, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEachIndexed { colI, it ->
                    val idx = rowI * columns + colI
                    Column(
                        Modifier.weight(1f).tap({ onTap(idx) }, down = 0.92f).neu(RR(22), fill = it.third).padding(vertical = 14.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ZIcon(it.first, size = 29.dp, tint = Ink)
                        Txt(it.second, size = 12.8f, color = Ink, maxLines = 1)
                    }
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
fun ConfirmSheet(
    title: String, text: String, confirmLabel: String, confirmIcon: String,
    onConfirm: () -> Unit, dismiss: () -> Unit, cancelLabel: String = "Cancel"
) {
    SheetTitle(title)
    if (text.isNotEmpty()) SheetText(text)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SheetBtn(confirmLabel, { dismiss(); onConfirm() }, icon = confirmIcon)
        SheetBtn(cancelLabel, dismiss)
    }
}

@Composable
fun SheetHost() {
    val app = LocalApp.current
    val entry = app.sheetEntry
    var shown by remember { mutableStateOf<SheetEntry?>(null) }
    if (entry != null) shown = entry
    BackHandler(enabled = entry != null) { app.closeSheet() }
    val maxH = (LocalConfiguration.current.screenHeightDp * 0.84f).dp
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(visible = entry != null, enter = fadeIn(tween(250)), exit = fadeOut(tween(200))) {
            Box(Modifier.fillMaxSize().background(Color(0x77000000)).plainTap({ app.closeSheet() }))
        }
        AnimatedVisibility(
            visible = entry != null,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)) { it },
            exit = slideOutVertically(tween(220)) { it } + fadeOut(tween(220))
        ) {
            val e = shown
            if (e != null) {
                Column(
                    Modifier
                        .widthIn(max = 560.dp)
                        .fillMaxWidth()
                        .heightIn(max = maxH)
                        .plainTap({})
                        .neu(RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp))
                        .clip(RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp))
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 18.dp)
                ) {
                    key(e.id) { e.content { app.closeSheet() } }
                }
            }
        }
    }
}

// ---------- Popups (the "Pop-up messages" styles) ----------
@Composable
fun PopupHost() {
    val app = LocalApp.current
    val pal = LocalPal.current
    val p = app.popup
    val style = app.S.s("pop")
    val dur = app.S.s("pdur")
    LaunchedEffect(p?.id) {
        if (p != null && dur != "Until tapped") {
            delay(if (dur == "1.5 s") 1500L else if (dur == "5 s") 5000L else 3000L)
            app.dismissPopup()
        }
    }
    var shown by remember { mutableStateOf<PopupMsg?>(null) }
    if (p != null) shown = p
    val top = style == "Banner" || style == "Island" || style == "Glass"
    val center = style == "Center"
    Box(
        Modifier.fillMaxSize().then(if (top) Modifier.statusBarsPadding() else Modifier.navigationBarsPadding()),
        contentAlignment = if (top) Alignment.TopCenter else if (center) Alignment.Center else Alignment.BottomCenter
    ) {
        AnimatedVisibility(
            visible = p != null,
            enter = if (top) slideInVertically(spring(0.7f, Spring.StiffnessMedium)) { -it } + fadeIn()
            else if (center) scaleIn(spring(0.7f), initialScale = 0.8f) + fadeIn()
            else slideInVertically(spring(0.7f, Spring.StiffnessMedium)) { it / 2 } + fadeIn(),
            exit = if (top) slideOutVertically { -it } + fadeOut() else if (center) scaleOut(targetScale = 0.9f) + fadeOut() else slideOutVertically { it / 2 } + fadeOut()
        ) {
            val m = shown
            if (m != null) PopupCard(style, m, false, onDismiss = { app.dismissPopup() }) { m.onClick?.invoke(); app.dismissPopup() }
        }
    }
}

@Composable
fun PopupCard(style: String, m: PopupMsg, preview: Boolean = false, onDismiss: (() -> Unit)? = null, onTap: () -> Unit) {
    val bottomPad = if (preview) 0.dp else 92.dp
    val pal = LocalPal.current
    val sub = m.sub
    val textBlock: @Composable (Color, Color) -> Unit = { c1, c2 ->
        Column(Modifier.widthIn(max = 280.dp)) {
            Head(m.title, size = 15.2f, color = c1, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            if (sub.isNotEmpty()) Txt(sub, size = 12.5f, color = c2, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
    }
    Box {
        when (style) {
        "Island" -> Row(
            Modifier.padding(8.dp).tap(onTap, down = 0.97f).neu(RR(30), fill = Color.Black).padding(start = 14.dp, end = 20.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) { EmojiIcon(m.icon, 22.dp, Color.White); textBlock(Color.White, Color(0xBBFFFFFF)) }
        "Glass" -> Row(
            Modifier.padding(horizontal = 14.dp, vertical = 10.dp).fillMaxWidth().tap(onTap, down = 0.98f)
                .neu(RR(22), fill = pal.cd.copy(alpha = 0.62f)).border(1.dp, Color(0x40FFFFFF), RR(22)).padding(14.dp, 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) { EmojiIcon(m.icon, 22.dp); textBlock(pal.tx, pal.mu) }
        "Snackbar" -> Row(
            Modifier.padding(start = 14.dp, end = 14.dp, bottom = bottomPad).fillMaxWidth().tap(onTap, down = 0.98f)
                .background(pal.tx, RR(12)).padding(14.dp, 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) { EmojiIcon(m.icon, 20.dp, pal.bg); textBlock(pal.bg, pal.bg.copy(alpha = 0.7f)) }
        "Bubble" -> Row(
            Modifier.padding(bottom = bottomPad).tap(onTap, down = 0.96f).neu(RoundedFull).padding(horizontal = 18.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) { EmojiIcon(m.icon, 18.dp); Head(m.title, size = 14.4f, maxLines = 1) }
        "Minimal" -> Row(
            Modifier.padding(bottom = bottomPad).tap(onTap).padding(4.dp), verticalAlignment = Alignment.CenterVertically
        ) { Txt(m.title, color = pal.mu, weight = FontWeight.Bold) }
        "Center" -> Column(
            Modifier.padding(24.dp).tap(onTap, down = 0.97f).neu(RR(28)).border(1.dp, pal.ac, RR(28)).padding(horizontal = 30.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            EmojiIcon(m.icon, 34.dp)
            Head(m.title, size = 16f, align = TextAlign.Center)
            if (sub.isNotEmpty()) Txt(sub, size = 13f, color = pal.mu, align = TextAlign.Center)
        }
        else -> Row(  // Banner
            Modifier.padding(horizontal = 12.dp, vertical = 10.dp).fillMaxWidth().tap(onTap, down = 0.98f)
                .neu(RR(20)).clip(RR(20)).height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.width(5.dp).fillMaxHeight().background(pal.ac))
            Row(Modifier.padding(14.dp, 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                EmojiIcon(m.icon, 24.dp); textBlock(pal.tx, pal.mu)
            }
        }
        }
        if (!preview && onDismiss != null) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(5.dp).size(30.dp).clip(CircleShape)
                    .background(Color(0x66000000))
                    .clickable(onClick = onDismiss)
                    .semantics { contentDescription = "Dismiss message" },
                contentAlignment = Alignment.Center
            ) { ZIcon("x", size = 16.dp, tint = Color.White) }
        }
    }
}

// ---------- Confetti ----------
@Composable
fun ConfettiHost() {
    val app = LocalApp.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        for (b in app.bursts) key(b.id) {
            b.emojis.forEachIndexed { k, e ->
                val dx = remember { (Math.random() * 160 - 80).toFloat() }
                val rot = remember { (Math.random() * 80 - 40).toFloat() }
                Box(Modifier.offset(maxWidth * b.x, maxHeight * b.y)) {
                    RiseEmoji(e, k * 50, dx, rot) { if (k == b.emojis.lastIndex) app.bursts.removeAll { it.id == b.id } }
                }
            }
        }
    }
}

// ---------- Full-screen call ----------
@Composable
fun CallOverlay() {
    val app = LocalApp.current
    val pal = LocalPal.current
    val call = app.call ?: return
    LaunchedEffect(call) {
        if (call.incoming) {
            delay(22000)
            if (!call.ok && app.call === call) app.endCall("missed")
        } else {
            delay(1800)
            if (!call.ok && app.call === call) call.status = "Ringing…"
            delay(2600)
            if (!call.ok && app.call === call) app.connectCall()
        }
    }
    LaunchedEffect(call, call.ok) {
        if (call.ok) while (app.call === call) {
            delay(1000)
            if (app.call === call) { call.secs++; call.status = fmtDur(call.secs) }
        }
    }
    val view = LocalView.current
    val screenWidth = view.resources.displayMetrics.widthPixels
    val hasCenteredCutout = Build.VERSION.SDK_INT >= 28 &&
        ViewCompat.getRootWindowInsets(view)?.displayCutout?.boundingRects?.any { rect ->
            rect.width() > 0 && rect.centerX() in
                (screenWidth * 0.35f).toInt()..(screenWidth * 0.65f).toInt()
        } == true
    var expanded by remember(call.contactId) { mutableStateOf(false) }

    if (app.callMinimized) {
        Box(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .align(if (hasCenteredCutout) Alignment.TopCenter else Alignment.BottomEnd)
                    .then(if (hasCenteredCutout) Modifier.statusBarsPadding() else Modifier.navigationBarsPadding())
                    .padding(
                        start = 12.dp, end = 12.dp,
                        top = if (hasCenteredCutout) 4.dp else 0.dp,
                        bottom = if (hasCenteredCutout) 18.dp else 18.dp
                    )
                    .widthIn(min = if (expanded) 300.dp else 188.dp, max = 340.dp)
                    .animateContentSize(spring(dampingRatio = 0.82f, stiffness = 430f))
                    .background(Color(0xFF111116), RR(if (expanded) 28 else 38))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), RR(if (expanded) 28 else 38))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    Modifier.fillMaxWidth().clickable { expanded = !expanded },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(Modifier.size(if (expanded) 40.dp else 34.dp), contentAlignment = Alignment.Center) {
                        Avatar(call.emoji, call.grad, size = if (expanded) 38.dp else 32.dp)
                        Box(Modifier.align(Alignment.BottomEnd).size(8.dp)
                            .background(Green, CircleShape)
                            .border(1.dp, Color(0xFF111116), CircleShape))
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Txt(call.name, size = 14f, weight = FontWeight.ExtraBold,
                            color = Color.White, maxLines = 1)
                        Txt(
                            when {
                                call.incoming && !call.ok -> "Incoming call"
                                call.held -> "On hold"
                                call.ok -> fmtDur(call.secs)
                                else -> "Connecting…"
                            },
                            size = 11.5f, color = Color(0xFFD0D0D8), maxLines = 1
                        )
                    }
                    if (expanded) {
                        Box(Modifier.size(34.dp).background(Color(0xFF303039), CircleShape)
                            .tap({ app.callMinimized = false }, down = 0.9f), contentAlignment = Alignment.Center) {
                            ZIcon("arrow-out", size = 15.dp, tint = Color.White)
                        }
                        Box(Modifier.size(34.dp).background(Red, CircleShape)
                            .tap({ app.endCall(if (call.incoming && !call.ok) "declined" else "ended") }, down = 0.9f), contentAlignment = Alignment.Center) {
                            ZIcon("phone", Modifier.rotate(135f), size = 15.dp, tint = Color.White)
                        }
                    } else {
                        Txt(if (call.ok) fmtDur(call.secs) else "LIVE", size = 11f,
                            weight = FontWeight.Bold, color = Color(0xFFFFC34D), maxLines = 1)
                    }
                }
                AnimatedVisibility(
                    visible = expanded,
                    enter = fadeIn(tween(140)) + expandVertically(spring(dampingRatio = 0.82f, stiffness = 430f)),
                    exit = fadeOut(tween(100)) + shrinkVertically(tween(160))
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        Spacer(Modifier.height(9.dp))
                        Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.12f)))
                        Spacer(Modifier.height(8.dp))
                        IslandControls(call, app)
                    }
                }
            }
        }
    } else {
        Box(
            Modifier.fillMaxSize().background(pal.bg).pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                    }
                }
            }
        ) {
            CallScreen(call)
        }
    }
}

@Composable
private fun IslandControls(call: ActiveCall, app: AppState) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (call.incoming && !call.ok) {
            IslandAction("phone", "Answer", { app.connectCall() }, true)
            IslandAction("x", "Decline", { app.endCall("declined") })
        } else {
            IslandAction("volume", "Speaker", { call.sp = !call.sp }, call.sp)
            IslandAction("mic", "Mute", { call.mu = !call.mu }, call.mu)
            IslandAction(if (call.held) "play" else "pause",
                if (call.held) "Resume" else "Hold", { call.held = !call.held }, call.held)
            IslandAction("arrow-out", "Full screen", { app.callMinimized = false })
        }
    }
}
@Composable
private fun IslandAction(icon: String, label: String, onClick: () -> Unit, active: Boolean = false) {
    Column(
        Modifier.width(66.dp).clickable(onClick = onClick).padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            Modifier.size(38.dp).background(if (active) Color(0xFFFFB52E) else Color(0xFF303038), CircleShape),
            contentAlignment = Alignment.Center
        ) { ZIcon(icon, size = 17.dp, tint = if (active) Color(0xFF211A12) else Color.White) }
        Txt(label, size = 10.5f, color = Color.White, maxLines = 1)
    }
}

@Composable
private fun CallScreen(c: ActiveCall) {
    val app = LocalApp.current
    val pal = LocalPal.current
    val context = LocalContext.current
remove call screen effects/back handler    val ringing = c.incoming && !c.ok
    val t = rememberInfiniteTransition(label = "call")
    val bob by t.animateFloat(0f, -5f, infiniteRepeatable(tween(1200), RepeatMode.Reverse), label = "bob")
    val pulse by t.animateFloat(0.96f, 1.04f, infiniteRepeatable(tween(1500), RepeatMode.Reverse), label = "pulse")
    val surface = Color.White.copy(alpha = if (pal.dark) 0.10f else 0.56f)
    val textColor = pal.tx

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(pal.bg, P4.copy(alpha = 0.42f), pal.bg)))) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Row(
                        Modifier.neu(RoundedFull, fill = surface).padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        ZIcon("lock", size = 13.dp, tint = textColor)
                        Txt("End-to-end encrypted", size = 12f, weight = FontWeight.Bold, color = textColor)
                    }
                }
                Box(
                    Modifier.size(38.dp).neu(CircleShape, fill = surface)
                        .tap({
                            app.callMinimized = true
                            if (!CallIslandAccessibilityService.isEnabled(context)) {
                                app.sheet { dismiss ->
                                    SheetTitle("Enable the CozyChat call island")
                                    SheetText("To keep one combined call pill visible over other apps and the status bar, CozyChat uses Android's Accessibility Service only to display its call controls. It receives window-change events but does not read screen text, inspect app content, or capture the screen. You can turn it off anytime in Android Settings.")
                                    SheetBtn("Continue to Accessibility settings", {
                                        dismiss()
                                        try { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) } catch (_: Exception) {}
                                    }, icon = "🛡️")
                                    SheetBtn("Not now", dismiss)
                                }
                            }
                        }, down = 0.94f),
                    contentAlignment = Alignment.Center
                ) { ZIcon("arrow-down", size = 19.dp, tint = textColor) }
            }
            Spacer(Modifier.height(14.dp))
            if (c.video && c.ok) {
                Box(
                    Modifier.fillMaxWidth().aspectRatio(0.9f).heightIn(max = 280.dp).neu(RR(30), brush = Brush.linearGradient(listOf(P5, P3))),
                    contentAlignment = Alignment.Center
                ) {
                    Txt(c.emoji, Modifier.offset(y = bob.dp), size = 104f)
                    if (!c.camOff) Box(
                        Modifier.align(Alignment.TopEnd).padding(14.dp).size(86.dp, 112.dp)
                            .neu(RR(20), brush = Brush.linearGradient(listOf(P3, P2))),
                        contentAlignment = Alignment.Center
                    ) { Txt("😎", size = 34f) }
                }
                Spacer(Modifier.height(14.dp))
            } else {
                Spacer(Modifier.height(18.dp))
                Box(Modifier.size(204.dp), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.size(190.dp).graphicsLayer { scaleX = pulse; scaleY = pulse; alpha = 0.36f }
                            .border(1.5.dp, pal.ac.copy(alpha = 0.55f), CircleShape)
                    )
                    Box(
                        Modifier.size(158.dp).neu(CircleShape, fill = pal.c2).padding(7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(Modifier.fillMaxSize().graphicsLayer { translationY = bob }, contentAlignment = Alignment.Center) {
                            Avatar(c.emoji, c.grad, size = 144.dp)
                        }
                    }
                    if (c.ok) Box(
                        Modifier.align(Alignment.BottomEnd).padding(end = 25.dp, bottom = 22.dp)
                            .size(17.dp).background(Green, CircleShape).border(3.dp, pal.bg, CircleShape)
                    )
                }
                Spacer(Modifier.height(18.dp))
            }
            Txt(
                if (ringing) "Incoming " + (if (c.video) "video " else "") + "call"
                else if (c.ok) "Connected" else if (c.status.isBlank()) "Calling…" else c.status,
                Modifier.padding(bottom = 5.dp), size = 13.5f, weight = FontWeight.Bold,
                color = textColor.copy(alpha = 0.72f)
            )
            Head(c.name, size = 28f, color = textColor, align = TextAlign.Center)
            if (c.ok) Txt(c.status, Modifier.padding(top = 4.dp), size = 13f, weight = FontWeight.SemiBold, color = textColor.copy(alpha = 0.72f))
            if (c.ok && !c.video) {
                val bars = listOf(42, 52, 56, 25, 17, 34, 24, 38, 25, 48, 58)
                Row(
                    Modifier.padding(top = 18.dp).height(58.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    bars.forEachIndexed { j, barHeight ->
                        val motion by t.animateFloat(
                            0.68f, 1f,
                            infiniteRepeatable(
                                tween(520 + (j % 3) * 110, easing = FastOutSlowInEasing, delayMillis = j * 55),
                                RepeatMode.Reverse
                            ),
                            label = "voiceBar$j"
                        )
                        Box(
                            Modifier.width(5.dp).height(barHeight.dp)
                                .graphicsLayer { scaleY = motion }
                                .background(textColor.copy(alpha = 0.86f), RR(4))
                        )
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            if (ringing) {
                Row(
                    Modifier.fillMaxWidth().neu(RR(24), fill = surface).padding(horizontal = 18.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically
                ) {
                    CallAction("phone", "Decline", Red) { app.endCall("declined") }
                    CallAction("phone", "Answer", Green) { app.connectCall() }
                }
                Spacer(Modifier.height(16.dp))
                Row(
                    Modifier.tap({
                        app.sheet { dismiss ->
                            SheetTitle("Reply with a message")
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                listOf("Can’t talk now, text me 💬", "I’ll call you back in 5 ⏰", "In a meeting, sorry 🙏").forEach { reply ->
                                    SheetBtn(reply, { dismiss(); app.endCall("declined"); app.toast("Reply sent", "", "💬") })
                                }
                            }
                        }
                    }).padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ZIcon("chat", size = 17.dp, tint = textColor)
                    Txt("Reply with message", size = 13.5f, weight = FontWeight.Bold, color = textColor)
                }
            } else {
                Row(
                    Modifier.fillMaxWidth().neu(RR(26), fill = surface).padding(horizontal = 10.dp, vertical = 15.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically
                ) {
                    CallCtl("mic", "Mute", c.mu) { c.mu = !c.mu; app.toast(if (c.mu) "Muted" else "Unmuted", "", "🎙️") }
                    CallCtl("volume", "Speaker", c.sp) { c.sp = !c.sp; app.toast(if (c.sp) "Speaker on" else "Speaker off", "", "🔊") }
                    CallCtl("video", "Camera", c.video && !c.camOff) {
                        if (!c.video) c.video = true
                        else { c.camOff = !c.camOff; app.toast(if (c.camOff) "Camera off" else "Camera on", "", "🎥") }
                    }
                    CallCtl("users", "Add", false) { app.toast("Add people", "Group calls are coming soon", "👥") }
                }
                Spacer(Modifier.height(22.dp))
                Box(Modifier.size(66.dp).tap({ app.endCall("ended") }).neu(CircleShape, Neu.Clay, fill = Red), contentAlignment = Alignment.Center) {
                    ZIcon("phone", Modifier.rotate(135f), size = 28.dp, tint = Color.White)
                }
                Txt("End call", Modifier.padding(top = 7.dp), size = 13.5f, weight = FontWeight.ExtraBold, color = textColor)
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
fun CallEndedOverlay() {
    val app = LocalApp.current
    val ended = app.endedCall ?: return
    val pal = LocalPal.current
    Box(
        Modifier.fillMaxSize().background(pal.bg),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier.fillMaxWidth().statusBarsPadding().navigationBarsPadding()
                .verticalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(Modifier.size(112.dp).neu(CircleShape, fill = pal.c2), contentAlignment = Alignment.Center) {
                ZIcon("phone", Modifier.rotate(135f), size = 48.dp, tint = pal.tx)
            }
            Head("Call ended", size = 30f, color = pal.tx)
            Txt("Your call with ${ended.name} has ended.", size = 15f, color = pal.mu, align = TextAlign.Center)
            if (ended.ok) {
                Txt("Duration · ${fmtDur(ended.secs)}", size = 14f, weight = FontWeight.Bold, color = pal.tx)
            }
            Box(
                Modifier.fillMaxWidth().padding(top = 8.dp).neu(RR(22), brush = pal.g)
                    .clickable {
                        app.endedCall = null
                        app.tab = 1
                    }.padding(vertical = 15.dp),
                contentAlignment = Alignment.Center
            ) { Txt("Done", size = 16f, weight = FontWeight.ExtraBold, color = pal.on) }
        }
    }
}

@Composable
private fun CallAction(icon: String, label: String, tint: Color, onClick: () -> Unit) {
    Column(Modifier.width(112.dp).tap(onClick, down = 0.94f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(62.dp).neu(CircleShape, Neu.Clay, fill = tint), contentAlignment = Alignment.Center) {
            ZIcon(icon, Modifier.rotate(if (label == "Decline") 135f else 0f), size = 26.dp, tint = Color.White)
        }
        Txt(label, size = 14f, weight = FontWeight.ExtraBold, color = LocalPal.current.tx)
    }
}

@Composable
private fun CallCtl(icon: String, label: String, on: Boolean, onClick: () -> Unit) {
    val pal = LocalPal.current
    Column(Modifier.width(66.dp).tap(onClick, down = 0.94f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Box(Modifier.size(52.dp).neu(CircleShape, fill = if (on) pal.ac else Color.White.copy(alpha = 0.76f)), contentAlignment = Alignment.Center) {
            ZIcon(icon, size = 21.dp, tint = if (on) pal.on else Ink)
        }
        Txt(label, size = 12.5f, weight = FontWeight.ExtraBold, color = pal.tx)
    }
}

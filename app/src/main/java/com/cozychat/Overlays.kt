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

    // Keep call lifecycle timers running even while the full-screen UI is minimized.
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

    // The minimized pill is part of CozyChat's UI, so it is visible only while the app is open.
    if (app.callMinimized) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Row(
                Modifier.padding(top = 10.dp).statusBarsPadding()
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.76f))
                    .border(1.dp, pal.tx.copy(alpha = 0.10f), RoundedCornerShape(50))
                    .clickable { app.callMinimized = false }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Avatar(call.emoji, call.grad, size = 34.dp)
                Txt(
                    if (call.ok) fmtDur(call.secs) else call.status.ifBlank { "Calling…" },
                    size = 13f, weight = FontWeight.Bold, color = pal.tx
                )
            }
        }
        return
    }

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

@Composable
private fun CallScreen(c: ActiveCall) {
    val app = LocalApp.current
    val pal = LocalPal.current
    val incoming = c.incoming && !c.ok
    val t = rememberInfiniteTransition(label = "call_pulse")
    val pulse by t.animateFloat(1f, 1.045f, infiniteRepeatable(tween(1350), RepeatMode.Reverse), label = "pulse")
    val bg = Brush.linearGradient(
        listOf(Color(0xFFE6E0FF), Color(0xFFFFE0D5), Color(0xFFFFE7E2), Color(0xFFDAD4FF))
    )
    val ink = Color(0xFF30234D)
    val glass = Color.White.copy(alpha = 0.64f)
    val status = when {
        incoming -> "Incoming call"
        c.ok -> "Connected"
        c.status.contains("busy", true) -> "User busy"
        c.status.contains("failed", true) || c.status.contains("connection", true) -> "Call failed"
        else -> "Calling…"
    }
    val terminal = status == "User busy" || status == "Call failed"

    Box(Modifier.fillMaxSize().then(if (pal.dark) Modifier.background(pal.bg) else Modifier.background(bg))) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                .verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                Row(
                    Modifier.neu(RoundedFull, fill = glass).border(1.dp, Color.White.copy(alpha = 0.8f), RoundedFull)
                        .padding(horizontal = 15.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    ZIcon("lock", size = 12.dp, tint = ink)
                    Txt("End-to-end encrypted", size = 11.5f, color = ink, weight = FontWeight.Bold)
                }
            }

            if (c.video && c.ok) {
                Box(
                    Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(min = 390.dp, max = 620.dp)
                        .padding(top = 12.dp).clip(RR(30)).background(
                            Brush.linearGradient(listOf(Color(0xFFE7D7C9), Color(0xFFFFE7DA), Color(0xFFD5C6B9)))
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Avatar(c.emoji, c.grad, size = 178.dp)
                        Head(c.name, size = 28f, color = ink)
                        Txt("Video preview", size = 13f, color = ink.copy(alpha = 0.78f))
                    }
                    Box(Modifier.align(Alignment.TopEnd).padding(12.dp).size(84.dp).clip(RR(16))
                        .background(Color.White.copy(alpha = 0.55f)), contentAlignment = Alignment.Center) {
                        Txt("You", size = 13f, color = ink, weight = FontWeight.Bold)
                    }
                    Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(horizontalArrangement = Arrangement.spacedBy(15.dp)) {
                            CallCtl("mic", "Mute", c.mu) { c.mu = !c.mu }
                            CallCtl("refresh-cw", "Flip", false) { app.toast("Camera", "Camera switching is not connected yet", "📷") }
                            CallCtl("video-off", "Hide camera", c.camOff) { c.camOff = !c.camOff }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(15.dp)) {
                            CallCtl("volume", "Speaker", c.sp) { c.sp = !c.sp }
                            CallCtl("audio-lines", "Audio", false) { app.toast("Audio options", "Audio routing is not connected yet", "🔊") }
                            CallCtl("user-plus", "Add", false) { app.toast("Add people", "Group calls are coming soon", "👥") }
                        }
                        Spacer(Modifier.height(18.dp))
                        EndCallButton { app.endCall("ended") }
                    }
                }
            } else {
                Spacer(Modifier.height(if (terminal) 42.dp else 54.dp))
                Box(Modifier.size(if (terminal) 174.dp else 184.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(170.dp).graphicsLayer { scaleX = pulse; scaleY = pulse; alpha = 0.38f }
                        .border(1.5.dp, Color.White, CircleShape))
                    Box(Modifier.size(148.dp).neu(CircleShape, fill = glass).padding(6.dp), contentAlignment = Alignment.Center) {
                        Avatar(c.emoji, c.grad, size = 136.dp)
                    }
                    if (c.ok) Box(Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 15.dp)
                        .size(17.dp).background(Green, CircleShape).border(3.dp, Color.White, CircleShape))
                    if (terminal) Box(Modifier.align(Alignment.TopEnd).size(28.dp).neu(CircleShape, fill = Color.White),
                        contentAlignment = Alignment.Center) { ZIcon("alert-triangle", size = 15.dp, tint = Red) }
                }
                Spacer(Modifier.height(24.dp))
                Txt(status, size = 16f, color = ink.copy(alpha = 0.76f), weight = FontWeight.SemiBold)
                Head(c.name, Modifier.padding(top = 2.dp), size = 31f, color = ink)
                when {
                    c.ok -> {
                        Txt(fmtDur(c.secs), Modifier.padding(top = 3.dp), size = 16f, color = ink.copy(alpha = 0.78f))
                        Row(Modifier.padding(top = 26.dp).height(48.dp), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                            listOf(16, 30, 42, 25, 13, 35, 46, 24, 38, 17, 30, 42, 20).forEachIndexed { i, h ->
                                val scale by t.animateFloat(0.5f, 1f, infiniteRepeatable(tween(480 + (i % 4) * 90, delayMillis = i * 35), RepeatMode.Reverse), label = "wave$i")
                                Box(Modifier.width(4.dp).height(h.dp).graphicsLayer { scaleY = scale }
                                    .background(ink.copy(alpha = 0.88f), RR(4)))
                            }
                        }
                    }
                    terminal -> Txt(if (status == "User busy") "On another line" else "You are offline · Check connection",
                        Modifier.padding(top = 5.dp), size = 13f, color = ink.copy(alpha = 0.75f))
                    else -> Txt(if (incoming) " " else "Outgoing voice call", Modifier.padding(top = 5.dp), size = 13f, color = ink.copy(alpha = 0.72f))
                }

                Spacer(Modifier.height(if (terminal) 52.dp else 42.dp))
                when {
                    incoming -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        CallAction("phone", "Decline", Red) { app.endCall("declined") }
                        CallAction("phone", "Answer", Green) { app.connectCall() }
                    }
                    terminal -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        CallCtl("refresh-cw", "Try again", false) { app.startCall(c.contactId, c.video) }
                        CallCtl("message-circle", "Message", false) {
                            val chat = app.chats.firstOrNull { it.name == c.name }
                            if (chat != null) app.openChat(chat.id) else app.toast("No chat yet", "", "💬")
                        }
                        CallCtl("x", "Done", false) { app.call = null; app.tab = 1 }
                    }
                    else -> {
                        Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                CallCtl("mic", "Mute", c.mu) { c.mu = !c.mu }
                                CallCtl("circle-pause", "Record", false) { app.toast("Recording", "Call recording is not available yet", "⏺️") }
                                CallCtl("volume-2", "Speaker", c.sp) { c.sp = !c.sp }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                CallCtl("user-plus", "Add", false) { app.toast("Add people", "Group calls are coming soon", "👥") }
                                CallCtl("video", "Video", c.video) { c.video = !c.video }
                                CallCtl("minimize", "Minimize", false) {
                                    app.callMinimized = true
                                    app.call?.let { app.showCallNotification(it) }
                                }
                            }
                        }
                        Spacer(Modifier.height(28.dp))
                        EndCallButton { app.endCall("ended") }
                    }
                }
                if (incoming) {
                    Spacer(Modifier.height(14.dp))
                    Txt("Reply with message", Modifier.tap({
                        app.sheet { dismiss ->
                            SheetTitle("Reply with a message")
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                listOf("Can’t talk now, text me 💬", "I’ll call you back soon ⏰", "In a meeting, sorry 🙏").forEach { reply ->
                                    SheetBtn(reply, { dismiss(); app.endCall("declined"); app.toast("Reply sent", "", "💬") })
                                }
                            }
                        }
                    }).padding(10.dp), size = 13f, color = ink, weight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun EndCallButton(onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Box(Modifier.size(68.dp).tap(onClick, down = 0.94f).neu(CircleShape, Neu.Clay, fill = Color(0xFFFF4F5E)),
            contentAlignment = Alignment.Center) {
            ZIcon("phone", Modifier.rotate(135f), size = 28.dp, tint = Color.White)
        }
        Txt("End Call", size = 13.5f, weight = FontWeight.ExtraBold, color = Color(0xFF30234D))
    }
}

@Composable
fun CallEndedOverlay() {
    val app = LocalApp.current
    val ended = app.endedCall ?: return
    val missed = ended.incoming && !ended.ok
    val pal = LocalPal.current
    val ink = Color(0xFF30234D)
    val bg = Brush.linearGradient(listOf(Color(0xFFE6E0FF), Color(0xFFFFE0D5), Color(0xFFFFE7E2), Color(0xFFDAD4FF)))
    val title = if (ended.ok) "Call ended" else if (missed) "Not answered" else "Call failed"
    val subtitle = if (ended.ok) "Total talk time: ${fmtDur(ended.secs)}" else if (missed) "No answer" else "Unable to connect"
    Box(Modifier.fillMaxSize().then(if (pal.dark) Modifier.background(pal.bg) else Modifier.background(bg)), contentAlignment = Alignment.Center) {
        Column(
            Modifier.fillMaxWidth().statusBarsPadding().navigationBarsPadding()
                .verticalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(Modifier.neu(RoundedFull, fill = Color.White.copy(alpha = 0.66f))
                .border(1.dp, Color.White, RoundedFull).padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                ZIcon("lock", size = 12.dp, tint = ink)
                Txt("End-to-end encrypted", size = 11.5f, color = ink, weight = FontWeight.Bold)
            }
            Spacer(Modifier.height(62.dp))
            Box(Modifier.size(150.dp).neu(CircleShape, fill = Color.White.copy(alpha = 0.64f)).padding(6.dp),
                contentAlignment = Alignment.Center) { Avatar(ended.emoji, ended.grad, size = 138.dp) }
            Spacer(Modifier.height(24.dp))
            Txt(title, size = 16f, color = ink.copy(alpha = 0.76f))
            Head(ended.name, Modifier.padding(top = 2.dp), size = 31f, color = ink)
            Txt(subtitle, Modifier.padding(top = 3.dp), size = 15f, color = ink.copy(alpha = 0.78f))
            Spacer(Modifier.height(70.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Top) {
                CallCtl("phone", if (missed) "Call again" else "Call back", false) {
                    val id = ended.contactId
                    val video = ended.video
                    app.endedCall = null
                    app.startCall(id, video)
                }
                CallCtl("message-circle", "Message", false) {
                    val chat = app.chats.firstOrNull { it.name == ended.name }
                    app.endedCall = null
                    if (chat != null) app.openChat(chat.id) else app.toast("No chat with ${ended.name} yet", "", "💬")
                }
                CallCtl("x", "Done", false) {
                    app.endedCall = null
                    app.tab = 1
                }
            }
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

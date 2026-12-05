@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.cozychat

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay

private val Disappear = listOf("Off", "24 hours", "7 days", "90 days")

private fun downloadSheet(app: AppState, name: String) {
    app.sheet { dismiss ->
        val pal = LocalPal.current
        var p by remember { mutableStateOf(0) }
        LaunchedEffect(Unit) {
            while (p < 100) { delay(140); p = minOf(100, p + 8) }
            delay(350); dismiss(); app.toast("Saved to downloads", "", "✅")
        }
        SheetTitle("Downloading…")
        Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).height(10.dp).neu(RoundedFull, Neu.Inset)) {
                Box(Modifier.fillMaxWidth(p / 100f).fillMaxHeight().background(pal.g, RoundedFull))
            }
            Txt("  $p%", weight = FontWeight.ExtraBold)
        }
        Txt(name, Modifier.fillMaxWidth(), color = pal.mu, align = TextAlign.Center)
    }
}

@Composable
private fun ProfRow(icon: String, title: String, sub: String = "", danger: Boolean = false, onClick: (() -> Unit)? = null, trailing: (@Composable () -> Unit)? = null) {
    val pal = LocalPal.current
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.plainTap(onClick) else Modifier).padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ZIcon(icon, size = 22.dp, tint = if (danger) Red else pal.mu)
        Column(Modifier.weight(1f)) {
            Txt(title, weight = FontWeight.Bold, color = if (danger) Red else pal.tx, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (sub.isNotEmpty()) Txt(sub, size = 12.5f, color = pal.mu)
        }
        if (trailing != null) trailing()
    }
}

@Composable
private fun Card(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(bottom = 14.dp).neu(RR(26), Neu.Soft).padding(horizontal = 16.dp, vertical = 4.dp), content = content)
}

@Composable
fun ContactProfile() {
    val app = LocalApp.current
    val pal = LocalPal.current
    val id = app.chatId ?: return
    val chat = app.chat(id) ?: return
    val luna = chat.id == 1
    val handle = if (luna) "@luna.dreams" else "@" + chat.name.lowercase().replace(" ", ".") + ".cozy"
    val bio = if (luna) "soft things, cozy vibes 🌸" else if (chat.group) "A cozy group chat" else "Hey there! I’m using Cozy Chat"
    val blocked = id in app.blocked
    var tab by remember { mutableStateOf(0) }
    var lock by remember { mutableStateOf(false) }
    var saveMedia by remember { mutableStateOf(false) }
    var dis by remember { mutableStateOf(0) }
    var viewer by remember { mutableStateOf<Pair<String, Brush>?>(null) }
    val t = rememberInfiniteTransition(label = "pf")
    val spin by t.animateFloat(0f, 360f, infiniteRepeatable(tween(6000, easing = LinearEasing)), label = "spin")

    Box(Modifier.fillMaxSize().plainTap({})) {
        Backdrop()
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundBtn("back", { app.contactProfile = false }, size = 42.dp, radius = 16.dp, iconSize = 22.dp)
                Head("Profile", Modifier.weight(1f), size = 21f)
                RoundBtn("dots", {
                    app.sheet { dismiss ->
                        SheetTitle("Profile options")
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SheetBtn("Share profile", { dismiss(); app.copy("https://cozy.chat/$handle", "Profile link copied") }, icon = "share")
                            SheetBtn("QR code", {
                                app.sheet { _ ->
                                    SheetTitle("${chat.name}’s QR code", center = true)
                                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { QrCode(chat.id) }
                                    Txt("Scan to chat with $handle", Modifier.fillMaxWidth().padding(top = 12.dp), color = pal.mu, align = TextAlign.Center)
                                }
                            }, icon = "qr")
                        }
                    }
                }, size = 42.dp, radius = 16.dp)
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 14.dp).navigationBarsPadding().padding(bottom = 20.dp)) {
                // ----- hero -----
                Column(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(140.dp).tap({ viewer = chat.emoji to Brush.linearGradient(listOf(P5, P4)) }, down = 0.97f), contentAlignment = Alignment.Center) {
                        Box(
                            Modifier.size(140.dp).rotate(spin)
                                .background(Brush.sweepGradient(listOf(P5, P4, P3, P2, P1, P5)), CircleShape)
                        )
                        Box(Modifier.size(130.dp).background(pal.bg, CircleShape))
                        Avatar(chat.emoji, chat.id, size = 120.dp, group = chat.group)
                        if (chat.online) Box(Modifier.align(Alignment.BottomEnd).offset((-14).dp, (-14).dp).size(22.dp).background(pal.bg, CircleShape).padding(4.dp).background(Green, CircleShape))
                    }
                    Head(chat.name, Modifier.padding(top = 10.dp), size = 25.6f)
                    Txt(bio, Modifier.padding(top = 2.dp), color = pal.mu, align = TextAlign.Center)
                    Txt(
                        if (chat.typing) "✍️ typing…" else if (chat.online) "● online" else "last seen recently",
                        Modifier.padding(top = 4.dp), size = 13f, weight = FontWeight.ExtraBold, color = if (chat.online || chat.typing) DarkGreen else pal.mu
                    )
                }
                // ----- actions -----
                Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(Triple("phone", "Audio", 0), Triple("video", "Video", 1), Triple("search", "Search", 2), Triple(if (chat.muted) "bell-off" else "bell", "Mute", 3)).forEach { (ic, label, k) ->
                        val active = k == 3 && chat.muted
                        Column(
                            Modifier.weight(1f).tap({
                                when (k) {
                                    0 -> app.startCallWith(chat.name, chat.emoji, chat.id, false)
                                    1 -> app.startCallWith(chat.name, chat.emoji, chat.id, true)
                                    2 -> { app.contactProfile = false; app.toast("Search in chat", "", "🔍") }
                                    else -> { app.updateChat(id) { it.copy(muted = !it.muted) }; app.toast(if (!chat.muted) "Notifications muted" else "Notifications on", "", if (!chat.muted) "🔕" else "🔔") }
                                }
                            }, down = 0.93f).neu(RR(22), brush = if (active) pal.g else null).padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) { ZIcon(ic, size = 22.dp, tint = if (active) pal.on else pal.tx); Txt(label, size = 12.5f, weight = FontWeight.Bold, color = if (active) pal.on else pal.tx) }
                    }
                }
                // ----- info -----
                Card {
                    if (!chat.group) ProfRow("phone", "+91 98••• ••210", "Mobile", onClick = { app.copy("+91 98••• ••210", "Copied") })
                    ProfRow("tag", handle, "Username", onClick = { app.copy(handle, "Copied") })
                    ProfRow("pencil", bio, "About · updated 12 Mar")
                }
                // ----- media / links / docs -----
                Column(Modifier.fillMaxWidth().padding(bottom = 14.dp).neu(RR(26), Neu.Soft).padding(12.dp)) {
                    Segmented(listOf("Media", "Links", "Docs"), tab, { tab = it }, icons = listOf("image", "link", "file"))
                    Spacer(Modifier.height(10.dp))
                    when (tab) {
                        0 -> MediaGrid.chunked(3).forEach { row ->
                            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                row.forEach { m ->
                                    Box(
                                        Modifier.weight(1f).aspectRatio(1f).tap({ viewer = m.emoji to Brush.linearGradient(listOf(m.a, m.b)) }, down = 0.94f)
                                            .clip(RR(14)).background(Brush.linearGradient(listOf(m.a, m.b))),
                                        contentAlignment = Alignment.Center
                                    ) { Txt(m.emoji, size = 30f) }
                                }
                            }
                        }
                        1 -> listOf(Triple("palette", "dribbble.com/luna", "Design inspo board"), Triple("music", "open.spotify.com/luna", "Cozy lo-fi mix"), Triple("pushpin", "pinterest.com/luna", "Moodboard 2026")).forEach {
                            ProfRow(it.first, it.second, it.third, onClick = { app.toast("Opening link…", "", "🔗") })
                        }
                        else -> listOf(Triple("file", "Design-brief.pdf", "2.4 MB · PDF"), Triple("palette", "Moodboard.fig", "8.1 MB · Figma"), Triple("file", "Notes.txt", "12 KB · Text")).forEach {
                            ProfRow(it.first, it.second, it.third, onClick = { downloadSheet(app, it.second) })
                        }
                    }
                }
                // ----- toggles -----
                Card {
                    ProfRow("bell-off", "Mute notifications", "Silence messages from ${chat.name}", onClick = {
                        app.updateChat(id) { it.copy(muted = !it.muted) }; app.toast(if (!chat.muted) "Notifications muted" else "Notifications on", "", if (!chat.muted) "🔕" else "🔔")
                    }) { CSwitch(chat.muted, { app.updateChat(id) { it.copy(muted = !it.muted) } }) }
                    ProfRow("star", "Add to favorites", "Pin ${chat.name} to the top", onClick = {
                        app.updateChat(id) { it.copy(fav = !it.fav) }; app.toast(if (!chat.fav) "Added to favorites" else "Removed from favorites", "", "⭐")
                    }) { CSwitch(chat.fav, { app.updateChat(id) { it.copy(fav = !it.fav) } }) }
                    ProfRow("lock", "Chat lock", "Hide this chat behind biometrics", onClick = { lock = !lock; app.toast(if (lock) "Chat locked" else "Chat unlocked", "", "🔒") }) { CSwitch(lock, { lock = !lock }) }
                    ProfRow("image", "Save media to gallery", "Auto-save photos and videos", onClick = { saveMedia = !saveMedia; app.toast(if (saveMedia) "Saving media to gallery" else "Auto-save off", "", "🖼️") }) { CSwitch(saveMedia, { saveMedia = !saveMedia }) }
                    ProfRow("clock", "Disappearing messages", "Messages vanish after a set time", onClick = {
                        dis = (dis + 1) % 4; app.addMessage(id, Msg(0, "sys", "sys", "⏱️ Disappearing messages: ${Disappear[dis]}"))
                    }) { Txt(Disappear[dis], size = 13f, color = pal.mu, weight = FontWeight.Bold) }
                    ProfRow("shield", "Encryption", "Messages are end-to-end encrypted", onClick = { app.toast("Only you and ${chat.name} can read these messages", "", "🔐") })
                }
                // ----- groups in common -----
                Card {
                    ProfRow("users", "Design Squad 🎨", "12 members in common", onClick = { app.toast("Opening group…", "", "👥") })
                    ProfRow("users", "Weekend Plans", "5 members in common", onClick = { app.toast("Opening group…", "", "👥") })
                }
                // ----- danger -----
                Card {
                    ProfRow("eraser", "Clear chat", onClick = {
                        app.sheet { dismiss -> ConfirmSheet("Clear chat?", "All messages with ${chat.name} will be removed.", "Clear chat", "eraser", { app.thread(id).clear(); app.contactProfile = false }, dismiss) }
                    })
                    ProfRow("ban", if (blocked) "Unblock ${chat.name}" else "Block ${chat.name}", danger = true, onClick = {
                        if (blocked) { app.blocked.remove(id); app.addMessage(id, Msg(0, "sys", "sys", "✅ You unblocked ${chat.name}")); app.contactProfile = false }
                        else app.sheet { dismiss ->
                            ConfirmSheet("Block ${chat.name}?", "They won’t be able to message or call you.", "Block", "ban", {
                                app.blocked.add(id); app.addMessage(id, Msg(0, "sys", "sys", "🚫 You blocked ${chat.name}")); app.contactProfile = false
                            }, dismiss)
                        }
                    })
                    ProfRow("warning", "Report ${chat.name}", danger = true, onClick = {
                        app.sheet { dismiss ->
                            SheetTitle("Report ${chat.name}")
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                listOf("Spam", "Harassment", "Fake account", "Something else").forEach { r ->
                                    SheetBtn(r, { dismiss(); app.toast("Report sent. Thank you 💜", "", "✅") })
                                }
                            }
                        }
                    })
                }
            }
        }
        // full-screen media viewer
        AnimatedVisibility(viewer != null, enter = fadeIn(), exit = fadeOut()) {
            val v = viewer
            if (v != null) Box(Modifier.fillMaxSize().background(v.second).plainTap({ viewer = null }), contentAlignment = Alignment.Center) {
                Txt(v.first, size = 150f)
                Box(Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(16.dp).size(42.dp).background(Color(0x55000000), CircleShape), contentAlignment = Alignment.Center) {
                    ZIcon("x", size = 20.dp, tint = Color.White)
                }
            }
        }
    }
}

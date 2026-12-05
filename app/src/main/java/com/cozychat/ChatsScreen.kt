@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.cozychat

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay

fun showNewMessageSheet(app: AppState, withContacts: Boolean) {
    app.sheet { dismiss ->
        val pal = LocalPal.current
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 10.dp)) {
            Head("New message", size = 17.6f); Spacer(Modifier.width(6.dp)); ZIcon("spark", size = 18.dp, tint = pal.ac)
        }
        SheetTiles(
            listOf(Triple("user", "New chat", P4), Triple("users", "New group", P3), Triple("qr", "Scan QR", P5)),
            onTap = { i ->
                dismiss()
                app.toast(listOf("New chat", "New group", "Scan QR")[i], "Coming soon", "✨")
            }
        )
        if (withContacts) {
            Head("Contacts", Modifier.padding(top = 18.dp, bottom = 10.dp), size = 17.6f)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                app.chats.filter { !it.group }.take(6).forEach { c ->
                    Row(
                        Modifier.fillMaxWidth().tap({ dismiss(); app.openChat(c.id) }, down = 0.97f).neu(RR(20), fill = pal.c2).padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Avatar(c.emoji, c.id, size = 40.dp)
                        Txt(c.name, weight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun ChatsScreen() {
    val app = LocalApp.current
    val pal = LocalPal.current
    val sel = remember { mutableStateListOf<Int>() }
    LaunchedEffect(Unit) { if (app.ldChats) { delay(900); app.ldChats = false } }
    BackHandler(enabled = sel.isNotEmpty() && app.sheetEntry == null) { sel.clear() }
    BackHandler(enabled = app.chatArchiveView && sel.isEmpty() && app.sheetEntry == null) { app.chatArchiveView = false }

    val q = app.chatQuery.trim().lowercase()
    val f = app.chatFilter
    val view = app.chatArchiveView
    val visible = app.chats.filter { c ->
        (if (view) c.archived else !c.archived) &&
            (f == "all" || (f == "unread" && c.unread > 0) || (f == "groups" && c.group) || (f == "work" && c.work)) &&
            (q.isEmpty() || (c.name + " " + c.preview + " " + c.draft).lowercase().contains(q))
    }.sortedWith(compareByDescending<Chat> { it.pinned }.thenBy { it.ts })
    val pins = visible.filter { it.pinned }
    val rest = visible.filter { !it.pinned }
    val archivedCount = app.chats.count { it.archived }
    val counts = mapOf(
        "unread" to app.chats.count { !it.archived && it.unread > 0 },
        "groups" to app.chats.count { !it.archived && it.group },
        "work" to app.chats.count { !it.archived && it.work }
    )
    val unread = app.unreadTotal
    val picked = app.chats.filter { it.id in sel }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        // ----- header -----
        if (sel.isNotEmpty()) {
            val allPinned = picked.all { it.pinned }
            val allMuted = picked.all { it.muted }
            Row(
                Modifier.fillMaxWidth().heightIn(min = 68.dp).padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically
            ) {
                RoundBtn("x", { sel.clear() })
                Head("${sel.size} selected", Modifier.weight(1f).padding(start = 4.dp), size = 20.8f, maxLines = 1)
                RoundBtn(if (allPinned) "pin" else "pushpin", {
                    picked.forEach { c -> app.updateChat(c.id) { it.copy(pinned = !allPinned) } }; sel.clear()
                })
                RoundBtn(if (allMuted) "bell" else "bell-off", {
                    picked.forEach { c -> app.updateChat(c.id) { it.copy(muted = !allMuted) } }; sel.clear()
                })
                RoundBtn("check", {
                    val allRead = picked.all { it.unread == 0 }
                    picked.forEach { c -> app.updateChat(c.id) { it.copy(unread = if (allRead) 1 else 0) } }; sel.clear()
                })
                RoundBtn("archive", {
                    val n = picked.size; val un = picked.all { it.archived }
                    picked.forEach { c -> app.updateChat(c.id) { it.copy(archived = !un, pinned = false) } }; sel.clear()
                    app.toast(if (un) "$n chat unarchived" else "$n chat archived", "", "🗄️")
                })
                RoundBtn("trash", {
                    val ids = sel.toList()
                    app.sheet { dismiss ->
                        ConfirmSheet(
                            "Delete ${ids.size} chat${if (ids.size > 1) "s" else ""}?", "Messages will be removed from this device.",
                            "Delete", "trash", {
                                app.chats.removeAll { it.id in ids }; sel.clear(); app.toast("Chats deleted", "", "🗑️")
                            }, dismiss
                        )
                    }
                })
            }
        } else if (view) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 68.dp).padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically
            ) {
                RoundBtn("back", { app.chatArchiveView = false })
                Column(Modifier.weight(1f)) {
                    Head("Archived", size = 24.8f)
                    Txt("${visible.size} chats", size = 12.8f, color = pal.mu)
                }
            }
        } else {
            ScreenHeader(
                "chat", "Chats",
                if (app.ldChats) "Connecting…" else if (unread > 0) "$unread unread" else "All caught up ✨",
                onMenu = {
                    app.sheet { dismiss ->
                        SheetTitle("Chat options")
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SheetBtn("Mark all as read", { dismiss(); app.chats.indices.forEach { i -> app.chats[i] = app.chats[i].copy(unread = 0) } }, icon = "check")
                            SheetBtn("Switch light / dark", { dismiss(); app.flipTheme(pal.dark) }, icon = "moon")
                            SheetBtn("Open settings", { dismiss(); app.openSettings() }, icon = "settings")
                        }
                    }
                },
                emoji = app.S.s("logo")
            )
        }
        IndeterminateBar(app.ldChats, Modifier.padding(horizontal = 16.dp).padding(bottom = 4.dp))
        SearchBar(app.chatQuery, { app.chatQuery = it }, "Search chats and messages")
        if (!view) {
            FilterChips(
                listOf("all" to "All", "unread" to "Unread", "groups" to "Groups", "work" to "Work"),
                f, counts, onSelect = { app.chatFilter = it }
            )
        }

        // ----- list -----
        if (app.ldChats) {
            Column(Modifier.padding(horizontal = 12.dp).padding(top = 4.dp)) { repeat(7) { SkeletonRow() } }
        } else {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 140.dp)
            ) {
                if (!view && q.isEmpty() && f == "all" && archivedCount > 0) {
                    item(key = "archived-row") {
                        Row(
                            Modifier.fillMaxWidth().padding(bottom = 8.dp).tap({ app.chatArchiveView = true }, down = 0.97f)
                                .neu(RR(22), Neu.Inset).padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ZIcon("archive", size = 20.dp)
                            Txt("Archived", Modifier.weight(1f), weight = FontWeight.Bold)
                            Txt(archivedCount.toString(), Modifier.neu(RoundedFull).padding(horizontal = 10.dp, vertical = 1.dp), size = 12.8f)
                        }
                    }
                }
                if (pins.isNotEmpty()) {
                    item(key = "pin-label") {
                        Row(Modifier.padding(horizontal = 4.dp, vertical = 8.dp)) { SectionPill("Pinned", 1, icon = "pushpin") }
                    }
                    items(pins, key = { it.id }) { c ->
                        ChatRow(c, c.id in sel, sel, Modifier.animateItem())
                    }
                }
                if (rest.isNotEmpty()) {
                    if (pins.isNotEmpty()) item(key = "all-label") {
                        Row(Modifier.padding(horizontal = 4.dp, vertical = 8.dp)) { SectionPill("All chats", 2) }
                    }
                    items(rest, key = { it.id }) { c ->
                        ChatRow(c, c.id in sel, sel, Modifier.animateItem())
                    }
                }
                if (visible.isEmpty()) item(key = "empty") { EmptyState("🫠", "No chats found") }
            }
        }
    }
}

@Composable
private fun ChatRow(c: Chat, selected: Boolean, sel: MutableList<Int>, modifier: Modifier) {
    val app = LocalApp.current
    val pal = LocalPal.current
    val bg = if (selected) lerp(pal.cd, pal.ac, 0.24f) else pal.cd
    Row(
        modifier.fillMaxWidth().padding(bottom = 8.dp)
            .tap(
                onClick = {
                    if (sel.isNotEmpty()) { if (c.id in sel) sel.remove(c.id) else sel.add(c.id) }
                    else app.openChat(c.id)
                },
                onLong = { app.hap(10); if (c.id in sel) sel.remove(c.id) else sel.add(c.id) },
                down = 0.97f
            )
            .neu(RR(26), if (selected) Neu.Inset else Neu.Soft, fill = bg)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        Avatar(c.emoji, c.id, size = 56.dp, group = c.group, online = c.online, checked = selected)
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Head(c.name, Modifier.weight(1f, fill = false), size = 16.8f, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (c.fav) ZIcon("star", size = 13.dp, tint = pal.ac, filled = true)
                if (c.muted) ZIcon("bell-off", size = 13.dp, tint = pal.mu)
                Spacer(Modifier.weight(1f))
                Txt(c.time, size = 11.5f, color = if (c.unread > 0) pal.ac else pal.mu, weight = if (c.unread > 0) FontWeight.ExtraBold else FontWeight.SemiBold)
            }
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) { PreviewLine(c) }
                if (c.pinned && c.unread == 0) ZIcon("pushpin", size = 13.dp, tint = pal.mu)
                if (c.unread > 0) {
                    Txt(
                        c.unread.toString(),
                        Modifier.defaultMinSize(minWidth = 23.dp, minHeight = 23.dp)
                            .neu(RoundedFull, if (c.muted) Neu.Flat else Neu.Clay, fill = if (c.muted) pal.c2 else null, brush = if (c.muted) null else pal.g)
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                        size = 12f, weight = FontWeight.ExtraBold, color = if (c.muted) pal.mu else pal.on,
                        align = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun RowScope.PreviewLine(c: Chat) {
    val pal = LocalPal.current
    if (c.typing) {
        Txt("typing", size = 13.8f, color = pal.ac, weight = FontWeight.ExtraBold)
        Spacer(Modifier.width(5.dp))
        MiniDots(pal.ac)
        return
    }
    if (c.draft.isNotEmpty()) {
        Txt("Draft: ", size = 13.8f, color = Red, weight = FontWeight.ExtraBold)
        Txt(c.draft, Modifier.weight(1f, fill = false), size = 13.8f, color = pal.mu, maxLines = 1, overflow = TextOverflow.Ellipsis)
        return
    }
    if (c.mine) Txt("✓✓ ", size = 12.5f, color = if (c.ticks == 3) Blue else pal.mu)
    if (c.sender.isNotEmpty()) Txt("${c.sender}: ", size = 13.8f, color = pal.tx, weight = FontWeight.Bold, maxLines = 1)
    Txt(c.preview, Modifier.weight(1f, fill = false), size = 13.8f, color = pal.mu, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
fun MiniDots(color: Color) {
    val t = rememberInfiniteTransition(label = "mini")
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.height(10.dp)) {
        for (i in 0 until 3) {
            val y by t.animateFloat(
                0f, -4f,
                infiniteRepeatable(tween(550, delayMillis = i * 150, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "m$i"
            )
            Box(Modifier.offset(y = y.dp).size(5.dp).background(color, CircleShape))
        }
    }
}

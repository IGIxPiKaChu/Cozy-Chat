@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.cozychat

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay

private var demoCallShown = false
private val CallLinkBrush = Brush.linearGradient(listOf(Color(0xFFFFC4DE), Color(0xFFE1D4FF), Color(0xFFBFE6FF)))

fun copyCallLink(app: AppState) = app.copy("https://cozy.chat/call/you", "Call link copied")

fun showNewCallSheet(app: AppState) {
    app.sheet { dismiss ->
        val pal = LocalPal.current
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 8.dp)) {
            Head("New call", size = 18.4f); Spacer(Modifier.width(6.dp)); ZIcon("spark", size = 18.dp, tint = pal.ac)
        }
        SheetTiles(
            listOf(Triple("link", "Call link", P4), Triple("users", "Group call", P3), Triple("calendar", "Schedule", P5)),
            onTap = { i -> dismiss(); if (i == 0) copyCallLink(app) else app.toast("Coming soon", "", "✨") }
        )
        Head("Contacts", Modifier.padding(top = 14.dp, bottom = 8.dp), size = 18.4f)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Contacts.filter { it.group == 0 }.forEach { c ->
                Row(
                    Modifier.fillMaxWidth().tap({ dismiss(); app.chats.firstOrNull { it.name == c.name }?.let { app.openChat(it.id) } }, down = 0.97f)
                        .neu(RR(18), fill = pal.c2).padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Avatar(c.emoji, c.id, size = 40.dp)
                    Txt(c.name, Modifier.weight(1f), weight = FontWeight.Bold)
                    SmallCallBtn("phone") { dismiss(); app.startCall(c.id, false) }
                    SmallCallBtn("video") { dismiss(); app.startCall(c.id, true) }
                }
            }
        }
    }
}

@Composable
private fun SmallCallBtn(icon: String, onClick: () -> Unit) {
    Box(Modifier.size(38.dp, 34.dp).tap(onClick).neu(RR(14), fill = LocalPal.current.c2), contentAlignment = Alignment.Center) {
        ZIcon(icon, size = 17.dp)
    }
}

@Composable
fun CallsScreen() {
    val app = LocalApp.current
    val pal = LocalPal.current
    var f by remember { mutableStateOf("all") }
    var q by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { if (app.ldCalls) { delay(900); app.ldCalls = false } }
    LaunchedEffect(Unit) {
        if (!demoCallShown) {
            delay(14000)
            if (app.call == null && !demoCallShown && app.loggedIn) { demoCallShown = true; app.startCall(2, true, true) }
        }
    }
    val missed = app.missedTotal
    val ql = q.trim().lowercase()
    val list = app.calls.filter { (f == "all" || it.dir == f) && (ql.isEmpty() || app.contact(it.contact).name.lowercase().contains(ql)) }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        ScreenHeader(
            "phone", "Calls", if (app.ldCalls) "Loading…" else if (missed > 0) "$missed missed" else "No missed calls ✨",
            onMenu = {
                app.sheet { dismiss ->
                    SheetTitle("Call options")
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SheetBtn("Mark all as seen", { dismiss(); app.calls.indices.forEach { i -> app.calls[i] = app.calls[i].copy(unread = false) } }, icon = "check")
                        SheetBtn("Clear call log", {
                            app.sheet { d2 -> ConfirmSheet("Clear call log?", "All calls will be removed from this device.", "Clear", "trash", { app.calls.clear(); app.toast("Call log cleared", "", "🗑️") }, d2) }
                        }, icon = "trash")
                        SheetBtn("Switch light / dark", { dismiss(); app.flipTheme(pal.dark) }, icon = "moon")
                        SheetBtn("Open settings", { dismiss(); app.openSettings() }, icon = "settings")
                    }
                }
            }
        )
        IndeterminateBar(app.ldCalls, Modifier.padding(horizontal = 16.dp).padding(bottom = 4.dp))
        SearchBar(q, { q = it }, "Search calls")
        FilterChips(listOf("all" to "All", "miss" to "Missed", "in" to "Incoming", "out" to "Outgoing"), f, mapOf("miss" to missed), onSelect = { f = it })

        if (app.ldCalls) {
            Column(Modifier.padding(horizontal = 12.dp).padding(top = 4.dp)) { repeat(6) { SkeletonRow() } }
        } else {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 140.dp)) {
                if (q.isEmpty() && f == "all") {
                    item(key = "link") {
                        Row(
                            Modifier.fillMaxWidth().padding(bottom = 6.dp).tap({ copyCallLink(app) }, down = 0.97f)
                                .neu(RR(24), brush = CallLinkBrush).padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ZIcon("link", size = 24.dp, tint = Ink)
                            Column {
                                Head("Create call link", size = 16.5f, color = Ink)
                                Txt("Share a link so anyone can join your call", size = 12.8f, color = Ink.copy(alpha = 0.75f))
                            }
                        }
                    }
                    item(key = "fav-label") {
                        Row(Modifier.padding(horizontal = 4.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) { SectionPill("Favorites", 1, icon = "star") }
                    }
                    item(key = "favs") {
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 2.dp).padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Contacts.filter { it.fav }.forEach { c ->
                                Column(
                                    Modifier.width(108.dp).neu(RR(24), Neu.Soft).padding(horizontal = 8.dp, vertical = 12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Avatar(c.emoji, c.id, size = 54.dp)
                                    Head(c.name, size = 15.2f, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        SmallCallBtn("phone") { app.startCall(c.id, false) }
                                        SmallCallBtn("video") { app.startCall(c.id, true) }
                                    }
                                }
                            }
                        }
                    }
                }
                listOf(Triple("Today", 0, 1), Triple("Yesterday", 1, 2), Triple("Earlier", 2, 3)).forEach { (label, day, idx) ->
                    val rows = list.filter { it.day == day }
                    if (rows.isNotEmpty()) {
                        item(key = "label-$day") { Row(Modifier.padding(horizontal = 4.dp, vertical = 10.dp)) { SectionPill(label, idx) } }
                        items(rows.size, key = { rows[it].id }) { i -> CallRow(rows[i], Modifier.animateItem()) }
                    }
                }
                if (list.isEmpty()) item(key = "empty") { EmptyState("🫠", "No calls found") }
            }
        }
    }
}

@Composable
private fun CallRow(x: CallLog, modifier: Modifier) {
    val app = LocalApp.current
    val pal = LocalPal.current
    val c = app.contact(x.contact)
    Row(
        modifier.fillMaxWidth().padding(bottom = 8.dp).tap({ showCallDetail(app, x.id) }, down = 0.97f)
            .neu(RR(26), Neu.Soft).padding(horizontal = 12.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        Avatar(c.emoji, c.id, size = 54.dp, group = c.group > 0)
        Column(Modifier.weight(1f)) {
            Head(c.name + if (c.group > 0) " · ${c.group} people" else "", size = 16.5f, color = if (x.unread) Red else pal.tx, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                when (x.dir) {
                    "miss" -> { ZIcon("arrow-in", size = 14.dp, tint = Red, sw = 2.2f); Txt(" Missed", size = 13.1f, color = Red, weight = FontWeight.ExtraBold) }
                    "in" -> { ZIcon("arrow-in", size = 14.dp, tint = Green, sw = 2.2f); Txt(" ${fmtDur(x.dur)}", size = 13.1f, color = DarkGreen, weight = FontWeight.ExtraBold) }
                    else -> { ZIcon("arrow-out", size = 14.dp, tint = pal.mu, sw = 2.2f); Txt(" ${if (x.dur > 0) fmtDur(x.dur) else "No answer"}", size = 13.1f, color = pal.mu, weight = FontWeight.ExtraBold) }
                }
                Txt(" · ${x.time}", size = 13.1f, color = pal.mu)
            }
        }
        Box(
            Modifier.size(42.dp, 40.dp).tap({ app.startCall(c.id, x.video) }).neu(RR(16), brush = pal.g),
            contentAlignment = Alignment.Center
        ) { ZIcon(if (x.video) "video" else "phone", size = 19.dp, tint = pal.on) }
    }
}

private fun showCallDetail(app: AppState, id: Int) {
    val x = app.calls.firstOrNull { it.id == id } ?: return
    val c = app.contact(x.contact)
    if (x.unread) { val i = app.calls.indexOfFirst { it.id == id }; if (i >= 0) app.calls[i] = x.copy(unread = false) }
    app.sheet { dismiss ->
        val pal = LocalPal.current
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Avatar(c.emoji, c.id, size = 88.dp, group = c.group > 0)
            Head(c.name, Modifier.padding(top = 8.dp, bottom = 8.dp), size = 18.4f)
        }
        Row(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(Triple("chat", "Message", 0), Triple("phone", "Audio", 1), Triple("video", "Video", 2)).forEach { (ic, label, k) ->
                Column(
                    Modifier.weight(1f).tap({
                        dismiss()
                        when (k) {
                            0 -> app.chats.firstOrNull { it.name == c.name }?.let { app.openChat(it.id) } ?: app.toast("No chat with ${c.name} yet", "", "💬")
                            1 -> app.startCall(c.id, false)
                            else -> app.startCall(c.id, true)
                        }
                    }, down = 0.94f).neu(RR(20), fill = pal.c2).padding(vertical = 12.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)
                ) { ZIcon(ic, size = 22.dp); Txt(label, size = 12.5f, weight = FontWeight.Bold) }
            }
        }
        app.calls.filter { it.contact == x.contact }.forEach { y ->
            Row(
                Modifier.fillMaxWidth().padding(bottom = 8.dp).neu(RR(18), Neu.Inset).padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Txt(
                    (if (y.dir == "miss") "↙ Missed" else if (y.dir == "in") "↙ Incoming" else "↗ Outgoing") + if (y.video) " · video" else "",
                    Modifier.weight(1f), size = 14f
                )
                Txt(y.time + if (y.dur > 0) " · " + fmtDur(y.dur) else "", size = 14f, color = pal.mu)
            }
        }
        Spacer(Modifier.height(6.dp))
        SheetBtn("Remove this call", { dismiss(); app.calls.removeAll { it.id == id }; app.toast("Call removed", "", "🗑️") }, icon = "trash")
    }
}

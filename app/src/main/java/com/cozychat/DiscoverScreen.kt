@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.cozychat

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val INVITE_URL = "https://cozy.chat/i/you"
private val InviteBrush = Brush.linearGradient(listOf(Color(0xFFFFC4DE), Color(0xFFE1D4FF), Color(0xFFBFE6FF)))

@Composable
private fun JoinBtn(g: Group, big: Boolean = false) {
    val app = LocalApp.current
    val pal = LocalPal.current
    val joined = g.id in app.joined
    val loading = g.id in app.joining
    val mod = (if (big) Modifier.fillMaxWidth() else Modifier.widthIn(min = 78.dp)).tap({ joinGroup(app, g) }, enabled = !loading)
    Box(
        mod.neu(RoundedFull, if (joined) Neu.Clay else Neu.Clay, brush = if (joined) null else pal.g).padding(horizontal = 16.dp, vertical = if (big) 14.dp else 8.dp),
        contentAlignment = Alignment.Center
    ) {
        if (loading) BounceDots(pal.on, 5.dp, 3.dp)
        else if (joined) Row(verticalAlignment = Alignment.CenterVertically) {
            Txt("Joined", size = 13f, weight = FontWeight.ExtraBold); Spacer(Modifier.width(4.dp)); ZIcon("check", size = 14.dp, sw = 2.6f)
        }
        else Txt("Join", size = 13f, weight = FontWeight.ExtraBold, color = pal.on)
    }
}

@Composable
private fun AddBtn(p: Person, big: Boolean = false) {
    val app = LocalApp.current
    val pal = LocalPal.current
    val on = p.id in app.added
    Box(
        (if (big) Modifier.fillMaxWidth() else Modifier.widthIn(min = 78.dp)).tap({ togglePerson(app, p) })
            .neu(RoundedFull, brush = if (on) null else pal.g).padding(horizontal = 16.dp, vertical = if (big) 14.dp else 8.dp),
        contentAlignment = Alignment.Center
    ) {
        if (on) Row(verticalAlignment = Alignment.CenterVertically) {
            Txt("Added", size = 13f, weight = FontWeight.ExtraBold); Spacer(Modifier.width(4.dp)); ZIcon("check", size = 14.dp, sw = 2.6f)
        } else Txt("+ Add", size = 13f, weight = FontWeight.ExtraBold, color = pal.on)
    }
}

private fun joinGroup(app: AppState, g: Group) {
    if (g.id in app.joined) {
        app.sheet { dismiss ->
            ConfirmSheet("Leave ${g.name}?", "You can rejoin anytime.", "Leave group", "logout", { app.joined.remove(g.id); app.toast("Left ${g.name}", "", "🚪") }, dismiss)
        }
        return
    }
    if (g.id in app.joining) return
    app.joining.add(g.id)
    app.scope.launch {
        delay(900)
        app.joining.remove(g.id); app.joined.add(g.id)
        app.toast("Joined ${g.name}", "", "🎉"); app.burst(0.82f, 0.5f, listOf("🎉", "✨", "💖", "🥳", "🌸", "⭐", "🎊"))
    }
}

private fun togglePerson(app: AppState, p: Person) {
    if (p.id in app.added) app.added.remove(p.id) else app.added.add(p.id)
    app.toast(if (p.id in app.added) "${p.name} added to contacts" else "Removed ${p.name}", "", if (p.id in app.added) "💜" else "👤")
}

private fun messagePerson(app: AppState, p: Person) {
    val c = app.chats.firstOrNull { it.name == p.name }
    if (c != null) app.openChat(c.id) else app.toast("Say hi to ${p.name}", "Start the chat from New → New chat", "💬")
}

private fun groupSheet(app: AppState, g: Group) {
    app.sheet { dismiss ->
        val pal = LocalPal.current
        val cat = DiscoverCats.firstOrNull { it.first == g.cat }?.second ?: ""
        val members = g.members + if (g.id in app.joined) 1 else 0
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Avatar(g.emoji, g.id, size = 88.dp, group = true)
            Head(g.name, Modifier.padding(top = 8.dp), size = 18.4f)
            Txt(g.desc, Modifier.padding(top = 4.dp, bottom = 12.dp), color = pal.mu, align = TextAlign.Center)
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("${fmtCount(members)} members", "${g.online} online", cat.substringAfter(' ')).forEach {
                Txt(it, Modifier.neu(RoundedFull, Neu.Inset).padding(horizontal = 13.dp, vertical = 6.dp), size = 12.8f, weight = FontWeight.Bold)
            }
        }
        Head("Sneak peek", Modifier.padding(bottom = 8.dp), size = 18.4f)
        Column(Modifier.padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Aria: welcome to ${g.name}! 👋", "Kai: today’s topic is pinned 📌", "Mia: who’s here for the session? 🙋").forEachIndexed { i, t ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (i % 2 == 1) Arrangement.End else Arrangement.Start) {
                    Txt(t, Modifier.widthIn(max = 300.dp).neu(RR(20), Neu.Soft, fill = pal.c2).padding(horizontal = 14.dp, vertical = 9.dp), size = 14f)
                }
            }
        }
        JoinBtn(g, big = true)
    }
}

private fun personSheet(app: AppState, p: Person) {
    app.sheet { dismiss ->
        val pal = LocalPal.current
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Avatar(p.emoji, p.id + 2, size = 88.dp)
            Head(p.name, Modifier.padding(top = 8.dp), size = 18.4f)
            Txt(p.user, Modifier.padding(top = 2.dp, bottom = 12.dp), color = pal.mu)
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
            listOf(p.about, "${p.mutual} mutual groups").forEach {
                Txt(it, Modifier.neu(RoundedFull, Neu.Inset).padding(horizontal = 13.dp, vertical = 6.dp), size = 12.8f, weight = FontWeight.Bold)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SheetBtn("Message", { dismiss(); messagePerson(app, p) }, icon = "chat")
            AddBtn(p, big = true)
        }
    }
}

@Composable
fun DiscoverScreen() {
    val app = LocalApp.current
    val pal = LocalPal.current
    val scope = rememberCoroutineScope()
    var q by remember { mutableStateOf("") }
    var rq by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (app.ldDisc) { delay(900); app.ldDisc = false } }
    LaunchedEffect(q) {
        if (q.isBlank()) { searching = false; rq = "" } else { searching = true; delay(350); rq = q.trim(); searching = false }
    }
    val groups = remember { seedGroups() }
    val people = remember(app.peopleRot) {
        val all = seedPeople(); val k = (app.peopleRot * 2) % all.size
        all.drop(k) + all.take(k)
    }
    val featured = groups.filter { it.featured }
    val cat = app.discCat

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        ScreenHeader(
            "compass", "Discover", "Find people and groups to chat with",
            onMenu = {
                app.sheet { dismiss ->
                    SheetTitle("Discover options")
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SheetBtn("Refresh suggestions", {
                            dismiss()
                            scope.launch { delay(240); app.ldDisc = true; delay(900); app.peopleRot++; app.ldDisc = false }
                        }, icon = "refresh")
                        SheetBtn("Switch light / dark", { dismiss(); app.flipTheme(pal.dark) }, icon = "moon")
                        SheetBtn("Open settings", { dismiss(); app.openSettings() }, icon = "settings")
                    }
                }
            }
        )
        IndeterminateBar(app.ldDisc, Modifier.padding(horizontal = 16.dp).padding(bottom = 4.dp))
        SearchBar(q, { q = it }, "Search people, groups or @username")

        if (app.ldDisc) {
            Column(Modifier.padding(top = 10.dp)) {
                val sh = shimmerBrush()
                Box(Modifier.padding(horizontal = 14.dp, vertical = 10.dp).fillMaxWidth().height(176.dp).neu(RR(26), Neu.Soft).background(sh, RR(26)))
                Box(Modifier.padding(horizontal = 14.dp, vertical = 10.dp).fillMaxWidth().height(120.dp).neu(RR(26), Neu.Soft).background(sh, RR(26)))
                repeat(4) { Box(Modifier.padding(horizontal = 14.dp, vertical = 10.dp).fillMaxWidth().height(78.dp).neu(RR(26), Neu.Soft).background(sh, RR(26))) }
            }
        } else if (q.isNotBlank()) {
            if (searching) {
                Box(Modifier.fillMaxWidth().padding(top = 30.dp), contentAlignment = Alignment.Center) { BounceDots(pal.ac, 8.dp, 5.dp) }
            } else {
                val t = rq.lowercase()
                val pr = people.filter { (it.name + " " + it.user + " " + it.about).lowercase().contains(t) }
                val gr = groups.filter { (it.name + " " + it.desc).lowercase().contains(t) }
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 4.dp, bottom = 140.dp)) {
                    if (pr.isNotEmpty()) {
                        item { Row(Modifier.padding(start = 18.dp, top = 12.dp, bottom = 10.dp)) { SectionPill("People", 2) } }
                        items(pr.size) { PersonRow(pr[it]) }
                    }
                    if (gr.isNotEmpty()) {
                        item { Row(Modifier.padding(start = 18.dp, top = 12.dp, bottom = 10.dp)) { SectionPill("Groups", 3) } }
                        items(gr.size) { GroupRow(gr[it]) }
                    }
                    if (pr.isEmpty() && gr.isEmpty()) item {
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            EmptyState("🫠", "No matches for “$rq”")
                            if (rq.startsWith("@")) Box(Modifier.tap({ app.toast("No user found with that username", "", "🔍") }).neu(RoundedFull, brush = pal.g).padding(horizontal = 16.dp, vertical = 8.dp)) {
                                Txt("Find this username", size = 13f, weight = FontWeight.ExtraBold, color = pal.on)
                            }
                        }
                    }
                }
            }
        } else {
            val pager = rememberPagerState { featured.size }
            LaunchedEffect(featured.size) {
                while (true) {
                    delay(4200)
                    if (!pager.isScrollInProgress && featured.isNotEmpty()) pager.animateScrollToPage((pager.currentPage + 1) % featured.size)
                }
            }
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 140.dp)) {
                item { Row(Modifier.padding(start = 18.dp, top = 16.dp, bottom = 10.dp)) { SectionPill("Featured groups", 1, icon = "spark") } }
                item {
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        HorizontalPager(
                            pager, contentPadding = PaddingValues(horizontal = 14.dp), pageSpacing = 12.dp,
                            pageSize = PageSize.Fixed(maxWidth * 0.82f)
                        ) { i -> FeaturedCard(featured[i]) }
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
                        featured.indices.forEach { j ->
                            val w by animateDpAsState(if (j == pager.currentPage) 22.dp else 7.dp, label = "dot$j")
                            Box(Modifier.size(w, 7.dp).background(if (j == pager.currentPage) pal.ac else pal.c2, RoundedFull))
                        }
                    }
                }
                item { Row(Modifier.padding(start = 18.dp, top = 16.dp, bottom = 10.dp)) { SectionPill("People you may know", 2, icon = "users") } }
                item {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        people.forEach { p ->
                            Column(
                                Modifier.width(132.dp).tap({ personSheet(app, p) }, down = 0.96f).neu(RR(26), Neu.Soft).padding(horizontal = 10.dp, vertical = 14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Avatar(p.emoji, p.id + 2, size = 56.dp)
                                Head(p.name, size = 16f, maxLines = 1)
                                Txt("${p.mutual} mutual groups", size = 12f, color = pal.mu, maxLines = 1)
                                AddBtn(p)
                            }
                        }
                    }
                }
                item { Row(Modifier.padding(start = 18.dp, top = 8.dp, bottom = 10.dp)) { SectionPill("Popular groups", 3, icon = "flame") } }
                item {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp).padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DiscoverCats.forEach { (k, label) ->
                            val on = k == cat
                            val (lead, text) = splitLead(label)
                            Row(
                                Modifier.tap({ app.discCat = k }).neu(RoundedFull, brush = if (on) pal.g else null).padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (k == "all") { ZIcon("spark", size = 16.dp, tint = if (on) pal.on else pal.tx); Spacer(Modifier.width(6.dp)) }
                                else if (lead.isNotEmpty()) { Txt(lead, size = 15f); Spacer(Modifier.width(6.dp)) }
                                Txt(text, weight = FontWeight.Bold, color = if (on) pal.on else pal.tx)
                            }
                        }
                    }
                }
                val list = groups.filter { cat == "all" || it.cat == cat }
                if (list.isEmpty()) item { EmptyState("🫠", "No groups here yet") }
                items(list.size, key = { list[it].id }) { GroupRow(list[it], Modifier.animateItem()) }
                item {
                    Column(
                        Modifier.padding(14.dp, 16.dp).fillMaxWidth().neu(RR(30), brush = InviteBrush).padding(20.dp)
                    ) {
                        ZIcon("gift", size = 34.dp, tint = Ink)
                        Head("Invite friends", Modifier.padding(top = 6.dp), size = 18.4f, color = Ink)
                        Txt("Chat is cozier together. Share your link and they can join in one tap.", Modifier.padding(top = 2.dp, bottom = 12.dp), color = Ink.copy(alpha = 0.8f))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(Triple("link", "Copy link", 0), Triple("qr", "QR", 1), Triple("share", "Share", 2)).forEach { (ic, label, k) ->
                                Row(
                                    Modifier.weight(1f).tap({
                                        when (k) {
                                            0 -> app.copy(INVITE_URL, "Invite link copied")
                                            1 -> app.sheet { _ ->
                                                SheetTitle("Your invite QR", center = true)
                                                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { QrCode(0) }
                                                Txt("Scan to join your chats", Modifier.fillMaxWidth().padding(top = 12.dp), color = pal.mu, align = TextAlign.Center)
                                            }
                                            else -> app.share(INVITE_URL)
                                        }
                                    }, down = 0.94f).neu(RR(18), Neu.Soft, fill = Color(0xCCFFFFFF)).padding(vertical = 11.dp),
                                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
                                ) { ZIcon(ic, size = 16.dp, tint = Ink); Spacer(Modifier.width(5.dp)); Txt(label, size = 13f, weight = FontWeight.ExtraBold, color = Ink) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeaturedCard(g: Group) {
    val app = LocalApp.current
    val t = rememberInfiniteTransition(label = "fe")
    val y by t.animateFloat(0f, -6f, infiniteRepeatable(tween(1200, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "fy")
    val members = g.members + if (g.id in app.joined) 1 else 0
    Column(
        Modifier.fillMaxWidth().heightIn(min = 176.dp).tap({ groupSheet(app, g) }, down = 0.97f)
            .neu(RR(30), brush = avatarBrush(g.id)).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Txt(g.emoji, Modifier.offset(y = y.dp), size = 51f)
        Head(g.name, size = 20f, color = Ink)
        Txt(g.desc, size = 13f, color = Ink.copy(alpha = 0.8f))
        Spacer(Modifier.weight(1f))
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                ZIcon("users", size = 14.dp, tint = Ink); Txt(" ${fmtCount(members)} · ", size = 13f, color = Ink, weight = FontWeight.Bold)
                ZIcon("dot", size = 10.dp, tint = Green, filled = true); Txt(" ${g.online}", size = 13f, color = Ink, weight = FontWeight.Bold)
            }
            JoinBtn(g)
        }
    }
}

@Composable
private fun GroupRow(g: Group, modifier: Modifier = Modifier) {
    val app = LocalApp.current
    val pal = LocalPal.current
    val members = g.members + if (g.id in app.joined) 1 else 0
    Row(
        modifier.padding(horizontal = 14.dp).padding(bottom = 10.dp).fillMaxWidth().tap({ groupSheet(app, g) }, down = 0.97f)
            .neu(RR(26), Neu.Soft).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        Avatar(g.emoji, g.id, size = 56.dp, group = true)
        Column(Modifier.weight(1f)) {
            Head(g.name, size = 16.5f, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Txt(g.desc, size = 12.8f, color = pal.mu, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                ZIcon("users", size = 12.dp, tint = pal.mu); Txt(" ${fmtCount(members)} · ", size = 12f, color = pal.mu)
                ZIcon("dot", size = 9.dp, tint = Green, filled = true); Txt(" ${g.online} online", size = 12f, color = pal.mu)
            }
        }
        JoinBtn(g)
    }
}

@Composable
private fun PersonRow(p: Person) {
    val app = LocalApp.current
    val pal = LocalPal.current
    Row(
        Modifier.padding(horizontal = 14.dp).padding(bottom = 10.dp).fillMaxWidth().tap({ personSheet(app, p) }, down = 0.97f)
            .neu(RR(26), Neu.Soft).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        Avatar(p.emoji, p.id + 2, size = 56.dp)
        Column(Modifier.weight(1f)) {
            Head(p.name, size = 16.5f, maxLines = 1)
            Txt("${p.user} · ${p.about}", size = 12.8f, color = pal.mu, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        AddBtn(p)
    }
}

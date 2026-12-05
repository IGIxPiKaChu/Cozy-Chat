@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.cozychat

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val OlderMsgs = listOf(
    Msg(-3, "her", "text", "good morning ☀️", "Yesterday"),
    Msg(-2, "me", "text", "morning!! 🌸 slept so well", "Yesterday", 3),
    Msg(-1, "her", "text", "same, cozy rain sounds 🌧️", "Yesterday")
)

private fun posMod(a: Int, b: Int) = Math.floorMod(a, b)

private fun snippet(m: Msg) = when (m.type) {
    "img" -> "📷 Photo"; "voice" -> "🎤 Voice message"; "gif" -> "GIF · ${m.text}"; "stk" -> "Sticker ${m.text}"
    "lbl" -> m.text; "poll" -> "📊 ${m.text}"; "loc" -> "📍 Location"; "doc", "ct" -> "📎 ${m.text}"; else -> m.text
}

@Composable
fun GifEmoji(anim: Int, emoji: String, size: Float) {
    val t = rememberInfiniteTransition(label = "gif")
    val dur = when (anim) { 2 -> 1600; 3 -> 350; 4 -> 450; 5 -> 300; else -> 800 }
    val p by t.animateFloat(0f, 1f, if (anim == 2) infiniteRepeatable(tween(dur, easing = LinearEasing)) else infiniteRepeatable(tween(dur, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "gp")
    Txt(
        emoji,
        Modifier.graphicsLayer {
            when (anim) {
                1 -> { translationY = -14f * density * p; scaleX = 1f + 0.1f * p; scaleY = 1f + 0.1f * p }
                2 -> rotationZ = 360f * p
                3 -> { translationX = (p * 12f - 6f) * density; rotationZ = p * 12f - 6f }
                4 -> { scaleX = 1f + 0.3f * p; scaleY = 1f + 0.3f * p }
                else -> rotationZ = p * 28f - 14f
            }
        },
        size = size
    )
}

@Composable
private fun FloatingEmojiLayer() {
    val t = rememberInfiniteTransition(label = "float")
    BoxWithConstraints(Modifier.fillMaxSize()) {
        FloatingEmojis.forEachIndexed { j, e ->
            val p by t.animateFloat(0f, 1f, infiniteRepeatable(tween((5 + j % 4) * 1000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "f$j")
            Txt(
                e,
                Modifier.offset(maxWidth * (((j * 37 + 8) % 90) / 100f), maxHeight * (((j * 23 + 10) % 82) / 100f))
                    .graphicsLayer { translationY = -16f * density * p; rotationZ = (j * 29 % 60 - 30).toFloat() + 8f * p; alpha = 0.28f },
                size = (22 + j % 3 * 10).toFloat()
            )
        }
    }
}

@Composable
fun ChatScreen() {
    val app = LocalApp.current
    val pal = LocalPal.current
    val id = app.chatId ?: return
    val chat = app.chat(id) ?: return
    val msgs = app.thread(id)
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val blocked = id in app.blocked
    var input by remember(id) { mutableStateOf(chat.draft) }
    val inputNow = rememberUpdatedState(input)
    var replyTo by remember(id) { mutableStateOf(0) }
    var emojiOpen by remember(id) { mutableStateOf(false) }
    var tab by remember(id) { mutableStateOf(0) }
    val cats = remember(id) { mutableStateListOf(0, 0, 0) }
    var gq by remember(id) { mutableStateOf("") }
    val recents = remember { mutableStateListOf<String>().apply { addAll(RecentEmojis) } }
    var rec by remember(id) { mutableStateOf(false) }
    var recSecs by remember(id) { mutableStateOf(0) }
    var playing by remember(id) { mutableStateOf(0) }
    var connecting by remember(id) { mutableStateOf(true) }
    var loadingOlder by remember(id) { mutableStateOf(false) }
    var userScrolled by remember(id) { mutableStateOf(false) }

    DisposableEffect(id) { onDispose { app.updateChat(id) { it.copy(draft = inputNow.value) } } }
    LaunchedEffect(id) { delay(1600); connecting = false }
    LaunchedEffect(rec) { if (rec) { recSecs = 0; while (true) { delay(1000); recSecs++ } } }
    LaunchedEffect(listState) { snapshotFlow { listState.isScrollInProgress }.collect { if (it) userScrolled = true } }
    val atTop = !listState.canScrollForward
    LaunchedEffect(atTop, userScrolled) {
        if (atTop && userScrolled && id !in app.olderLoaded && !loadingOlder) {
            loadingOlder = true
            delay(1400)
            app.thread(id).addAll(0, OlderMsgs)
            app.olderLoaded.add(id); loadingOlder = false
        }
    }
    val typing = chat.typing
    LaunchedEffect(msgs.size, typing) { if (listState.firstVisibleItemIndex <= 2) listState.animateScrollToItem(0) }
    LaunchedEffect(playing) { if (playing != 0) { val d = msgs.firstOrNull { it.id == playing }?.dur ?: 5; delay(d * 1000L); if (playing != 0) playing = 0 } }

    fun status(): String = if (connecting) "connecting…" else if (typing) "typing…" else if (chat.group) "${chat.id * 3 + 4} members" else if (chat.online) "online" else "last seen recently"

    fun send(m: Msg) {
        app.addMessage(id, m.copy(from = "me", status = if (m.uploading) 1 else 1, replyTo = replyTo))
        replyTo = 0; emojiOpen = false
        app.simulateReply(id)
    }
    fun sendText() {
        val v = input.trim()
        if (v.isEmpty()) return
        send(Msg(0, "me", "text", v)); input = ""
    }
    fun upload(msgId: Int) {
        scope.launch {
            var p = 0
            while (p < 100) {
                delay(110); p = minOf(100, p + 6)
                app.editMessage(id, msgId) { it.copy(progress = p, uploading = p < 100) }
            }
        }
    }
    fun react(m: Msg, e: String) {
        val has = e in m.reactions
        app.editMessage(id, m.id) { it.copy(reactions = if (has) it.reactions - e else it.reactions + e) }
        if (!has) app.burst(0.5f, 0.55f, List(7) { e })
    }
    fun openActions(m: Msg) {
        app.sheet { dismiss ->
            val p = LocalPal.current
            Txt(snippet(m), Modifier.fillMaxWidth().padding(bottom = 12.dp).neu(RR(16), Neu.Inset).padding(12.dp), color = p.mu, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                ReactionEmojis.forEach { e ->
                    Box(Modifier.size(46.dp).tap({ dismiss(); react(m, e) }, down = 0.8f).neu(CircleShape, Neu.Soft, fill = p.c2), contentAlignment = Alignment.Center) { Txt(e, size = 24f) }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SheetBtn("Reply", { dismiss(); replyTo = m.id }, icon = "reply")
                SheetBtn("Copy", { dismiss(); app.copy(m.text, "Copied") }, icon = "copy")
                SheetBtn("Delete", { dismiss(); app.thread(id).removeAll { it.id == m.id } }, icon = "trash", danger = true)
            }
        }
    }
    fun openAttach() {
        app.sheet { dismiss ->
            val p = LocalPal.current
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 10.dp)) {
                Head("Share something", size = 17.6f); Spacer(Modifier.width(6.dp)); ZIcon("spark", size = 18.dp, tint = p.ac)
            }
            SheetTiles(
                listOf(Triple("camera", "Camera", P0), Triple("image", "Gallery", P4), Triple("file", "Document", P3), Triple("pin", "Location", P2), Triple("user", "Contact", P5), Triple("bar-chart", "Poll", P1)),
                onTap = { n ->
                    dismiss()
                    if (n < 2) {
                        val g = SendImages.random()
                        val nid = app.addMessage(id, Msg(0, "me", "img", "", emoji = g.emoji, g1 = g.a, g2 = g.b, uploading = true, progress = 0, replyTo = replyTo))
                        replyTo = 0; upload(nid)
                    } else {
                        val m = when (n) {
                            2 -> Msg(0, "me", "doc", "Design-brief.pdf", uploading = true, progress = 0)
                            3 -> Msg(0, "me", "loc")
                            4 -> Msg(0, "me", "ct", "Riya Sharma")
                            else -> Msg(0, "me", "poll", "Movie night? 🍿", options = listOf(PollOpt("Tonight 🌙", 0), PollOpt("Weekend 🎬", 0), PollOpt("Skip 😴", 0)))
                        }
                        val nid = app.addMessage(id, m.copy(replyTo = replyTo)); replyTo = 0
                        if (n == 2) upload(nid)
                        if (n == 5) scope.launch {
                            delay(2600)
                            app.editMessage(id, nid) { x -> val k = (0..2).random(); x.copy(options = x.options.mapIndexed { i, o -> if (i == k) o.copy(v = o.v + 1) else o }) }
                        }
                    }
                    app.simulateReply(id)
                }
            )
        }
    }
    fun openMore() {
        app.sheet { dismiss ->
            SheetTitle("Chat options")
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SheetBtn("Switch light / dark", { dismiss(); app.flipTheme(pal.dark) }, icon = "moon")
                SheetBtn("Clear chat", { dismiss(); app.thread(id).clear() }, icon = "eraser")
            }
        }
    }

    val wall = app.S.s("wall")
    Box(Modifier.fillMaxSize()) {
        if (wall == "Cozy") { Backdrop(); FloatingEmojiLayer() } else Wallpaper(wall, pal.bg, pal.mu, Modifier.fillMaxSize())

        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            // ----- header -----
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically
            ) {
                RoundBtn("back", { app.closeChat() }, size = 42.dp, radius = 16.dp, iconSize = 22.dp)
                Row(
                    Modifier.weight(1f).plainTap({ app.contactProfile = true }),
                    horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically
                ) {
                    Avatar(chat.emoji, chat.id, size = 44.dp, group = chat.group, online = chat.online && !connecting)
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Head(chat.name, size = 17f, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                            if (chat.muted) ZIcon("bell-off", size = 13.dp, tint = pal.mu)
                        }
                        Txt(status(), size = 12.5f, color = if (typing) pal.ac else pal.mu, weight = if (typing) FontWeight.ExtraBold else FontWeight.SemiBold, maxLines = 1)
                    }
                }
                RoundBtn("phone", { app.startCallWith(chat.name, chat.emoji, chat.id, false) }, size = 42.dp, radius = 16.dp)
                RoundBtn("video", { app.startCallWith(chat.name, chat.emoji, chat.id, true) }, size = 42.dp, radius = 16.dp)
                RoundBtn("dots", { openMore() }, size = 42.dp, radius = 16.dp)
            }
            IndeterminateBar(connecting, Modifier.padding(horizontal = 14.dp))

            // ----- messages -----
            Box(Modifier.weight(1f).fillMaxWidth()) {
                val ordered = msgs.asReversed()
                LazyColumn(
                    Modifier.fillMaxSize(), state = listState, reverseLayout = true,
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.Bottom)
                ) {
                    if (typing) item(key = "typing") {
                        Row(Modifier.fillMaxWidth()) {
                            Box(Modifier.neu(bubbleShape(false, app), Neu.Soft, fill = P4).padding(horizontal = 16.dp, vertical = 12.dp)) { TypingIndicator(app.S.s("ti"), Ink) }
                        }
                    }
                    items(ordered.size, key = { ordered[it].id }) { i ->
                        val m = ordered[i]
                        MessageRow(m, msgs, playing, Modifier.animateItem(), { openActions(m) }, { playing = if (playing == m.id) 0 else m.id }) { k ->
                            app.editMessage(id, m.id) { x ->
                                if (x.my == k) x else x.copy(
                                    my = k,
                                    options = x.options.mapIndexed { n, o -> if (n == k) o.copy(v = o.v + 1) else if (n == x.my) o.copy(v = o.v - 1) else o }
                                )
                            }
                        }
                    }
                    item(key = "sys-enc") { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { SysPill("🔒 Messages are end-to-end encrypted") } }
                    item(key = "date") { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { SectionPill("Today", 1) } }
                    if (loadingOlder) item(key = "older") {
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Txt("Loading earlier messages…", size = 12.5f, color = pal.mu)
                            val sh = shimmerBrush()
                            Box(Modifier.fillMaxWidth(0.55f).height(40.dp).background(sh, RR(20)).align(Alignment.Start))
                            Box(Modifier.fillMaxWidth(0.4f).height(40.dp).background(sh, RR(20)).align(Alignment.End))
                        }
                    }
                }
                val showDown = listState.firstVisibleItemIndex > 2
                if (showDown) {
                    Box(
                        Modifier.align(Alignment.BottomEnd).padding(14.dp).size(42.dp)
                            .tap({ scope.launch { listState.animateScrollToItem(0) } }).neu(CircleShape),
                        contentAlignment = Alignment.Center
                    ) { ZIcon("arrow-down", size = 20.dp) }
                }
            }

            // ----- composer -----
            Column(Modifier.fillMaxWidth().imePadding().navigationBarsPadding().padding(horizontal = 12.dp).padding(bottom = 10.dp)) {
                val rm = if (replyTo != 0) msgs.firstOrNull { it.id == replyTo } else null
                AnimatedVisibility(rm != null) {
                    if (rm != null) Row(
                        Modifier.fillMaxWidth().padding(bottom = 8.dp).neu(RR(18), Neu.Inset).padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.width(3.dp).height(30.dp).background(pal.ac, RR(2)))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Txt(if (rm.from == "me") "You" else chat.name, size = 12f, color = pal.lk, weight = FontWeight.ExtraBold)
                            Txt(snippet(rm), size = 13f, color = pal.mu, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Box(Modifier.size(34.dp).tap({ replyTo = 0 }), contentAlignment = Alignment.Center) { ZIcon("x", size = 18.dp, tint = pal.mu) }
                    }
                }
                AnimatedVisibility(emojiOpen && !blocked) {
                    EmojiPanel(tab, { tab = it }, cats, gq, { gq = it }, recents,
                        onEmoji = { e -> input += e; recents.remove(e); recents.add(0, e); while (recents.size > 24) recents.removeAt(recents.lastIndex) },
                        onSticker = { s, word -> send(if (word) Msg(0, "me", "lbl", s) else Msg(0, "me", "stk", s)) },
                        onGif = { g -> send(Msg(0, "me", "gif", g.name, emoji = g.emoji, anim = g.anim, g1 = g.a, g2 = g.b)) })
                }
                if (blocked) {
                    Row(Modifier.fillMaxWidth().neu(RR(26), Neu.Inset).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        ZIcon("ban", size = 18.dp, tint = Red); Spacer(Modifier.width(8.dp))
                        Txt("You blocked ${chat.name}", Modifier.weight(1f), color = pal.mu)
                        SmallBtn("Unblock", { app.blocked.remove(id); app.addMessage(id, Msg(0, "sys", "sys", "✅ You unblocked ${chat.name}")) })
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (rec) {
                            val t = rememberInfiniteTransition(label = "rec")
                            val pulse by t.animateFloat(0.3f, 1f, infiniteRepeatable(tween(600), RepeatMode.Reverse), label = "rp")
                            Row(
                                Modifier.weight(1f).neu(RoundedFull, Neu.Inset).padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(Modifier.size(12.dp).alpha(pulse).background(Red, CircleShape))
                                Txt("0:${recSecs.toString().padStart(2, '0')}", weight = FontWeight.ExtraBold)
                                Row(Modifier.weight(1f).height(22.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                                    for (j in 0 until 7) {
                                        val s by t.animateFloat(0.25f, 1f, infiniteRepeatable(tween(500, delayMillis = j * 60), RepeatMode.Reverse), label = "eq$j")
                                        Box(Modifier.width(4.dp).fillMaxHeight().graphicsLayer { scaleY = s }.background(pal.ac, RR(2)))
                                    }
                                }
                                Box(Modifier.size(30.dp).tap({ rec = false }), contentAlignment = Alignment.Center) { ZIcon("x", size = 18.dp, tint = pal.mu) }
                            }
                        } else {
                            val rot by animateFloatAsState(if (emojiOpen) 20f else 0f, spring(0.5f), label = "emrot")
                            Box(Modifier.size(46.dp).tap({ emojiOpen = !emojiOpen }).neu(CircleShape, if (emojiOpen) Neu.Inset else Neu.Clay), contentAlignment = Alignment.Center) {
                                ZIcon("smile", Modifier.rotate(rot), size = 24.dp, tint = if (emojiOpen) pal.lk else pal.tx)
                            }
                            Row(Modifier.weight(1f).neu(RoundedFull, Neu.Inset).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                CInput(input, { input = it }, Modifier.weight(1f), placeholder = "Message…", ime = ImeAction.Send, onAction = { sendText() })
                            }
                            Box(Modifier.size(46.dp).tap({ openAttach() }).neu(CircleShape), contentAlignment = Alignment.Center) { ZIcon("paperclip", size = 22.dp) }
                        }
                        val sendMode = input.isNotBlank() || rec
                        Box(
                            Modifier.size(50.dp).tap({
                                if (input.isNotBlank()) sendText()
                                else if (rec) { rec = false; if (recSecs > 0) { send(Msg(0, "me", "voice", dur = recSecs)) } }
                                else { rec = true; emojiOpen = false; app.hap(20) }
                            }, down = 0.88f).neu(CircleShape, brush = pal.g),
                            contentAlignment = Alignment.Center
                        ) {
                            Crossfade(sendMode, label = "sendmode") { m -> ZIcon(if (m) "send" else "mic", size = 22.dp, tint = pal.on) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SysPill(text: String) {
    Txt(text, Modifier.neu(RoundedFull, Neu.Soft, fill = P2).padding(horizontal = 14.dp, vertical = 5.dp), size = 12.4f, color = Ink, weight = FontWeight.Bold)
}

private fun bubbleShape(me: Boolean, app: AppState): Shape {
    val r = app.S.i("rad").dp
    val tail = if (app.S.s("bub") == "Solid") r else 7.dp
    return if (me) RoundedCornerShape(r, r, tail, r) else RoundedCornerShape(r, r, r, tail)
}

@Composable
private fun MessageRow(
    m: Msg, all: List<Msg>, playing: Int, modifier: Modifier, onActions: () -> Unit, onPlay: () -> Unit, onVote: (Int) -> Unit
) {
    val app = LocalApp.current
    val pal = LocalPal.current
    val me = m.from == "me"
    if (m.type == "sys") {
        Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { SysPill(m.text) }
        return
    }
    val maxW = (LocalConfiguration.current.screenWidthDp * 0.78f).dp
    val bub = app.S.s("bub")
    val shape = bubbleShape(me, app)
    val herColor = BubblePastels[posMod(m.id, 4)]
    val sticker = m.type == "stk" || m.type == "lbl" || m.type == "gif"
    val textColor = if (me) (if (bub == "Outline") pal.tx else pal.on) else Ink
    val mf = app.S.i("mf").toFloat()

    Column(modifier.fillMaxWidth(), horizontalAlignment = if (me) Alignment.End else Alignment.Start) {
        Box {
            Column(
                Modifier.widthIn(max = maxW).padding(bottom = if (m.reactions.isNotEmpty()) 10.dp else 0.dp)
            ) {
                if (sticker) {
                    Column(
                        Modifier.plainTap(onActions, onActions),
                        horizontalAlignment = if (me) Alignment.End else Alignment.Start
                    ) {
                        when (m.type) {
                            "stk" -> Txt(m.text, Modifier.padding(horizontal = 4.dp), size = 64f)
                            "lbl" -> Txt(m.text, Modifier.neu(RR(18), Neu.Soft, fill = BubblePastels[posMod(m.id, 4)]).padding(horizontal = 18.dp, vertical = 10.dp), size = 18f, color = Ink, family = Fredoka)
                            else -> Box(
                                Modifier.size(190.dp, 130.dp).neu(RR(20), Neu.Soft, brush = Brush.linearGradient(listOf(m.g1, m.g2))),
                                contentAlignment = Alignment.Center
                            ) {
                                GifEmoji(m.anim, m.emoji, 52f)
                                Txt(m.text, Modifier.align(Alignment.BottomStart).padding(10.dp).background(Color(0x66000000), RR(8)).padding(horizontal = 8.dp, vertical = 2.dp), size = 11.5f, color = Color.White)
                            }
                        }
                        Meta(m, pal.mu, Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                } else {
                    val fillMod = when {
                        !me -> Modifier.neu(shape, Neu.Soft, fill = herColor)
                        bub == "Outline" -> Modifier.border(2.dp, pal.ac, shape)
                        bub == "Gradient" -> Modifier.neu(shape, Neu.Soft, brush = pal.g)
                        else -> Modifier.neu(shape, Neu.Soft, fill = pal.ac)
                    }
                    Column(Modifier.plainTap(onActions, onActions).then(fillMod).padding(horizontal = 14.dp, vertical = 9.dp)) {
                        if (m.replyTo != 0) {
                            val o = all.firstOrNull { it.id == m.replyTo }
                            if (o != null) Column(
                                Modifier.padding(bottom = 6.dp).background(Color(0x14000000), RR(12)).padding(start = 10.dp, end = 12.dp, top = 5.dp, bottom = 5.dp)
                            ) {
                                Txt(if (o.from == "me") "You" else "Them", size = 12f, color = textColor, weight = FontWeight.ExtraBold)
                                Txt(snippet(o), size = 12.5f, color = textColor.copy(alpha = 0.8f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        when (m.type) {
                            "text" -> Txt(m.text, size = mf, color = textColor)
                            "img" -> {
                                Box(
                                    Modifier.size(210.dp, 150.dp).clip(RR(18)).background(Brush.linearGradient(listOf(m.g1, m.g2))),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Txt(m.emoji, size = 60f)
                                    if (m.uploading) Box(Modifier.fillMaxSize().background(Color(0x55000000)), Alignment.Center) {
                                        Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
                                            Canvas(Modifier.fillMaxSize()) {
                                                drawArc(Color(0x55FFFFFF), 0f, 360f, false, style = Stroke(6f * density))
                                                drawArc(Color.White, -90f, 360f * m.progress / 100f, false, style = Stroke(6f * density, cap = StrokeCap.Round))
                                            }
                                            Txt("${m.progress}%", size = 13f, color = Color.White, weight = FontWeight.ExtraBold)
                                        }
                                    }
                                }
                                if (m.text.isNotEmpty()) Txt(m.text, Modifier.padding(top = 6.dp), size = mf, color = textColor)
                            }
                            "voice" -> VoiceNote(m, playing == m.id, onPlay, textColor, me)
                            "loc" -> {
                                Box(
                                    Modifier.size(190.dp, 100.dp).clip(RR(14)).background(Brush.linearGradient(listOf(Color(0xFFBDE8CF), Color(0xFFA6D3F2)))),
                                    contentAlignment = Alignment.Center
                                ) { ZIcon("pin", size = 34.dp, tint = Red, filled = true) }
                                Txt("Live location", Modifier.padding(top = 6.dp), size = mf, color = textColor, weight = FontWeight.ExtraBold)
                                Txt("Near you · tap to open", size = 12f, color = textColor.copy(alpha = 0.7f))
                            }
                            "doc", "ct" -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(Modifier.size(44.dp).background(Color(0x22000000), RR(14)), contentAlignment = Alignment.Center) {
                                    ZIcon(if (m.type == "doc") "file" else "user", size = 24.dp, tint = textColor)
                                }
                                Column {
                                    Txt(m.text, size = mf, color = textColor, weight = FontWeight.ExtraBold)
                                    Txt(if (m.type == "doc") "2.4 MB · PDF" else "Contact card", size = 12f, color = textColor.copy(alpha = 0.7f))
                                    if (m.uploading) Row(Modifier.padding(top = 4.dp).width(130.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Box(Modifier.weight(1f).height(6.dp).background(Color(0x22000000), RoundedFull)) {
                                            Box(Modifier.fillMaxWidth(m.progress / 100f).fillMaxHeight().background(textColor, RoundedFull))
                                        }
                                        Txt(" ${m.progress}%", size = 11f, color = textColor)
                                    }
                                }
                            }
                            "poll" -> {
                                val n = m.options.sumOf { it.v }
                                Txt("📊 ${m.text}", size = mf, color = textColor, weight = FontWeight.ExtraBold)
                                Column(Modifier.padding(top = 6.dp).width(200.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    m.options.forEachIndexed { k, o ->
                                        Box(
                                            Modifier.fillMaxWidth().tap({ onVote(k) }, down = 0.97f).clip(RR(12)).background(Color(0x16000000))
                                                .then(if (m.my == k) Modifier.border(2.dp, textColor, RR(12)) else Modifier)
                                        ) {
                                            Box(Modifier.fillMaxWidth(if (n > 0) o.v.toFloat() / n else 0f).height(34.dp).background(Color(0x22000000)))
                                            Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Txt(o.t, Modifier.weight(1f), size = 13.5f, color = textColor)
                                                Txt(o.v.toString(), size = 12.5f, color = textColor, weight = FontWeight.ExtraBold)
                                            }
                                        }
                                    }
                                }
                                Txt("$n vote${if (n == 1) "" else "s"}", Modifier.padding(top = 4.dp), size = 12f, color = textColor.copy(alpha = 0.7f))
                            }
                            else -> {}
                        }
                        Meta(m, textColor.copy(alpha = 0.65f), Modifier.align(Alignment.End).padding(top = 3.dp), me)
                    }
                }
            }
            if (m.reactions.isNotEmpty()) {
                Row(
                    Modifier.align(if (me) Alignment.BottomEnd else Alignment.BottomStart).padding(horizontal = 10.dp).offset(y = 2.dp)
                        .neu(RoundedFull, Neu.Soft).padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Txt(m.reactions.distinct().joinToString(""), size = 14f)
                    if (m.reactions.size > 1) Txt(" ${m.reactions.size}", size = 12f, color = pal.mu)
                }
            }
        }
    }
}

@Composable
private fun Meta(m: Msg, color: Color, modifier: Modifier, showTicks: Boolean = m.from == "me") {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Txt(m.time, size = 11.2f, color = color)
        if (showTicks && m.from == "me") {
            Spacer(Modifier.width(4.dp))
            if (m.status == 0) BounceDots(color, 3.dp, 2.dp)
            else Txt(if (m.status > 1) "✓✓" else "✓", size = 11.5f, color = if (m.status == 3) Blue else color, weight = FontWeight.ExtraBold)
        }
    }
}

@Composable
private fun VoiceNote(m: Msg, playing: Boolean, onPlay: () -> Unit, color: Color, me: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(38.dp).tap(onPlay).background(Color(0x22000000), CircleShape), contentAlignment = Alignment.Center) {
            ZIcon(if (playing) "pause" else "play", size = 18.dp, tint = color, sw = 2.6f)
        }
        VoiceWaveform(m.id, color, playing)
        Txt("0:${m.dur.toString().padStart(2, '0')}", size = 12.5f, color = color)
    }
}

@Composable
private fun VoiceWaveform(id: Int, color: Color, playing: Boolean) {
    val phase = if (playing) {
        rememberInfiniteTransition(label = "vn").animateFloat(
            0f, 6.2832f,
            infiniteRepeatable(tween(900, easing = LinearEasing)),
            label = "ph"
        )
    } else {
        null
    }
    Canvas(Modifier.size(width = 108.dp, height = 26.dp)) {
        val barWidth = 3.dp.toPx()
        val spacing = 5.dp.toPx()
        val corner = 2.dp.toPx()
        val phaseValue = phase?.value ?: 0f
        val tint = color.copy(alpha = if (playing) 0.95f else 0.6f)
        for (j in 0 until 22) {
            val baseHeight = (6 + (j * 7 + id * 5) % 18) * density
            val scale = if (playing) 0.55f + 0.45f * (Math.sin((phaseValue + j * 0.5f).toDouble()).toFloat() + 1f) / 2f else 1f
            val height = baseHeight * scale
            drawRoundRect(
                color = tint,
                topLeft = Offset(j * spacing, (size.height - height) / 2f),
                size = Size(barWidth, height),
                cornerRadius = CornerRadius(corner)
            )
        }
    }
}

@Composable
private fun EmojiPanel(
    tab: Int, onTab: (Int) -> Unit, cats: MutableList<Int>, gq: String, onGq: (String) -> Unit, recents: List<String>,
    onEmoji: (String) -> Unit, onSticker: (String, Boolean) -> Unit, onGif: (GifItem) -> Unit
) {
    val pal = LocalPal.current
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp).neu(RR(26), fill = pal.cd).padding(10.dp)) {
        Segmented(listOf("Emoji", "Stickers", "GIF"), tab, onTab, icons = listOf("smile", "label", "image"))
        Spacer(Modifier.height(8.dp))
        if (tab == 2) {
            Row(Modifier.fillMaxWidth().neu(RR(18), Neu.Inset).padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                ZIcon("search", size = 16.dp, tint = pal.mu); Spacer(Modifier.width(8.dp))
                CInput(gq, onGq, Modifier.weight(1f), placeholder = "Search GIFs…", size = 14f)
            }
        } else {
            val list = if (tab == 0) EmojiCats.map { it.first } else StickerCats.map { it.first }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                list.forEachIndexed { j, c ->
                    val on = cats[tab] == j
                    Box(Modifier.tap({ cats[tab] = j }).neu(RoundedFull, if (on) Neu.Inset else Neu.Flat, fill = if (on) pal.c2 else pal.cd).padding(horizontal = 12.dp, vertical = 6.dp)) {
                        Txt(c, size = 15f)
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().height(200.dp)) {
            when (tab) {
                0 -> {
                    val emojiList = if (cats[0] == 0) recents else EmojiCats[cats[0]].second
                    LazyVerticalGrid(GridCells.Adaptive(44.dp), Modifier.fillMaxSize()) {
                        items(emojiList) { e -> Box(Modifier.size(44.dp).plainTap({ onEmoji(e) }), contentAlignment = Alignment.Center) { Txt(e, size = 26f) } }
                    }
                }
                1 -> {
                    val word = cats[1] == 3
                    val stickers = StickerCats[cats[1]].second
                    LazyVerticalGrid(GridCells.Fixed(if (word) 2 else 4), Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(stickers.size) { j ->
                            val s = stickers[j]
                            if (word) Txt(s, Modifier.fillMaxWidth().tap({ onSticker(s, true) }).neu(RR(16), Neu.Soft, fill = BubblePastels[j % 4]).padding(vertical = 12.dp), size = 15f, color = Ink, family = Fredoka, align = TextAlign.Center)
                            else Box(Modifier.fillMaxWidth().aspectRatio(1f).tap({ onSticker(s, false) }), contentAlignment = Alignment.Center) { Txt(s, size = 40f) }
                        }
                    }
                }
                else -> {
                    val l = Gifs.filter { it.name.lowercase().contains(gq.lowercase()) }
                    if (l.isEmpty()) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Txt("No GIFs found 🫠", color = pal.mu) }
                    else LazyVerticalGrid(GridCells.Fixed(2), Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(l) { g ->
                            Box(
                                Modifier.fillMaxWidth().height(96.dp).tap({ onGif(g) }, down = 0.94f).neu(RR(18), Neu.Soft, brush = Brush.linearGradient(listOf(g.a, g.b))),
                                contentAlignment = Alignment.Center
                            ) {
                                GifEmoji(g.anim, g.emoji, 36f)
                                Txt(g.name, Modifier.align(Alignment.BottomStart).padding(8.dp).background(Color(0x66000000), RR(7)).padding(horizontal = 7.dp, vertical = 1.dp), size = 11f, color = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }
}

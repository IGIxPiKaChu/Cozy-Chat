@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.cozychat

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// ---------- Flat palette (the Settings page of the HTML uses its own dark/amoled/light look) ----------
class SPal(val dark: Boolean, val bg: Color, val cd: Color, val c2: Color, val tx: Color, val mu: Color, val ln: Color, val ac: Color, val on: Color)

fun makeSPal(mode: String, ac: Color, hc: Boolean): SPal {
    val lum = ac.red * 255 * 0.3f + ac.green * 255 * 0.6f + ac.blue * 255 * 0.1f
    val on = if (lum > 140f) Color(0xFF111111) else Color.White
    val sp = when (mode) {
        "light" -> SPal(false, Color(0xFFF2F2F7), Color.White, Color(0xFFEBEBF2), Color(0xFF15151B), Color(0xFF6C6C7B), Color(0x14000000), ac, on)
        "amoled" -> SPal(true, Color.Black, Color(0xFF0D0D11), Color(0xFF1A1A21), Color(0xFFF5F5F7), Color(0xFF9A9AA8), Color(0x14FFFFFF), ac, on)
        else -> SPal(true, Color(0xFF0B0B10), Color(0xFF17171F), Color(0xFF23232E), Color(0xFFF5F5F7), Color(0xFF9A9AA8), Color(0x14FFFFFF), ac, on)
    }
    return if (hc) SPal(sp.dark, sp.bg, sp.cd, sp.c2, sp.tx, sp.tx, Color(0x88888888), ac, on) else sp
}

val LocalSP = staticCompositionLocalOf { makeSPal("dark", Color(0xFFFFB400), false) }
private val Rd = Color(0xFFFF5A5F)
private val Gn = Color(0xFF2ECC71)

@Composable
private fun T(
    text: String, modifier: Modifier = Modifier, size: Float = 15f, color: Color = LocalSP.current.tx,
    weight: FontWeight = FontWeight.Normal, maxLines: Int = Int.MAX_VALUE, align: TextAlign? = null
) = Txt(text, modifier, size, weight, color, FontFamily.Default, maxLines, TextOverflow.Ellipsis, align)

// ---------- Settings schema (ported from the P/H tables of the HTML) ----------
sealed class SI
class SToggle(val k: String, val label: String, val sub: String = "") : SI()
class SSelect(val k: String, val label: String, val opts: List<String>) : SI()
class SEdit(val k: String, val label: String) : SI()
class SLink(val page: String, val label: String, val value: String = "", val sub: String = "") : SI()
class SAction(val msg: String, val label: String) : SI()
class SDanger(val msg: String, val label: String) : SI()
class SRange(val k: String, val label: String, val min: Int, val max: Int, val step: Int) : SI()
class SMulti(val k: String, val label: String) : SI()
class SChips(val k: String, val label: String, val hint: String) : SI()
class SCustom(val name: String) : SI()
class SSection(val title: String, val items: List<SI>)
class SPage(val title: String, val icon: String, val sections: List<SSection>)

private val W3 = listOf("Everyone", "My contacts", "Nobody")
private val TONES = listOf("Chime", "Pop", "Bubble", "Ping", "Silent")
private val LANGS = listOf("English", "हिन्दी", "Español", "Français", "Deutsch", "العربية", "日本語", "Português")
private val ParentOf = mapOf("navbar" to "look", "popups" to "look")

private fun sec(t: String, vararg i: SI) = SSection(t, i.toList())

private val Pages: Map<String, SPage> = linkedMapOf(
    "account" to SPage("Profile & account", "👤", listOf(
        sec("Profile", SEdit("email", "✉️ Email"), SEdit("user", "🏷️ Username"), SEdit("about", "💭 About"),
            SSelect("status", "🟢 Account status", listOf("Active", "Away", "Do not disturb")),
            SAction("Verification link sent to your email", "🔁 Change number or email")),
        sec("Linked devices", SCustom("dev")),
        sec("Your data", SAction("Request sent · your data will be ready in about 3 days", "📦 Request data download")),
        sec("Danger zone", SDanger("Account deletion scheduled", "🗑️ Delete account"))
    )),
    "privacy" to SPage("Privacy", "🔒", listOf(
        sec("Review", SLink("checkup", "🩺 Privacy checkup", "Review")),
        sec("Who can see my…", SSelect("pPhoto", "📷 Profile photo", W3), SSelect("pAbout", "💭 About", W3), SSelect("pSeen", "👁️ Last seen & online", W3),
            SSelect("pPhone", "📞 Phone number", W3), SSelect("pStatus", "🔵 Status audience", listOf("Everyone", "Contacts", "Close friends"))),
        sec("Who can…", SSelect("pGroup", "👥 Add me to groups", W3), SSelect("pMsg", "💬 Message me", W3.take(2)), SSelect("pCall", "☎️ Call me", W3), SSelect("pFind", "🔎 Find me", W3)),
        sec("Messages", SToggle("fwd", "↪️ Forward messages", "Let others forward what you send"),
            SSelect("timer", "⏱️ Default message timer", listOf("Off", "24 hours", "7 days", "90 days")),
            SToggle("rr", "✔️ Read receipts"), SToggle("typ", "⌨️ Typing indicator"), SToggle("act", "🟢 Show activity status")),
        sec("Calls & links", SToggle("silence", "🔕 Silence calls from unknown"), SToggle("ip", "🛰️ Protect IP address", "Relay calls through our servers"), SToggle("nolp", "🔗 Disable link preview"))
    )),
    "checkup" to SPage("Privacy checkup", "🩺", listOf(sec("Your score", SCustom("chk")))),
    "security" to SPage("Security", "🛡️", listOf(
        sec("Locks", SToggle("alock", "🔐 App lock", "Ask to unlock when opening"), SToggle("clock", "🙈 Chat lock", "Hide locked chats in a secret folder"),
            SToggle("bio", "👆 Unlock with biometrics"), SSelect("lockAfter", "⏳ Auto-lock after", listOf("Immediately", "1 minute", "5 minutes", "30 minutes"))),
        sec("Protection", SToggle("twofa", "2️⃣ Two-step verification", "Extra PIN on new devices"), SToggle("salert", "🚨 Security alerts", "Tell me about new logins"),
            SToggle("bunk", "⛔ Block unknown senders"), SToggle("nosc", "📵 Block screenshots")),
        sec("Encryption", SLink("", "🔑 End-to-end encryption", "Always on"))
    )),
    "blocked" to SPage("Blocked contacts", "🚫", listOf(sec("People", SCustom("blk")))),
    "chats" to SPage("Chats", "💬", listOf(
        sec("Messaging", SToggle("prev", "🔍 Show message preview", "In the chat list"), SToggle("enter", "↩️ Enter key sends"),
            SToggle("sg", "🖼️ Save to gallery", "Keep received media on your phone"), SToggle("keepArch", "🗄️ Keep archived chats archived")),
        sec("Organize", SChips("folders", "📁 Chat folders", "New folder"), SLink("", "🗂️ Archived chats", "@archived"), SLink("", "⭐ Saved messages", "48 saved")),
        sec("Hidden messages", SChips("hidw", "🙊 Hide messages with these words", "Add a word"))
    )),
    "notify" to SPage("Notifications", "🔔", listOf(
        sec("Alerts", SToggle("na", "💬 Messages"), SToggle("ga", "👥 Groups"), SToggle("ra", "😀 Reactions"), SToggle("fa", "🤝 Friend requests"), SToggle("gi", "📨 Group invites"), SToggle("banner", "🪧 In-app banners")),
        sec("Sounds", SSelect("tone", "🎵 Default tone", TONES), SSelect("ring", "📞 Call ringtone", listOf("Classic", "Digital", "Marimba", "Pulse")), SSelect("vib", "📳 Vibrate", listOf("Off", "Short", "Long"))),
        sec("Quiet mode", SToggle("quiet", "🌙 Quiet mode", "Mute alerts on a schedule"), SCustom("qt")),
        sec("More", SLink("", "⭐ Notification exceptions", "3 contacts"), SLink("", "🔇 Muted notifications", "@muted"))
    )),
    "look" to SPage("Appearance", "🎨", listOf(
        sec("Live preview", SCustom("prev")),
        sec("Theme", SCustom("theme"), SCustom("accent")),
        sec("Chat bubbles", SCustom("bub"), SRange("rad", "⬜ Message corners", 0, 26, 1), SRange("mf", "🔤 Message text size", 12, 22, 1), SCustom("wall"), SCustom("ti")),
        sec("App", SRange("fz", "🔠 App text size", 85, 125, 5), SCustom("logo"), SLink("navbar", "🧭 Navigation bar", "@nst")),
        sec("Pop-ups", SLink("popups", "🪟 Pop-up messages", "@pop"))
    )),
    "navbar" to SPage("Navigation bar", "🧭", listOf(
        sec("Live preview", SCustom("nprev")),
        sec("Style", SCustom("nst")),
        sec("Options", SToggle("nlab", "🏷️ Show labels", "Under each icon"), SToggle("nhide", "🙈 Hide on scroll down", "Slides away while you scroll"))
    )),
    "popups" to SPage("Pop-up messages", "🪟", listOf(
        sec("Live preview", SCustom("pprev")),
        sec("Style", SCustom("pst")),
        sec("Options", SCustom("ptry"), SSelect("pdur", "⏲️ Pop-up duration", listOf("1.5 s", "3 s", "5 s", "Until tapped")))
    )),
    "access" to SPage("Accessibility", "♿", listOf(
        sec("Vision", SToggle("hc", "🌓 High contrast", "Stronger borders and text"), SToggle("rm", "🌀 Reduce motion & blur", "Calmer animations"), SToggle("rt", "👓 Reduce transparency")),
        sec("Touch", SToggle("hap", "📳 Haptic feedback", "Tiny vibration on taps"))
    )),
    "data" to SPage("Data & storage", "📶", listOf(
        sec("Storage", SCustom("store")),
        sec("Saving data", SToggle("saver", "🐢 Data saver", "Lower media quality"), SToggle("psm", "🔋 Power saving mode"), SToggle("lowcall", "📞 Use less data for calls")),
        sec("Auto-download media", SMulti("dlMob", "📶 On mobile data"), SMulti("dlWifi", "🛜 On Wi-Fi"), SMulti("dlRoam", "✈️ On roaming"),
            SSelect("autoplay", "▶️ Auto-play video", listOf("Always", "Wi-Fi only", "Never"))),
        sec("Network usage", SCustom("net")),
        sec("Chat data", SAction("Export started · check your downloads", "📤 Export chat"),
            SSelect("autodel", "🧹 Auto-delete after", listOf("Off", "7 days", "30 days", "90 days")), SDanger("All chats cleared", "🗑️ Clear all chats"))
    )),
    "activity" to SPage("Your activity", "⏳", listOf(
        sec("This week", SCustom("week")),
        sec("Limits", SRange("limit", "⏱️ Daily limit", 0, 240, 15), SToggle("quiet", "🌙 Quiet mode", "Mute alerts on your schedule"))
    )),
    "backup" to SPage("Backup", "☁️", listOf(
        sec("Chat backup", SCustom("bk"), SSelect("bfreq", "🗓️ Auto backup", listOf("Off", "Daily", "Weekly", "Monthly")), SToggle("bvid", "🎞️ Include videos"), SToggle("bwifi", "🛜 Wi-Fi only")),
        sec("Key backup", SToggle("keyb", "🗝️ Back up encryption key", "Restore chats on a new phone"), SAction("Passphrase editor opens here", "🔤 Set passphrase"))
    )),
    "help" to SPage("Help & about", "❓", listOf(
        sec("App update", SCustom("upd")),
        sec("Support", SLink("", "🙋 Help center"), SLink("", "✉️ Contact us")),
        sec("About", SCustom("about"), SLink("", "📜 Privacy policy"), SLink("", "📃 Terms of service")),
        sec("", SDanger("Logged out (demo)", "↪️ Log out"))
    ))
)

private class HomeGroup(val title: String, val rows: List<Any>)
private val Home = listOf(
    HomeGroup("Account", listOf("account", "privacy", "security", "blocked")),
    HomeGroup("Chat", listOf("chats", "notify")),
    HomeGroup("App", listOf("look", "access", SSelect("lang", "🌐 Language", LANGS), "data", "activity")),
    HomeGroup("Backup", listOf("backup")),
    HomeGroup("Others", listOf("help"))
)
private val Hints = mapOf(
    "account" to "Email, devices, your data", "privacy" to "Who sees what", "security" to "Locks, 2-step, encryption", "blocked" to "People you blocked",
    "chats" to "Folders, hidden words", "notify" to "Sounds, quiet mode", "look" to "Theme, bubbles, wallpaper", "access" to "Contrast, motion, haptics",
    "data" to "Storage, auto-download", "activity" to "Screen time for messages", "backup" to "Chats & encryption key", "help" to "Support & about"
)

private class Ck(val label: String, val ok: (SettingsStore) -> Boolean, val fix: Map<String, Any>)
private val Checks = listOf(
    Ck("2️⃣ Two-step verification", { it.b("twofa") }, mapOf("twofa" to true)),
    Ck("🔐 App lock", { it.b("alock") }, mapOf("alock" to true)),
    Ck("👆 Biometric unlock", { it.b("bio") }, mapOf("bio" to true)),
    Ck("🚨 Security alerts", { it.b("salert") }, mapOf("salert" to true)),
    Ck("⛔ Block unknown senders", { it.b("bunk") }, mapOf("bunk" to true)),
    Ck("🛰️ Protect IP address", { it.b("ip") }, mapOf("ip" to true)),
    Ck("👁️ Last seen not public", { it.s("pSeen") != "Everyone" }, mapOf("pSeen" to "My contacts")),
    Ck("📷 Photo not public", { it.s("pPhoto") != "Everyone" }, mapOf("pPhoto" to "My contacts"))
)

private fun score(s: SettingsStore) = Math.round(Checks.count { it.ok(s) } * 100f / Checks.size)

private fun fmtVal(k: String, v: Int) = if (k == "limit" && v == 0) "Off" else v.toString() + when (k) { "rad", "mf" -> "px"; "fz" -> "%"; "limit" -> " min"; else -> "" }

// ---------- Wallpaper (shared with the chat screen) ----------
val Wallpapers = listOf("Cozy", "Plain", "Aurora", "Dusk", "Mint", "Dots")

@Composable
fun Wallpaper(kind: String, bg: Color, mu: Color, modifier: Modifier = Modifier) {
    Box(
        modifier.background(bg).drawBehind {
            val w = size.width; val h = size.height
            when (kind) {
                "Aurora" -> {
                    drawRect(Brush.radialGradient(listOf(Color(0x553B82F6), Color.Transparent), Offset(w * 0.2f, h * 0.1f), maxOf(w, h) * 0.55f))
                    drawRect(Brush.radialGradient(listOf(Color(0x55A855F7), Color.Transparent), Offset(w * 0.8f, h * 0.85f), maxOf(w, h) * 0.55f))
                }
                "Dusk" -> drawRect(Brush.linearGradient(listOf(Color(0x44FF7A59), Color(0x446A4CFF)), Offset(w * 0.3f, 0f), Offset(w * 0.7f, h)))
                "Mint" -> drawRect(Brush.linearGradient(listOf(Color(0x5519C3A6), Color(0x224D8DFF)), Offset(w * 0.3f, 0f), Offset(w * 0.7f, h)))
                "Dots" -> {
                    val step = 16f * density
                    var y = step / 2
                    while (y < h) { var x = step / 2; while (x < w) { drawCircle(mu.copy(alpha = 0.5f), 1.2f * density, Offset(x, y)); x += step }; y += step }
                }
                else -> {}
            }
        }
    )
}

// ---------- Flat building blocks ----------
@Composable
private fun SecLabel(text: String, idx: Int) {
    val sp = LocalSP.current
    Row(Modifier.padding(start = 18.dp, end = 18.dp, top = 20.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(Pastels[Math.floorMod(idx, 6)], CircleShape))
        Spacer(Modifier.width(8.dp))
        T(text.uppercase(), size = 11.5f, color = sp.mu, weight = FontWeight.Bold)
    }
}

@Composable
private fun FlatGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val sp = LocalSP.current
    Column(
        modifier.padding(horizontal = 16.dp).fillMaxWidth().background(sp.cd, RR(20)).border(1.dp, sp.ln, RR(20)).clip(RR(20)),
        content = content
    )
}

@Composable
private fun Pad(label: String? = null, content: @Composable ColumnScope.() -> Unit) {
    val sp = LocalSP.current
    Column(Modifier.fillMaxWidth().padding(14.dp)) {
        if (label != null) T(label, Modifier.padding(bottom = 8.dp), size = 12.8f, color = sp.mu)
        content()
    }
}

@Composable
private fun Divider0() { Box(Modifier.fillMaxWidth().height(1.dp).background(LocalSP.current.ln)) }

@Composable
private fun IconTile(label: String) {
    val (lead, _) = splitLead(label)
    val hue = if (lead.isEmpty()) 40f else ((lead.codePointAt(0) * 47) % 360).toFloat()
    Box(Modifier.size(36.dp).background(Color.hsl(hue, 0.9f, 0.82f), RR(11)), contentAlignment = Alignment.Center) {
        if (lead.isNotEmpty()) EmojiIcon(lead, 20.dp, Ink)
    }
}

@Composable
private fun Row0(first: Boolean, onClick: (() -> Unit)?, content: @Composable RowScope.() -> Unit) {
    val sp = LocalSP.current
    Column {
        if (!first) Divider0()
        Row(
            Modifier.fillMaxWidth().heightIn(min = 54.dp).then(if (onClick != null) Modifier.plainTap(onClick) else Modifier).padding(horizontal = 14.dp, vertical = 11.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically, content = content
        )
    }
}

@Composable
private fun Lb(label: String, sub: String = "", color: Color = LocalSP.current.tx, modifier: Modifier = Modifier) {
    val sp = LocalSP.current
    Column(modifier) {
        T(splitLead(label).second, color = color)
        if (sub.isNotEmpty()) T(sub, size = 12.5f, color = sp.mu)
    }
}

@Composable
private fun FlatSwitch(on: Boolean) {
    val sp = LocalSP.current
    val x by animateDpAsState(if (on) 23.dp else 3.dp, tween(200), label = "fsw")
    Box(Modifier.size(48.dp, 28.dp).background(if (on) sp.ac else sp.c2, RoundedFull)) {
        Box(Modifier.offset(x, 3.dp).size(22.dp).background(Color.White, CircleShape))
    }
}

@Composable
private fun FlatSlider(value: Int, min: Int, max: Int, step: Int, onChange: (Int) -> Unit) {
    val sp = LocalSP.current
    var w by remember { mutableStateOf(1f) }
    fun at(x: Float) {
        val f = (x / w).coerceIn(0f, 1f)
        val raw = min + f * (max - min)
        onChange((Math.round(raw / step) * step).coerceIn(min, max))
    }
    val frac = if (max == min) 0f else (value - min).toFloat() / (max - min)
    Box(
        Modifier.fillMaxWidth().height(32.dp).onSizeChanged { w = it.width.toFloat() }
            .pointerInput(Unit) { detectTapGestures { at(it.x) } }
            .pointerInput(Unit) { detectHorizontalDragGestures { change, _ -> at(change.position.x) } },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(Modifier.fillMaxWidth().height(5.dp).background(sp.c2, RoundedFull))
        Box(Modifier.fillMaxWidth(frac).height(5.dp).background(sp.ac, RoundedFull))
        Box(Modifier.offset { IntOffset((frac * (w - 20.dp.toPx())).toInt(), 0) }.size(20.dp).background(sp.ac, CircleShape).border(3.dp, sp.cd, CircleShape))
    }
}

@Composable
private fun Ring(pct: Int, size: Dp, text: String, textSize: Float, thick: Dp) {
    val sp = LocalSP.current
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val t = thick.toPx()
            drawArc(sp.c2, 0f, 360f, false, Offset(t / 2, t / 2), Size(this.size.width - t, this.size.height - t), style = Stroke(t))
            drawArc(sp.ac, -90f, 360f * pct / 100f, false, Offset(t / 2, t / 2), Size(this.size.width - t, this.size.height - t), style = Stroke(t))
        }
        T(text, size = textSize, weight = FontWeight.Bold)
    }
}

@Composable
private fun Tiles(content: @Composable FlowRowScope.() -> Unit) {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

@Composable
private fun FlowRowScope.Tile(selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val sp = LocalSP.current
    Column(
        modifier.weight(1f).defaultMinSize(minWidth = 68.dp, minHeight = 64.dp).tap(onClick, down = 0.95f)
            .then(if (selected) Modifier.border(2.dp, sp.ac, RR(15)) else Modifier)
            .background(sp.c2, RR(14)).border(1.dp, sp.ln, RR(14)).padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically), content = content
    )
}

// ---------- Preview bubbles ----------
@Composable
private fun PreviewBubble(me: Boolean, bub: String, rad: Int, fs: Float, content: @Composable () -> Unit) {
    val sp = LocalSP.current
    val r = rad.dp
    val shape = when {
        bub == "Tail" && me -> RoundedCornerShape(r, r, 4.dp, r)
        bub == "Tail" -> RoundedCornerShape(r, r, r, 4.dp)
        else -> RoundedCornerShape(r)
    }
    val grad = Brush.linearGradient(listOf(sp.ac, lerp(sp.ac, Color(0xFFFF0066), 0.55f)))
    val m: Modifier = if (!me) Modifier.background(sp.c2, shape)
    else when (bub) {
        "Outline" -> Modifier.border(2.dp, sp.ac, shape)
        "Gradient" -> Modifier.background(grad, shape)
        else -> Modifier.background(sp.ac, shape)
    }
    Box(m.padding(horizontal = 12.dp, vertical = 8.dp)) { content() }
}

@Composable
private fun LivePreview(app: AppState) {
    val sp = LocalSP.current
    val S = app.S
    val bub = S.s("bub"); val rad = S.i("rad"); val fs = S.i("mf").toFloat()
    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).clip(RR(18)).border(1.dp, sp.ln, RR(18))) {
        Wallpaper(S.s("wall"), sp.bg, sp.mu, Modifier.matchParentSize())
        Column(Modifier.fillMaxWidth().heightIn(min = 150.dp).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                PreviewBubble(false, bub, rad, fs) { T("Hey! Seen the new settings? 👀", size = fs) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                PreviewBubble(true, bub, rad, fs) {
                    T("Yes, so clean ✨", size = fs, color = if (bub == "Outline") sp.tx else sp.on)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                PreviewBubble(false, bub, rad, fs) { TypingIndicator(S.s("ti"), sp.tx) }
            }
        }
    }
}

@Composable
private fun PhoneMock(content: @Composable BoxScope.() -> Unit) {
    val sp = LocalSP.current
    val sh = shimmerBrush()
    Box(Modifier.fillMaxWidth().height(250.dp).padding(horizontal = 0.dp).clip(RR(22)).border(1.dp, sp.ln, RR(22)).background(sp.bg)) {
        Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.fillMaxWidth(0.45f).height(12.dp).background(sp.c2, RR(6)))
            repeat(3) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(36.dp).background(sp.c2, CircleShape))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.fillMaxWidth().height(10.dp).background(sp.c2, RR(5)))
                        Box(Modifier.fillMaxWidth(0.55f).height(10.dp).background(sp.c2, RR(5)))
                    }
                }
            }
        }
        content()
    }
}

// ---------- The screen ----------
@Composable
fun SettingsScreen() {
    val app = LocalApp.current
    val sp = LocalSP.current
    val S = app.S
    val page = app.settingsStack.lastOrNull() ?: ""
    var sheetContent by remember { mutableStateOf<(@Composable (() -> Unit) -> Unit)?>(null) }
    var shownSheet by remember { mutableStateOf<(@Composable (() -> Unit) -> Unit)?>(null) }
    if (sheetContent != null) shownSheet = sheetContent
    fun openSheet(c: @Composable (() -> Unit) -> Unit) { sheetContent = c }
    fun closeSheet() { sheetContent = null }

    BackHandler(enabled = sheetContent != null) { closeSheet() }

    fun go(p: String) { app.settingsStack.clear(); if (p.isNotEmpty()) app.settingsStack.add(p) }

    fun selectSheet(k: String, title: String, opts: List<String>) {
        openSheet { close ->
            val cur = if (k == "status") when (app.me.presence) { "away" -> "Away"; "dnd" -> "Do not disturb"; else -> "Active" } else S.s(k)
            T(title, Modifier.padding(bottom = 10.dp), size = 18f, weight = FontWeight.Bold)
            opts.forEachIndexed { j, o ->
                Row0(j == 0, {
                    if (k == "status") app.setPresence(when (o) { "Away" -> "away"; "Do not disturb" -> "dnd"; else -> "online" }) else S[k] = o
                    if (k == "tone" || k == "ring") app.beep(j)
                    close()
                    if (k == "pdur") app.toast("Alex", "Hey! Are you free tonight? 👀", "💬")
                }) {
                    T(o, Modifier.weight(1f))
                    Box(Modifier.size(22.dp).border(if (cur == o) 7.dp else 2.dp, if (cur == o) sp.ac else sp.mu, CircleShape))
                }
            }
        }
    }

    fun editSheet(k: String, title: String) {
        openSheet { close ->
            var v by remember { mutableStateOf(when (k) { "email" -> app.me.email; "user" -> "@" + app.me.username; "about" -> app.me.about; else -> S.s(k) }) }
            T(title, Modifier.padding(bottom = 10.dp), size = 18f, weight = FontWeight.Bold)
            Box(Modifier.fillMaxWidth().background(sp.c2, RR(13)).border(1.dp, sp.ln, RR(13)).padding(horizontal = 13.dp, vertical = 12.dp)) {
                CInput(v, { v = it }, Modifier.fillMaxWidth(), textColor = sp.tx)
            }
            Spacer(Modifier.height(10.dp))
            FlatBtn("Save", false) {
                val t = v.trim()
                if (t.isNotEmpty()) when (k) {
                    "email" -> app.saveMe(app.me.copy(email = t))
                    "user" -> app.saveMe(app.me.copy(username = t.removePrefix("@").lowercase().filter { it.isLetterOrDigit() || it == '.' || it == '_' }.ifEmpty { app.me.username }))
                    "about" -> app.saveMe(app.me.copy(about = t))
                    else -> S[k] = t
                }
                close()
            }
        }
    }

    fun dangerSheet(label: String, msg: String) {
        openSheet { close ->
            T(splitLead(label).second + "?", Modifier.padding(bottom = 10.dp), size = 18f, weight = FontWeight.Bold)
            T("This can’t be undone.", color = sp.mu)
            Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f)) { FlatBtn("Cancel", false, secondary = true) { close() } }
                Box(Modifier.weight(1f)) {
                    FlatBtn("Confirm", true) {
                        close(); app.toast(msg, "", "✅")
                        if (msg.startsWith("Logged out")) app.scope.launch { delay(700); app.logout() }
                    }
                }
            }
        }
    }

    Box(Modifier.fillMaxSize().background(sp.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            // header
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(38.dp).tap({ app.settingsBack() }).background(sp.cd, RR(12)).border(1.dp, sp.ln, RR(12)), contentAlignment = Alignment.Center) {
                    ZIcon("back", size = 22.dp, tint = sp.tx)
                }
                if (page.isEmpty()) {
                    Box(Modifier.size(40.dp).background(sp.ac, RR(13)), contentAlignment = Alignment.Center) {
                        val lg = S.s("logo")
                        if (lg == "💬") ZIcon("chat", size = 22.dp, tint = sp.on) else Txt(lg, size = 20f)
                    }
                }
                T(if (page.isEmpty()) "Settings" else Pages[page]?.title ?: "", size = 24f, weight = FontWeight.Bold)
            }
            AnimatedContent(
                targetState = page,
                transitionSpec = {
                    (slideInHorizontally(tween(250)) { w -> w / 10 } + fadeIn(tween(250))) togetherWith fadeOut(tween(120))
                },
                label = "spage", modifier = Modifier.weight(1f)
            ) { p ->
                if (p.isEmpty()) HomePage(app, { go(it) }, { k, t, o -> selectSheet(k, t, o) })
                else PageBody(
                    app, p, { go(it) }, { k, t, o -> selectSheet(k, t, o) }, { k, t -> editSheet(k, t) },
                    { l, m -> dangerSheet(l, m) }
                )
            }
        }

        // flat bottom sheet
        AnimatedVisibility(visible = sheetContent != null, enter = fadeIn(tween(200)), exit = fadeOut(tween(160))) {
            Box(Modifier.fillMaxSize().background(Color(0x88000000)).plainTap({ closeSheet() }))
        }
        AnimatedVisibility(
            visible = sheetContent != null, modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(tween(260)) { it }, exit = slideOutVertically(tween(200)) { it }
        ) {
            val c = shownSheet
            if (c != null) {
                Column(
                    Modifier.widthIn(max = 560.dp).fillMaxWidth().heightIn(max = 560.dp).plainTap({})
                        .background(sp.cd, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                        .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                        .verticalScroll(rememberScrollState()).navigationBarsPadding().imePadding().padding(18.dp)
                ) { c { closeSheet() } }
            }
        }
    }
}

@Composable
private fun FlatBtn(text: String, danger: Boolean, secondary: Boolean = false, onClick: () -> Unit) {
    val sp = LocalSP.current
    Box(
        Modifier.fillMaxWidth().padding(top = 10.dp).tap(onClick)
            .background(if (danger) Rd else if (secondary) sp.c2 else sp.ac, RR(14)).padding(horizontal = 18.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) { T(text, weight = FontWeight.Bold, color = if (danger) Color.White else if (secondary) sp.tx else sp.on) }
}

@Composable
private fun HomePage(app: AppState, go: (String) -> Unit, select: (String, String, List<String>) -> Unit) {
    val sp = LocalSP.current
    val S = app.S
    var q by remember { mutableStateOf("") }
    val pct = score(S)
    val ql = q.trim().lowercase()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 60.dp)) {
        item {
            Row(
                Modifier.padding(horizontal = 16.dp).padding(top = 6.dp).fillMaxWidth().tap({ app.settingsOpen = false; app.tab = 3 }, down = 0.98f)
                    .background(Brush.linearGradient(listOf(lerp(sp.cd, sp.ac, 0.3f), sp.cd)), RR(20)).border(1.dp, sp.ln, RR(20)).padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(52.dp).background(sp.ac, CircleShape), contentAlignment = Alignment.Center) {
                    T(app.me.username.take(1).uppercase().ifEmpty { "U" }, size = 22f, color = sp.on, weight = FontWeight.ExtraBold)
                }
                Column(Modifier.weight(1f)) {
                    T("@" + app.me.username, weight = FontWeight.Bold, maxLines = 1)
                    T(app.me.about, size = 12.5f, color = sp.mu, maxLines = 1)
                }
                T("›", size = 20f, color = sp.mu)
            }
            Row(
                Modifier.padding(horizontal = 16.dp).padding(top = 12.dp).fillMaxWidth().tap({ go("checkup") }, down = 0.98f)
                    .background(sp.cd, RR(20)).border(1.dp, sp.ln, RR(20)).padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically
            ) {
                Ring(pct, 54.dp, "$pct%", 12.8f, 6.dp)
                Column(Modifier.weight(1f)) {
                    T("Privacy checkup", weight = FontWeight.Bold)
                    T(if (pct == 100) "All good" else "Tap to strengthen your account", size = 12.5f, color = sp.mu)
                }
                T("›", size = 20f, color = sp.mu)
            }
            Box(Modifier.padding(horizontal = 16.dp).padding(top = 14.dp).fillMaxWidth().background(sp.c2, RR(13)).border(1.dp, sp.ln, RR(13)).padding(horizontal = 13.dp, vertical = 11.dp)) {
                CInput(q, { q = it }, Modifier.fillMaxWidth(), placeholder = "Search settings", textColor = sp.tx)
            }
        }
        if (ql.isNotEmpty()) {
            val hits = ArrayList<Triple<String, String, String>>()
            for ((pk, pg) in Pages) for (s in pg.sections) for (i in s.items) {
                val label = when (i) {
                    is SToggle -> i.label; is SSelect -> i.label; is SEdit -> i.label; is SLink -> i.label; is SAction -> i.label
                    is SDanger -> i.label; is SRange -> i.label; is SMulti -> i.label; is SChips -> i.label; else -> null
                }
                if (label != null && splitLead(label).second.lowercase().contains(ql)) hits.add(Triple(pk, label, pg.title + if (s.title.isNotEmpty()) " › " + s.title else ""))
            }
            item {
                if (hits.isEmpty()) T("No match", Modifier.fillMaxWidth().padding(30.dp), color = sp.mu, align = TextAlign.Center)
                else FlatGroup(Modifier.padding(top = 14.dp)) {
                    hits.forEachIndexed { j, h ->
                        Row0(j == 0, { go(h.first) }) {
                            IconTile(h.second)
                            Column(Modifier.weight(1f)) { T(splitLead(h.second).second); T(h.third, size = 12.5f, color = sp.mu) }
                            T("›", size = 20f, color = sp.mu)
                        }
                    }
                }
            }
        } else {
            Home.forEachIndexed { gi, g ->
                item(key = "home-$gi") {
                    SecLabel(g.title, gi)
                    FlatGroup {
                        g.rows.forEachIndexed { j, r ->
                            if (r is String) {
                                val pg = Pages[r]!!
                                Row0(j == 0, { go(r) }) {
                                    IconTile(pg.icon + " " + pg.title)
                                    Lb(pg.title, Hints[r] ?: "", modifier = Modifier.weight(1f))
                                    T("›", size = 20f, color = sp.mu)
                                }
                            } else if (r is SSelect) {
                                Row0(j == 0, { select(r.k, splitLead(r.label).second, r.opts) }) {
                                    IconTile(r.label)
                                    Lb(r.label, modifier = Modifier.weight(1f))
                                    T(S.s(r.k), size = 13.6f, color = sp.mu)
                                    T("›", size = 20f, color = sp.mu)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PageBody(
    app: AppState, key: String, go: (String) -> Unit,
    select: (String, String, List<String>) -> Unit, edit: (String, String) -> Unit, danger: (String, String) -> Unit
) {
    val sp = LocalSP.current
    val S = app.S
    val pg = Pages[key] ?: return
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 60.dp)) {
        pg.sections.forEachIndexed { si, s ->
            val first = s.items.firstOrNull()
            val sticky = first is SCustom && (first.name == "prev" || first.name == "nprev" || first.name == "pprev")
            if (sticky) {
                stickyHeader(key = "sticky-$si") {
                    Box(Modifier.fillMaxWidth().background(sp.bg)) { CustomBlock((first as SCustom).name, app) }
                }
            } else {
                item(key = "sec-$si") {
                    if (s.title.isNotEmpty()) SecLabel(s.title, si) else Spacer(Modifier.height(20.dp))
                    FlatGroup {
                        s.items.forEachIndexed { j, it -> SettingRow(it, j == 0, app, go, select, edit, danger) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingRow(
    i: SI, first: Boolean, app: AppState, go: (String) -> Unit,
    select: (String, String, List<String>) -> Unit, edit: (String, String) -> Unit, danger: (String, String) -> Unit
) {
    val sp = LocalSP.current
    val S = app.S
    val chev = @Composable { T("›", size = 20f, color = sp.mu) }
    when (i) {
        is SToggle -> Row0(first, { S.toggle(i.k); app.hap(8) }) {
            IconTile(i.label); Lb(i.label, i.sub, modifier = Modifier.weight(1f)); FlatSwitch(S.b(i.k))
        }
        is SSelect -> Row0(first, { select(i.k, splitLead(i.label).second, i.opts) }) {
            IconTile(i.label); Lb(i.label, modifier = Modifier.weight(1f))
            T(if (i.k == "status") when (app.me.presence) { "away" -> "Away"; "dnd" -> "Do not disturb"; else -> "Active" } else S.s(i.k), size = 13.6f, color = sp.mu, maxLines = 1)
            chev()
        }
        is SEdit -> Row0(first, { edit(i.k, splitLead(i.label).second) }) {
            IconTile(i.label); Lb(i.label, modifier = Modifier.weight(1f))
            T(when (i.k) { "email" -> app.me.email; "user" -> "@" + app.me.username; "about" -> app.me.about; else -> S.s(i.k) }, Modifier.widthIn(max = 150.dp), size = 13.6f, color = sp.mu, maxLines = 1)
            chev()
        }
        is SLink -> {
            val v = when (i.value) {
                "@archived" -> "${app.chats.count { it.archived }} chats"
                "@muted" -> "${app.chats.count { it.muted }} chats"
                "@nst" -> NavStyles.firstOrNull { it.key == S.s("nst") }?.label ?: ""
                "@pop" -> if (S.s("pop") == "Center") "Center card" else S.s("pop")
                else -> i.value
            }
            Row0(first, { if (i.page.isNotEmpty()) go(i.page) else app.toast("Opens " + splitLead(i.label).second, "", "✨") }) {
                IconTile(i.label); Lb(i.label, i.sub, modifier = Modifier.weight(1f)); T(v, size = 13.6f, color = sp.mu); chev()
            }
        }
        is SAction -> Row0(first, { app.toast(i.msg, "", "✅") }) { IconTile(i.label); Lb(i.label, modifier = Modifier.weight(1f)); chev() }
        is SDanger -> Row0(first, { danger(i.label, i.msg) }) { IconTile(i.label); Lb(i.label, color = Rd, modifier = Modifier.weight(1f)) }
        is SRange -> Column {
            if (!first) Divider0()
            Column(Modifier.padding(horizontal = 14.dp, vertical = 11.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconTile(i.label); Lb(i.label, modifier = Modifier.weight(1f)); T(fmtVal(i.k, S.i(i.k)), size = 13.6f, color = sp.mu)
                }
                FlatSlider(S.i(i.k), i.min, i.max, i.step) { S[i.k] = it }
            }
        }
        is SMulti -> Column {
            if (!first) Divider0()
            Column(Modifier.padding(horizontal = 14.dp, vertical = 11.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) { IconTile(i.label); Lb(i.label) }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Photos", "Video", "Audio", "Docs").forEach { o ->
                        val on = o in S.l(i.k)
                        Chip(o, on) { S[i.k] = if (on) S.l(i.k) - o else S.l(i.k) + o }
                    }
                }
            }
        }
        is SChips -> Column {
            if (!first) Divider0()
            var txt by remember { mutableStateOf("") }
            Column(Modifier.padding(horizontal = 14.dp, vertical = 11.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) { IconTile(i.label); Lb(i.label) }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    S.l(i.k).forEachIndexed { j, o -> Chip("$o  ✕", false) { S[i.k] = S.l(i.k).filterIndexed { n, _ -> n != j } } }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f).background(sp.c2, RR(13)).border(1.dp, sp.ln, RR(13)).padding(horizontal = 13.dp, vertical = 11.dp)) {
                        CInput(txt, { txt = it }, Modifier.fillMaxWidth(), placeholder = i.hint, textColor = sp.tx, onAction = {
                            val x = txt.trim(); if (x.isNotEmpty() && x !in S.l(i.k)) S[i.k] = S.l(i.k) + x; txt = ""
                        })
                    }
                    Txt(
                        "Add", Modifier.tap({ val x = txt.trim(); if (x.isNotEmpty() && x !in S.l(i.k)) S[i.k] = S.l(i.k) + x; txt = "" })
                            .background(sp.ac, RR(12)).padding(horizontal = 16.dp, vertical = 12.dp),
                        color = sp.on, weight = FontWeight.Bold, family = FontFamily.Default
                    )
                }
            }
        }
        is SCustom -> CustomBlock(i.name, app)
    }
}

@Composable
private fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    val sp = LocalSP.current
    T(
        text,
        Modifier.tap(onClick).background(if (selected) sp.ac else sp.c2, RoundedFull).border(1.dp, sp.ln, RoundedFull).padding(horizontal = 12.dp, vertical = 6.dp),
        size = 13.1f, color = if (selected) sp.on else sp.tx
    )
}

// ---------- Custom blocks (C.* of the HTML) ----------
@Composable
private fun CustomBlock(name: String, app: AppState) {
    val sp = LocalSP.current
    val S = app.S
    when (name) {
        "prev" -> LivePreview(app)
        "upd" -> UpdateSection(app)
        "theme" -> Pad("App theme") {
            Tiles {
                listOf("Dark" to Color(0xFF241C36), "AMOLED" to Color(0xFF0D0817), "Light" to Color(0xFFEFE8FF), "System" to Color.Unspecified).forEach { (v, c) ->
                    Tile(S.s("theme") == v, { S["theme"] = v }) {
                        Box(Modifier.size(30.dp).background(if (c == Color.Unspecified) Brush.horizontalGradient(0.5f to Color(0xFF241C36), 0.5f to Color(0xFFEFE8FF)) else SolidColor(c), RR(9)).border(1.dp, sp.ln, RR(9)))
                        T(v, size = 12.8f)
                    }
                }
            }
        }
        "accent" -> Pad("Accent color") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("#ffb400", "#ff5a5f", "#ff7ab6", "#a66bff", "#4d8dff", "#19c3a6", "#7ed321", "#f5f5f7").forEach { c ->
                    Box(
                        Modifier.size(38.dp).tap({ S["ac"] = c }).background(hex(c), CircleShape)
                            .border(2.dp, if (S.s("ac") == c) sp.ac else sp.ln, CircleShape)
                    )
                }
            }
        }
        "bub" -> Pad("Bubble style") {
            Tiles {
                listOf("Solid", "Tail", "Outline", "Gradient").forEach { v ->
                    Tile(S.s("bub") == v, { S["bub"] = v }) {
                        PreviewBubble(true, v, 12, 11f) { T("Hi!", size = 11f, color = if (v == "Outline") sp.tx else sp.on) }
                        T(v, size = 12.8f)
                    }
                }
            }
        }
        "ti" -> Pad("Typing indicator style") {
            Tiles { listOf("Dots", "Wave", "Pulse", "Text").forEach { v -> Tile(S.s("ti") == v, { S["ti"] = v }) { TypingIndicator(v, sp.tx); T(v, size = 12.8f) } } }
        }
        "wall" -> Pad("Wallpaper") {
            Tiles {
                Wallpapers.forEach { v ->
                    Tile(S.s("wall") == v, { S["wall"] = v }, Modifier.height(72.dp)) {
                        Box(Modifier.fillMaxSize()) {
                            Wallpaper(v, sp.bg, sp.mu, Modifier.fillMaxSize().clip(RR(10)))
                            Txt(v, Modifier.align(Alignment.BottomCenter).background(Color(0x99000000), RR(8)).padding(horizontal = 7.dp, vertical = 2.dp), size = 12.5f, color = Color.White, family = FontFamily.Default)
                        }
                    }
                }
            }
        }
        "logo" -> Pad("App logo") {
            Tiles { listOf("💬", "🦊", "⚡", "🌙", "🔥").forEach { v -> Tile(S.s("logo") == v, { S["logo"] = v }) { Txt(v, size = 24f) } } }
        }
        "qt" -> Pad("Schedule") {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) { T("From", size = 12.8f, color = sp.mu); TimeStepper(S.s("qs")) { S["qs"] = it } }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) { T("To", size = 12.8f, color = sp.mu); TimeStepper(S.s("qe")) { S["qe"] = it } }
            }
        }
        "store" -> {
            val d = listOf(Triple("Photos", 38, Color(0xFFFF7AB6)), Triple("Videos", 31, Color(0xFFA66BFF)), Triple("Docs", 11, Color(0xFF4D8DFF)), Triple("Audio", 8, Color(0xFF19C3A6)), Triple("Other", 12, Color(0xFF9A9AA8)))
            Pad("Chat storage · 2.4 GB") {
                Row(Modifier.fillMaxWidth().height(14.dp).clip(RR(9)).background(sp.c2), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    d.forEach { x -> Box(Modifier.weight(x.second.toFloat()).fillMaxHeight().background(x.third)) }
                }
                FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    d.forEach { x ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(8.dp).background(x.third, CircleShape)); Spacer(Modifier.width(5.dp)); T("${x.first} ${x.second}%", size = 12.5f, color = sp.mu)
                        }
                    }
                }
            }
        }
        "net" -> Pad("Last 30 days") {
            Tiles {
                Tile(false, {}) { T("↑ 1.2 GB", weight = FontWeight.Bold); T("Sent", size = 12.5f) }
                Tile(false, {}) { T("↓ 3.8 GB", weight = FontWeight.Bold); T("Received", size = 12.5f) }
            }
        }
        "week" -> {
            val d = listOf(42, 68, 35, 90, 74, 58, 74)
            val limit = S.i("limit"); val today = 74
            Pad("Messaging time today · $today min" + if (limit > 0) " of $limit" else "") {
                Row(Modifier.fillMaxWidth().height(110.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                    d.forEachIndexed { j, v ->
                        Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.Bottom)) {
                            Box(Modifier.fillMaxWidth().fillMaxHeight(v / 100f * 0.85f).alpha(if (j == 6) 1f else 0.45f).background(sp.ac, RoundedCornerShape(6.dp, 6.dp, 3.dp, 3.dp)))
                            T("MTWTFSS"[j].toString(), size = 11f, color = sp.mu)
                        }
                    }
                }
                if (limit > 0) Row(Modifier.padding(top = 14.dp).fillMaxWidth().height(14.dp).clip(RR(9)).background(sp.c2), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    Box(Modifier.weight(minOf(today, limit).toFloat()).fillMaxHeight().background(if (today > limit) Rd else sp.ac))
                    if (limit > today) Box(Modifier.weight((limit - today).toFloat()).fillMaxHeight())
                }
            }
        }
        "dev" -> S.l("devs").forEachIndexed { j, d ->
            val p = d.split("|")
            Row0(j == 0, null) {
                IconTile((p.getOrElse(0) { "📱" }) + " x")
                Column(Modifier.weight(1f)) { T(p.getOrElse(1) { "" }); T(p.getOrElse(2) { "" }, size = 12.5f, color = sp.mu) }
                if (j > 0) Txt("Log out", Modifier.tap({ S["devs"] = S.l("devs").filterIndexed { n, _ -> n != j } }).background(sp.c2, RR(10)).padding(horizontal = 12.dp, vertical = 7.dp), size = 12.8f, color = sp.tx, family = FontFamily.Default)
                else T("● This device", size = 13.6f, color = Gn)
            }
        }
        "blk" -> {
            val b = S.l("blk")
            if (b.isEmpty()) T("🎉 Nobody is blocked", Modifier.fillMaxWidth().padding(14.dp), align = TextAlign.Center)
            b.forEachIndexed { j, n ->
                Row0(j == 0, null) {
                    IconTile("🚫 x"); T(n, Modifier.weight(1f))
                    Txt("Unblock", Modifier.tap({ S["blk"] = S.l("blk").filterIndexed { x, _ -> x != j } }).background(sp.c2, RR(10)).padding(horizontal = 12.dp, vertical = 7.dp), size = 12.8f, color = sp.tx, family = FontFamily.Default)
                }
            }
        }
        "chk" -> {
            val p = score(S)
            Column(Modifier.fillMaxWidth().padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Ring(p, 110.dp, "$p%", 22.4f, 10.dp)
                T(if (p == 100) "You’re fully protected." else "Fix the weak spots below.", Modifier.padding(top = 10.dp), color = sp.mu)
                if (p < 100) FlatBtn("Fix all", false) { Checks.forEach { c -> c.fix.forEach { (k, v) -> S[k] = v } } }
            }
            Checks.forEachIndexed { j, c ->
                Row0(false, null) {
                    IconTile(c.label); Lb(c.label, modifier = Modifier.weight(1f))
                    if (c.ok(S)) T("✔", color = Gn)
                    else Txt("Fix", Modifier.tap({ c.fix.forEach { (k, v) -> S[k] = v } }).background(sp.c2, RR(10)).padding(horizontal = 12.dp, vertical = 7.dp), size = 12.8f, color = sp.tx, family = FontFamily.Default)
                }
            }
        }
        "bk" -> {
            var prog by remember { mutableStateOf(0f) }
            var running by remember { mutableStateOf(false) }
            LaunchedEffect(running) {
                if (running) {
                    while (prog < 1f) { delay(120); prog = minOf(1f, prog + 0.08f) }
                    S["last"] = "Just now"; running = false; prog = 0f
                }
            }
            Column(Modifier.fillMaxWidth().padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Txt("☁️", size = 64f)
                T("Last backup: ${S.s("last")}", weight = FontWeight.Bold)
                T("Chats · 1.8 GB", size = 12.5f, color = sp.mu)
                Box(Modifier.padding(vertical = 12.dp).fillMaxWidth().height(14.dp).background(sp.c2, RR(9))) { Box(Modifier.fillMaxWidth(prog).fillMaxHeight().background(sp.ac, RR(9))) }
                Box(Modifier.alpha(if (running) 0.5f else 1f)) { FlatBtn("Back up now", false) { if (!running) running = true } }
            }
        }
        "about" -> Column(Modifier.fillMaxWidth().padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(64.dp).background(sp.ac, RR(20)), contentAlignment = Alignment.Center) {
                val lg = S.s("logo")
                if (lg == "💬") ZIcon("chat", size = 32.dp, tint = sp.on) else Txt(lg, size = 32f)
            }
            T("Cozy Chat", Modifier.padding(top = 8.dp), weight = FontWeight.Bold)
            T("Version ${Updater.currentVersion(app.ctx)}", size = 12.5f, color = sp.mu)
        }
        "nst" -> Pad {
            val all = NavStyles
            all.chunked(2).forEachIndexed { r, rowItems ->
                Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    rowItems.forEachIndexed { c, x ->
                        val idx = r * 2 + c
                        val sel = S.s("nst") == x.key
                        Column(
                            Modifier.weight(1f).tap({ S["nst"] = x.key }, down = 0.96f)
                                .then(if (sel) Modifier.border(2.dp, sp.ac, RR(15)) else Modifier)
                                .background(sp.c2, RR(14)).border(1.dp, sp.ln, RR(14)).padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                T((idx + 1).toString().padStart(2, '0'), size = 11f, color = sp.ac, weight = FontWeight.ExtraBold); Spacer(Modifier.width(6.dp)); T(x.label, size = 12f, maxLines = 1)
                            }
                            MiniNav(x.key)
                        }
                    }
                    if (rowItems.size < 2) Spacer(Modifier.weight(1f))
                }
            }
        }
        "pst" -> Pad {
            PopupStyles.chunked(2).forEach { rowItems ->
                Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    rowItems.forEach { x ->
                        val sel = S.s("pop") == x
                        Column(
                            Modifier.weight(1f).tap({ S["pop"] = x; app.toast("Alex", "Hey! Are you free tonight? 👀", "💬") }, down = 0.96f)
                                .then(if (sel) Modifier.border(2.dp, sp.ac, RR(15)) else Modifier)
                                .background(sp.c2, RR(14)).border(1.dp, sp.ln, RR(14)).padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            T(if (x == "Center") "Center card" else x, size = 12f)
                            PopupMini(x)
                        }
                    }
                    if (rowItems.size < 2) Spacer(Modifier.weight(1f))
                }
            }
        }
        "nprev" -> {
            var pa by remember { mutableStateOf(4) }
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                PhoneMock {
                    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
                        CozyNav(pa, S.s("nst"), S.b("nlab"), onTap = { if (it != 2) pa = it }, modifier = if (navIsFloating(S.s("nst"))) Modifier.padding(10.dp) else Modifier)
                    }
                }
            }
        }
        "pprev" -> Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            val st = S.s("pop")
            PhoneMock {
                val al = when (st) { "Banner", "Island", "Glass" -> Alignment.TopCenter; "Center" -> Alignment.Center; else -> Alignment.BottomCenter }
                Box(Modifier.align(al).padding(vertical = 14.dp)) { PopupCard(st, PopupMsg(0, "Alex", "Hey! Are you free tonight?", "💬", null), true) {} }
            }
        }
        "ptry" -> Pad { FlatBtn("▶ Try it live", false) { app.toast("Alex", "Hey! Are you free tonight? 👀", "💬") } }
    }
}

val PopupStyles = listOf("Banner", "Island", "Glass", "Snackbar", "Bubble", "Minimal", "Center")

@Composable
private fun MiniNav(style: String) {
    Box(Modifier.fillMaxWidth().height(40.dp).clipToBounds(), contentAlignment = Alignment.Center) {
        Box(Modifier.requiredWidth(300.dp).graphicsLayer { scaleX = 0.46f; scaleY = 0.46f }) {
            CozyNav(0, style, false, {}, mini = true)
        }
    }
}

@Composable
private fun PopupMini(style: String) {
    val sp = LocalSP.current
    Box(Modifier.fillMaxWidth().height(64.dp).clipToBounds().background(sp.bg, RR(10)), contentAlignment = when (style) { "Banner", "Island", "Glass" -> Alignment.TopCenter; "Center" -> Alignment.Center; else -> Alignment.BottomCenter }) {
        Box(Modifier.requiredWidth(280.dp).graphicsLayer { scaleX = 0.5f; scaleY = 0.5f }) {
            PopupCard(style, PopupMsg(0, "Alex", "Hey! Are you free tonight?", "💬", null), true) {}
        }
    }
}

@Composable
private fun TimeStepper(value: String, onChange: (String) -> Unit) {
    val sp = LocalSP.current
    val p = value.split(":")
    val h = p.getOrNull(0)?.toIntOrNull() ?: 0
    val m = p.getOrNull(1)?.toIntOrNull() ?: 0
    fun set(nh: Int, nm: Int) {
        var mm = nm; var hh = nh
        if (mm >= 60) { mm = 0; hh++ }
        if (mm < 0) { mm = 55; hh-- }
        hh = Math.floorMod(hh, 24)
        onChange("%02d:%02d".format(hh, mm))
    }
    Row(
        Modifier.fillMaxWidth().background(sp.c2, RR(13)).border(1.dp, sp.ln, RR(13)).padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
    ) {
        Stp("−") { set(h - 1, m) }
        T("%02d".format(h), weight = FontWeight.Bold)
        Stp("+") { set(h + 1, m) }
        T(":", color = sp.mu)
        Stp("−") { set(h, m - 5) }
        T("%02d".format(m), weight = FontWeight.Bold)
        Stp("+") { set(h, m + 5) }
    }
}

@Composable
private fun Stp(label: String, onClick: () -> Unit) {
    val sp = LocalSP.current
    Box(Modifier.size(26.dp).tap(onClick).background(sp.cd, RR(8)), contentAlignment = Alignment.Center) { T(label, weight = FontWeight.Bold) }
}

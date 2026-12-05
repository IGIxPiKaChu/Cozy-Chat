package com.cozychat

import androidx.compose.ui.graphics.Color
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun nowTime(): String = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
fun fmtDur(s: Int): String = "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
fun fmtCount(n: Int): String = if (n >= 1000) String.format(Locale.US, "%.1fK", n / 1000f) else n.toString()
fun gp(s: String): Pair<Color, Color> {
    val p = s.split(",")
    return hex(p[0].trim()) to hex(p[1].trim())
}

// ---------- Chats ----------
data class Chat(
    val id: Int,
    val name: String,
    val emoji: String,
    val group: Boolean = false,
    val work: Boolean = false,
    val sender: String = "",
    val preview: String = "",
    val time: String = "",
    val ts: Int = 0,
    val unread: Int = 0,
    val pinned: Boolean = false,
    val online: Boolean = false,
    val fav: Boolean = false,
    val muted: Boolean = false,
    val archived: Boolean = false,
    val typing: Boolean = false,
    val draft: String = "",
    val mine: Boolean = false,
    val ticks: Int = 0,
    val photo: Boolean = false
)

fun seedChats(): List<Chat> = listOf(
    Chat(1, "Luna", "🌸", preview = "omg yes 🌸🌸🌸", time = "10:46 AM", ts = 3, unread = 2, pinned = true, online = true, fav = true),
    Chat(2, "Design Squad", "🎨", group = true, work = true, sender = "Riya", preview = "moodboard v3 is live ✨", time = "10:32 AM", ts = 17, unread = 5, pinned = true),
    Chat(3, "Mom", "💖", preview = "Beta, khana kha liya? 🍛", time = "9:58 AM", ts = 51, unread = 1, pinned = true, fav = true),
    Chat(4, "Riya", "🦋", typing = true, time = "9:40 AM", ts = 70, online = true),
    Chat(5, "Aarav", "⚡", preview = "🎤 Voice message · 0:24", time = "Yesterday", ts = 900, mine = true, ticks = 3),
    Chat(6, "Weekend Plans", "🏖️", group = true, sender = "Sam", preview = "sunset trek at 5? 🌅", time = "Yesterday", ts = 950, unread = 12, muted = true),
    Chat(7, "Team Alpha", "💼", group = true, work = true, sender = "Neha", preview = "Meeting moved to 4 PM", time = "Mon", ts = 2900),
    Chat(8, "Kabir", "🎮", preview = "😂😂", time = "Mon", ts = 3000, mine = true, ticks = 3),
    Chat(9, "Study Group", "📚", group = true, sender = "Neha", preview = "notes uploaded 📄", time = "Sun", ts = 4300),
    Chat(10, "Cafe Crew", "☕", group = true, sender = "Sam", preview = "who is paying 😭", time = "Sun", ts = 4400, muted = true),
    Chat(11, "Dad", "🧢", preview = "📷 Photo", time = "Sat", ts = 5800),
    Chat(12, "Zoya", "🍓", draft = "hey are you coming tomorrow", time = "Fri", ts = 7200),
    Chat(13, "Old Class", "🎓", group = true, sender = "Aman", preview = "reunion plan 🎉", time = "Nov 2", ts = 20000, archived = true),
    Chat(14, "Landlord", "🏠", preview = "rent receipt sent", time = "Oct 28", ts = 30000, archived = true),
    Chat(15, "Delivery", "📦", preview = "arriving in 10 min", time = "Oct 20", ts = 40000, archived = true)
)

val IncomingTexts = listOf(
    "hey!! are you free? 👀", "omg did you see this 😂", "call me when you can 📞",
    "okay see you soon ✨", "sent you something 🎁", "good morning ☀️"
)
val ReplyTexts = listOf(
    "aww that’s so sweet 🥹", "hahaha stoppp 😂", "okay okay I’m obsessed ✨",
    "brb making tea ☕ then I’ll send more!", "you always know what to say 💖", "omg yes 🌸🌸🌸", "wait really?? 😮"
)

// ---------- Messages ----------
data class PollOpt(val t: String, val v: Int)

data class Msg(
    val id: Int,
    val from: String,                 // me | her | sys
    val type: String,                 // text img voice stk lbl gif loc doc ct poll sys
    val text: String = "",
    val time: String = "",
    val status: Int = 1,              // 0 sending, 1 sent, 2 delivered, 3 read
    val replyTo: Int = 0,
    val reactions: List<String> = emptyList(),
    val g1: Color = Color.Unspecified,
    val g2: Color = Color.Unspecified,
    val emoji: String = "",
    val dur: Int = 0,
    val uploading: Boolean = false,
    val progress: Int = 0,
    val anim: Int = 0,
    val options: List<PollOpt> = emptyList(),
    val my: Int = -1
)

class ImgGrad(val emoji: String, val a: Color, val b: Color)
val SendImages = listOf(
    ImgGrad("🌇", hex("#ffb88c"), hex("#de6262")),
    ImgGrad("🏞️", hex("#a1c4fd"), hex("#c2e9fb")),
    ImgGrad("🌸", hex("#fbc2eb"), hex("#a6c1ee")),
    ImgGrad("🌿", hex("#84fab0"), hex("#8fd3f4"))
)

fun seedThread(c: Chat?): List<Msg> {
    if (c == null) return emptyList()
    if (c.id == 1) {
        val g = SendImages[0]
        return listOf(
            Msg(1, "her", "text", "heyyy 🌸 did you see the new design??", "10:41 AM"),
            Msg(2, "me", "text", "yes!! the clay vibes are so soft 🧸✨", "10:42 AM", 3, reactions = listOf("❤️")),
            Msg(3, "her", "img", "look what I made today", "10:43 AM", emoji = g.emoji, g1 = g.a, g2 = g.b),
            Msg(4, "me", "text", "WOW 😍 send me more!", "10:44 AM", 3, replyTo = 3),
            Msg(5, "her", "voice", "", "10:45 AM", dur = 12),
            Msg(6, "her", "stk", "🥰", "10:45 AM"),
            Msg(7, "me", "text", "coming right up 🍓", "10:46 AM", 2)
        )
    }
    val out = ArrayList<Msg>()
    out.add(Msg(10, "her", "text", "hey 👋 ${if (c.group) "welcome to ${c.name}!" else "how are you?"}", c.time.ifEmpty { "Yesterday" }))
    if (c.preview.isNotEmpty() && !c.mine) {
        val who = if (c.sender.isNotEmpty()) "${c.sender}: " else ""
        out.add(Msg(11, "her", "text", who + c.preview, c.time.ifEmpty { "Yesterday" }))
    } else if (c.mine && c.preview.isNotEmpty()) {
        out.add(Msg(11, "me", "text", c.preview, c.time, 3))
    }
    return out
}

fun previewOf(m: Msg): String = when (m.type) {
    "img" -> "📷 Photo"
    "voice" -> "🎤 Voice message · ${fmtDur(m.dur)}"
    "gif" -> "GIF · ${m.text}"
    "stk" -> "Sticker ${m.text}"
    "lbl", "text" -> m.text
    "poll" -> "📊 ${m.text}"
    "loc" -> "📍 Location"
    "doc", "ct" -> "📎 ${m.text}"
    else -> m.text
}

// ---------- Calls ----------
data class Contact(val id: Int, val name: String, val emoji: String, val fav: Boolean = false, val group: Int = 0)
data class CallLog(
    val id: Int, val contact: Int, val dir: String, val video: Boolean,
    val time: String, val dur: Int, val day: Int, val unread: Boolean = false
)

val Contacts = listOf(
    Contact(1, "Luna", "🌸", fav = true),
    Contact(2, "Riya", "🦋", fav = true),
    Contact(3, "Mom", "💖", fav = true),
    Contact(4, "Aarav", "⚡"),
    Contact(5, "Kabir", "🎮", fav = true),
    Contact(6, "Dad", "🧢", fav = true),
    Contact(7, "Zoya", "🍓"),
    Contact(8, "Design Squad", "🎨", group = 5),
    Contact(9, "Neha", "💼")
)

fun seedCalls(): List<CallLog> = listOf(
    CallLog(1, 1, "miss", false, "10:12 AM", 0, 0, true),
    CallLog(2, 3, "in", true, "9:30 AM", 1325, 0),
    CallLog(3, 2, "out", false, "8:45 AM", 312, 0),
    CallLog(4, 4, "miss", true, "11:20 PM", 0, 1, true),
    CallLog(5, 8, "in", false, "6:05 PM", 2790, 1),
    CallLog(6, 5, "out", false, "2:10 PM", 95, 1),
    CallLog(7, 6, "out", true, "Nov 16", 640, 2),
    CallLog(8, 7, "miss", false, "Nov 15", 0, 2),
    CallLog(9, 3, "out", false, "Nov 14", 180, 2),
    CallLog(10, 1, "in", true, "Nov 13", 2400, 2)
)

// ---------- Discover ----------
data class Group(
    val id: Int, val name: String, val emoji: String, val cat: String, val desc: String,
    val members: Int, val online: Int, val featured: Boolean = false
)
data class Person(val id: Int, val name: String, val emoji: String, val user: String, val about: String, val mutual: Int)

val DiscoverCats = listOf(
    "all" to "✨ For you", "art" to "🎨 Art", "study" to "📚 Study", "gaming" to "🎮 Gaming",
    "music" to "🎵 Music", "tech" to "💻 Tech", "food" to "🍳 Food", "well" to "🧘 Calm"
)

fun seedGroups(): List<Group> = listOf(
    Group(1, "Design Lounge", "🎨", "art", "Moodboards, critiques and cozy design talk", 12400, 342, true),
    Group(2, "Study Buddies", "📚", "study", "Focus sessions, notes swaps and exam help", 8900, 210, true),
    Group(3, "Pixel Squad", "🎮", "gaming", "Squad finder, game nights and fun clips", 15200, 560, true),
    Group(4, "Lo-fi Lounge", "🎵", "music", "Chill playlists and late-night vibes", 6700, 150),
    Group(5, "Code Cafe", "💻", "tech", "Debug together, share tips and projects", 9800, 274),
    Group(6, "Snack Club", "🍳", "food", "Recipes, street food and chai breaks", 5400, 98),
    Group(7, "Calm Corner", "🧘", "well", "Breathe, stretch and share gentle goals", 4300, 61),
    Group(8, "Anime Nights", "🍥", "gaming", "Watch parties and episode chats", 11100, 301),
    Group(9, "Startup Chai", "🚀", "tech", "Founders, ideas and honest feedback", 3900, 77),
    Group(10, "Book Nook", "📖", "study", "Monthly reads and cozy book talk", 2800, 44)
)

fun seedPeople(): List<Person> = listOf(
    Person(1, "Mira", "✨", "@mira.sketch", "tea + sketches", 3),
    Person(2, "Zane", "🎧", "@zane.beats", "lo-fi and code", 2),
    Person(3, "Ira", "🌻", "@ira.bloom", "plants and playlists", 4),
    Person(4, "Dev", "🚀", "@dev.builds", "building small apps", 1),
    Person(5, "Tara", "🦊", "@tara.fox", "art, games, naps", 2),
    Person(6, "Kian", "🎲", "@kian.rolls", "board games forever", 5),
    Person(7, "Nia", "🍓", "@nia.snacks", "recipes and chai", 3)
)

// ---------- Profile ----------
data class Me(
    val name: String, val username: String, val about: String, val emoji: String, val grad: Int,
    val email: String, val presence: String
)

val AvatarEmojis = "🌸 🦊 🐻 🐰 🐱 🐼 🦋 🌙 ⚡ 🍓 🎧 🌈".split(" ")
val AboutChips = listOf("Hey there! I’m using Cozy Chat 🌸", "Busy ⏳", "At work 💼", "Sleeping 😴", "Available ✨")
val TakenNames = listOf("admin", "luna", "mira", "user", "test", "chat", "riya", "pikachu")
val EmailRe = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$")
val PresenceList = listOf("online" to "Online", "away" to "Away", "dnd" to "Do not disturb")
val PrivacyOpts = listOf("Everyone", "My contacts", "Nobody")

// ---------- Chat panels ----------
class GifItem(val name: String, val emoji: String, val anim: Int, val a: Color, val b: Color)

private fun gif(n: String, e: String, a: Int, g: String): GifItem { val p = gp(g); return GifItem(n, e, a, p.first, p.second) }
val Gifs = listOf(
    gif("OMG!", "😱", 3, "#ff7a8a,#ffb199"), gif("LOL", "😂", 1, "#ffd86f,#fc6262"),
    gif("Thank you", "🙏", 4, "#84fab0,#8fd3f4"), gif("Hug", "🤗", 4, "#fbc2eb,#a6c1ee"),
    gif("Yes!", "🙌", 1, "#f6d365,#fda085"), gif("Nope", "🙅", 3, "#a1c4fd,#c2e9fb"),
    gif("Party", "🥳", 5, "#d4a5ff,#ff9ccd"), gif("Sleepy", "😴", 1, "#cfd9df,#e2ebf0"),
    gif("Love", "😍", 4, "#ff9a9e,#fad0c4"), gif("Cry", "😭", 3, "#89f7fe,#66a6ff"),
    gif("Cool", "😎", 5, "#43e97b,#38f9d7"), gif("Spin", "🌀", 2, "#c471f5,#fa71cd"),
    gif("Cheers", "🥂", 5, "#fddb92,#d1fdff"), gif("Fire", "🔥", 4, "#f83600,#f9d423"),
    gif("Wow", "🤩", 2, "#a8edea,#fed6e3"), gif("Bye", "👋", 5, "#e0c3fc,#8ec5fc")
)

val StickerCats: List<Pair<String, List<String>>> = listOf(
    "Cute 🧸" to "🧸 🐻 🐰 🦊 🐱 🐶 🐼 🐨 🦄 🐥 🐙 🦋".split(" "),
    "Love 💖" to "🥰 💖 💌 🌹 💞 😘 💘 🫶 💐 🥹 💋 🧿".split(" "),
    "Food 🍓" to "🍓 🍩 🍕 🧋 🍰 🍜 🍣 🍦 ☕ 🍿 🍔 🍪".split(" "),
    "Words ✨" to "OMG!!|Love you|Good night|Yaaay|Hehe|Miss you|Wow!|Sorry|Thanks|Hi 👋|Bye bye|Haha".split("|")
)

val EmojiCats: List<Pair<String, List<String>>> = listOf(
    "🕘" to emptyList(),
    "😀" to "😀 😃 😄 😁 😆 🥹 😂 🤣 😊 😇 🙂 😉 😍 🥰 😘 😋 😜 🤪 😎 🤩 🥳 😏 😒 😞 😔 😟 😕 🙁 😣 😢 😭 😤 😡 🤯 😳 🥺 😱 😴 🤗 🤔 🤭 🫠 😬 🙄".split(" "),
    "🐻" to "🐶 🐱 🐭 🐹 🐰 🦊 🐻 🐼 🐨 🐯 🦁 🐮 🐷 🐸 🐵 🐔 🐧 🐥 🦆 🦉 🦋 🐝 🐞 🐢 🐙 🦄 🐬 🐳".split(" "),
    "🍓" to "🍎 🍓 🍒 🍑 🥭 🍍 🍉 🍇 🥑 🍔 🍟 🍕 🌮 🍜 🍣 🍩 🍪 🎂 🍰 🍫 🍿 🧋 ☕ 🍵".split(" "),
    "❤️" to "❤️ 🧡 💛 💚 💙 💜 🩷 🤍 🖤 💖 💗 💓 💞 💕 💘 💝 💌 💋 🫶 🙏 👏 🙌 👍 🤝".split(" "),
    "🎉" to "🎉 🎊 🎈 🎁 ✨ 🌟 ⭐ 🔥 💥 🌈 ☀️ 🌙 ⚡ ❄️ 🌸 🌼 🍀 🎵 🎶 🎮 🏆 🚀 💎 👑".split(" ")
)
val RecentEmojis = listOf("😂", "😍", "🥰", "😭", "🔥", "✨", "💖", "👍")
val ReactionEmojis = listOf("❤️", "😂", "😮", "😢", "👍", "🔥")

class Media(val emoji: String, val a: Color, val b: Color)
private fun media(e: String, g: String): Media { val p = gp(g); return Media(e, p.first, p.second) }
val MediaGrid = listOf(
    media("🌇", "#ffb88c,#de6262"), media("🏞️", "#a1c4fd,#c2e9fb"), media("🌸", "#fbc2eb,#a6c1ee"),
    media("🌿", "#84fab0,#8fd3f4"), media("🍰", "#ffd1ff,#fad0c4"), media("🌙", "#c3cfe2,#a18cd1"),
    media("☕", "#f6d365,#fda085"), media("🦋", "#a8edea,#fed6e3"), media("🎨", "#fddb92,#d1fdff"),
    media("🍓", "#ff9a9e,#fecfef"), media("🧸", "#e0c3fc,#8ec5fc"), media("📸", "#f5576c,#f093fb")
)

val FloatingEmojis = listOf("🌸", "🧸", "✨", "🍓", "☁️", "🦋", "💖", "🍀", "🌈", "🍩")

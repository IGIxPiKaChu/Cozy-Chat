package com.cozychat

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

val LocalApp = staticCompositionLocalOf<AppState> { error("AppState missing") }

// ---------- Persistent settings (same keys as the HTML Settings page) ----------
object Defaults {
    val all: Map<String, Any> = linkedMapOf(
        "status" to "Active",
        "pPhoto" to "My contacts", "pAbout" to "Everyone", "pSeen" to "My contacts", "pPhone" to "Nobody",
        "pStatus" to "Contacts", "pGroup" to "My contacts", "pMsg" to "Everyone", "pCall" to "My contacts", "pFind" to "Everyone",
        "fwd" to true, "timer" to "Off", "rr" to true, "typ" to true, "act" to true,
        "silence" to false, "ip" to false, "nolp" to false,
        "alock" to false, "clock" to false, "bio" to true, "lockAfter" to "1 minute",
        "twofa" to false, "salert" to true, "bunk" to false, "nosc" to false,
        "prev" to true, "enter" to false, "sg" to false, "keepArch" to true,
        "folders" to listOf("Unread", "Groups", "Work"), "hidw" to emptyList<String>(),
        "na" to true, "ga" to true, "ra" to true, "fa" to true, "gi" to true, "banner" to true,
        "tone" to "Chime", "ring" to "Classic", "vib" to "Short",
        "quiet" to false, "qs" to "18:00", "qe" to "06:00",
        "theme" to "System", "ac" to "#ffb400", "bub" to "Gradient", "rad" to 22, "mf" to 15,
        "wall" to "Cozy", "ti" to "Dots", "fz" to 100, "logo" to "💬",
        "nst" to "cozy", "nlab" to true, "nhide" to false,
        "pop" to "Banner", "pdur" to "3 s",
        "hc" to false, "rm" to false, "rt" to false, "hap" to true,
        "saver" to false, "psm" to false, "lowcall" to false,
        "dlMob" to listOf("Photos"), "dlWifi" to listOf("Photos", "Video", "Audio", "Docs"), "dlRoam" to emptyList<String>(),
        "autoplay" to "Wi-Fi only", "autodel" to "Off", "lang" to "English", "limit" to 120,
        "bfreq" to "Weekly", "bvid" to false, "bwifi" to true, "keyb" to false, "last" to "Never",
        "blk" to listOf("Spam Sam", "+91 90•••• 1234", "Promo Bot"),
        "devs" to listOf("📱|This phone|Active now", "💻|Chrome · Windows|2 days ago", "📟|Tablet|Last week")
    )
}

class SettingsStore(private val prefs: SharedPreferences) {
    val map = mutableStateMapOf<String, Any>()

    init {
        for ((k, v) in Defaults.all) map[k] = read(k, v)
    }

    private fun read(k: String, d: Any): Any = when (d) {
        is Boolean -> prefs.getBoolean("s_$k", d)
        is Int -> prefs.getInt("s_$k", d)
        is String -> prefs.getString("s_$k", d) ?: d
        is List<*> -> {
            val raw = prefs.getString("s_$k", null)
            if (raw == null) d else if (raw.isEmpty()) emptyList<String>() else raw.split('\u001f')
        }
        else -> d
    }

    operator fun set(k: String, v: Any) {
        map[k] = v
        val e = prefs.edit()
        when (v) {
            is Boolean -> e.putBoolean("s_$k", v)
            is Int -> e.putInt("s_$k", v)
            is String -> e.putString("s_$k", v)
            is List<*> -> e.putString("s_$k", v.joinToString("\u001f"))
        }
        e.apply()
    }

    fun b(k: String): Boolean = map[k] as? Boolean ?: false
    fun s(k: String): String = map[k] as? String ?: ""
    fun i(k: String): Int = map[k] as? Int ?: 0

    @Suppress("UNCHECKED_CAST")
    fun l(k: String): List<String> = map[k] as? List<String> ?: emptyList()
    fun toggle(k: String) { set(k, !b(k)) }
}

// ---------- UI plumbing ----------
class SheetEntry(val id: Int, val content: @Composable (dismiss: () -> Unit) -> Unit)
class PopupMsg(val id: Int, val title: String, val sub: String, val icon: String, val onClick: (() -> Unit)?)
class BurstSpec(val id: Int, val emojis: List<String>, val x: Float, val y: Float)

class ActiveCall(val contactId: Int, val name: String, val emoji: String, val grad: Int, video: Boolean, val incoming: Boolean) {
    var video by mutableStateOf(video)
    var ok by mutableStateOf(false)
    var secs by mutableStateOf(0)
    var mu by mutableStateOf(false)
    var sp by mutableStateOf(false)
    var camOff by mutableStateOf(false)
    var held by mutableStateOf(false)
    var status by mutableStateOf(if (incoming) (if (video) "Incoming video call…" else "Incoming call…") else "Calling…")
}

class AppState(val ctx: Context) {
    private val prefs: SharedPreferences = ctx.getSharedPreferences("cozy_chat", Context.MODE_PRIVATE)
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    val S = SettingsStore(prefs)

    // ----- auth / profile -----
    var loggedIn by mutableStateOf(prefs.getBoolean("loggedIn", false))
    var me by mutableStateOf(loadMe())
    var photo by mutableStateOf<ImageBitmap?>(loadPhoto())
    var authKey by mutableStateOf(0) // bump to reset the auth flow

    private fun loadMe() = Me(
        prefs.getString("me_name", "Alex") ?: "Alex",
        prefs.getString("me_user", "alex.cozy") ?: "alex.cozy",
        prefs.getString("me_about", "Hey there! I’m using Cozy Chat 🌸") ?: "",
        prefs.getString("me_emoji", "🌸") ?: "🌸",
        prefs.getInt("me_grad", 0),
        prefs.getString("me_email", "you@example.com") ?: "",
        prefs.getString("me_presence", "online") ?: "online"
    )

    fun saveMe(m: Me) {
        me = m
        prefs.edit().putString("me_name", m.name).putString("me_user", m.username).putString("me_about", m.about)
            .putString("me_emoji", m.emoji).putInt("me_grad", m.grad).putString("me_email", m.email)
            .putString("me_presence", m.presence).apply()
    }

    fun setPresence(p: String) {
        saveMe(me.copy(presence = p))
        S["status"] = when (p) { "away" -> "Away"; "dnd" -> "Do not disturb"; else -> "Active" }
    }

    private fun photoFile() = File(ctx.filesDir, "avatar.jpg")
    private fun loadPhoto(): ImageBitmap? = try {
        val f = photoFile()
        if (f.exists()) BitmapFactory.decodeFile(f.path)?.asImageBitmap() else null
    } catch (e: Exception) { null }

    fun setPhotoFromUri(uri: Uri) {
        try {
            val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
            val bmp = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return
            val side = minOf(bmp.width, bmp.height)
            val sq = Bitmap.createBitmap(bmp, (bmp.width - side) / 2, (bmp.height - side) / 2, side, side)
            val out = Bitmap.createScaledBitmap(sq, 512, 512, true)
            photoFile().outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            photo = out.asImageBitmap()
            toast("Photo updated", "", "📷")
        } catch (e: Exception) {
            toast("Couldn’t load that photo", "", "⚠️")
        }
    }

    fun removePhoto() { photoFile().delete(); photo = null }

    fun login() { loggedIn = true; prefs.edit().putBoolean("loggedIn", true).apply(); tab = 0; startSimulations() }
    fun logout() {
        loggedIn = false
        prefs.edit().putBoolean("loggedIn", false).apply()
        closeSheet(); chatId = null; settingsOpen = false; settingsStack.clear(); contactProfile = false; tab = 0
        authKey++
    }

    // ----- navigation -----
    var tab by mutableStateOf(0) // 0 chats 1 calls 2 discover 3 profile
    var chatId by mutableStateOf<Int?>(null)
    var contactProfile by mutableStateOf(false)
    var settingsOpen by mutableStateOf(false)
    val settingsStack = mutableStateListOf<String>()
    var navHidden by mutableStateOf(false)

    fun openSettings() { settingsStack.clear(); settingsOpen = true }
    fun settingsBack() {
        if (settingsStack.isNotEmpty()) {
            val par = mapOf("navbar" to "look", "popups" to "look")[settingsStack.last()]
            settingsStack.clear()
            if (par != null) settingsStack.add(par)
        } else settingsOpen = false
    }

    // ----- loading flags (skeletons, like the HTML pages) -----
    var ldChats by mutableStateOf(true)
    var ldCalls by mutableStateOf(true)
    var ldDisc by mutableStateOf(true)

    // ----- discover -----
    val joined = mutableStateListOf<Int>()
    val joining = mutableStateListOf<Int>()
    val added = mutableStateListOf<Int>()
    var peopleRot by mutableStateOf(0)
    var discCat by mutableStateOf("all")

    // ----- chats -----
    val chats = mutableStateListOf<Chat>().apply { addAll(seedChats()) }
    val threads = mutableStateMapOf<Int, SnapshotStateList<Msg>>()
    val blocked = mutableStateListOf<Int>()
    val olderLoaded = mutableSetOf<Int>()
    var msgCounter = 100
    var chatFilter by mutableStateOf("all")
    var chatQuery by mutableStateOf("")
    var chatArchiveView by mutableStateOf(false)
    var bump by mutableStateOf(0) // chat id to flash after incoming

    fun chat(id: Int): Chat? = chats.firstOrNull { it.id == id }
    fun updateChat(id: Int, f: (Chat) -> Chat) {
        val i = chats.indexOfFirst { it.id == id }
        if (i >= 0) chats[i] = f(chats[i])
    }

    fun thread(id: Int): SnapshotStateList<Msg> = threads.getOrPut(id) {
        mutableStateListOf<Msg>().also { it.addAll(seedThread(chat(id))) }
    }

    fun openChat(id: Int) {
        updateChat(id) { it.copy(unread = 0) }
        thread(id)
        contactProfile = false
        chatId = id
    }

    fun closeChat() { chatId = null; contactProfile = false }

    val unreadTotal: Int get() = chats.filter { !it.archived && !it.muted }.sumOf { it.unread }
    val missedTotal: Int get() = calls.count { it.unread }

    fun isQuiet(): Boolean {
        if (!S.b("quiet")) return false
        fun mins(s: String): Int { val p = s.split(":"); return (p.getOrNull(0)?.toIntOrNull() ?: 0) * 60 + (p.getOrNull(1)?.toIntOrNull() ?: 0) }
        val c = java.util.Calendar.getInstance()
        val now = c.get(java.util.Calendar.HOUR_OF_DAY) * 60 + c.get(java.util.Calendar.MINUTE)
        val a = mins(S.s("qs")); val b = mins(S.s("qe"))
        return if (a <= b) now in a until b else (now >= a || now < b)
    }

    fun addMessage(chatId: Int, m: Msg): Int {
        val id = ++msgCounter
        val msg = m.copy(id = id, time = if (m.time.isEmpty()) nowTime() else m.time)
        thread(chatId).add(msg)
        if (m.from == "me") {
            updateChat(chatId) { it.copy(preview = previewOf(msg), sender = "", mine = true, ticks = 1, time = "now", ts = 0, draft = "", unread = 0) }
            if (msg.status == 1 && !msg.uploading) {
                val t = thread(chatId)
                scope.launch {
                    delay(800)
                    val i = t.indexOfFirst { it.id == id }
                    if (i >= 0 && t[i].status == 0) t[i] = t[i].copy(status = 1)
                }
            }
        }
        return id
    }

    fun editMessage(chatId: Int, id: Int, f: (Msg) -> Msg) {
        val t = thread(chatId)
        val i = t.indexOfFirst { it.id == id }
        if (i >= 0) t[i] = f(t[i])
    }

    fun simulateReply(chatId: Int) {
        if (chatId in blocked) return
        scope.launch {
            delay(600)
            updateChat(chatId) { it.copy(typing = true) }
            val t = thread(chatId)
            for (i in t.indices) if (t[i].from == "me" && t[i].status < 2) t[i] = t[i].copy(status = 2)
            delay(1600)
            updateChat(chatId) { it.copy(typing = false, ticks = 3) }
            for (i in t.indices) if (t[i].from == "me") t[i] = t[i].copy(status = 3)
            val sticker = Math.random() > 0.82
            val txt = if (sticker) "🥰" else ReplyTexts.random()
            val m = Msg(0, "her", if (sticker) "stk" else "text", txt)
            val id = addMessage(chatId, m)
            updateChat(chatId) { it.copy(preview = txt, sender = "", mine = false, ticks = 0, time = "now", ts = 0, unread = if (this@AppState.chatId == chatId) 0 else it.unread + 1) }
            if (this@AppState.chatId != chatId) notifyIncoming(chat(chatId))
        }
    }

    fun notifyIncoming(c: Chat?) {
        if (c == null || c.muted) return
        if (!S.b("na") || isQuiet()) return
        if (S.s("tone") != "Silent") beep(1)
        if (S.s("vib") != "Off") hap(if (S.s("vib") == "Long") 60 else 20)
        if (S.b("banner")) {
            val txt = (if (c.sender.isNotEmpty()) c.sender + ": " else "") + c.preview
            toast(c.name, txt, c.emoji) { openChat(c.id) }
        }
    }

    fun incomingMessage(chatId: Int, text: String) {
        val c = chat(chatId) ?: return
        val hidden = S.l("hidw").any { it.isNotBlank() && text.contains(it, ignoreCase = true) }
        val shown = if (hidden) "Hidden message" else text
        val open = this.chatId == chatId
        updateChat(chatId) {
            it.copy(preview = shown, mine = false, ticks = 0, typing = false, draft = "", time = "now", ts = 0, unread = if (open) 0 else it.unread + 1)
        }
        addMessage(chatId, Msg(0, "her", "text", shown))
        bump = chatId
        if (!open) notifyIncoming(chat(chatId))
    }

    private var simStarted = false
    fun startSimulations() {
        if (simStarted) return
        simStarted = true
        scope.launch {
            delay(7000)
            updateChat(4) { it.copy(typing = false) }
            incomingMessage(4, "sent you a voice note 🎤")
        }
        scope.launch {
            delay(12000)
            while (true) {
                val pool = chats.filter { !it.archived && !it.typing && it.id != chatId }
                if (pool.isNotEmpty()) incomingMessage(pool.random().id, IncomingTexts.random())
                delay(16000)
            }
        }
    }

    // ----- calls -----
    val calls = mutableStateListOf<CallLog>().apply { addAll(seedCalls()) }
    var callId = 20
    var call by mutableStateOf<ActiveCall?>(null)
    var callMinimized by mutableStateOf(false)
    var endedCall by mutableStateOf<ActiveCall?>(null)
    var isAppVisible by mutableStateOf(false)

    private val callNotificationId = 4201
    private val callChannelId = "cozy_calls"

    fun showCallNotification(c: ActiveCall) {
        try {
            val manager = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(callChannelId, "Calls", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Incoming and ongoing CozyChat calls"
                    lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                    enableVibration(true)
                }
                manager.createNotificationChannel(channel)
            }
            fun actionIntent(action: String, requestCode: Int): PendingIntent {
                val intent = Intent(ctx, MainActivity::class.java).apply {
                    putExtra("cozy_call_action", action)
                    flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                }
                return PendingIntent.getActivity(ctx, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            }
            val open = actionIntent("open", 4202)
            val answer = actionIntent("answer", 4203)
            val decline = actionIntent("decline", 4204)
            val hangUpIntent = Intent(ctx, CallHangupReceiver::class.java)
            val hangUp = PendingIntent.getBroadcast(ctx, 4205, hangUpIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val speaker = actionIntent("speaker", 4207)
            val mute = actionIntent("mute", 4208)
            val person = androidx.core.app.Person.Builder().setName(c.name).setImportant(true).build()
            val incoming = c.incoming && !c.ok
            val builder = NotificationCompat.Builder(ctx, callChannelId)
                .setSmallIcon(android.R.drawable.sym_action_call)
                .setContentTitle(if (incoming) "Incoming call" else c.name)
                .setContentText(if (incoming) "${c.name} is calling you" else "CozyChat · Ongoing call")
                .setSubText(if (incoming) null else if (c.held) "On hold" else "CozyChat")
                .setCategory(NotificationCompat.CATEGORY_CALL)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setOngoing(true)
                .setAutoCancel(false)
                .setWhen(System.currentTimeMillis() - c.secs * 1000L)
                .setUsesChronometer(c.ok && !c.held)
                .setRequestPromotedOngoing(!incoming && c.ok)
                .setContentIntent(open)
                .setFullScreenIntent(open, incoming)
            if (incoming) {
                builder.setStyle(NotificationCompat.CallStyle.forIncomingCall(person, decline, answer))
                builder.addAction(android.R.drawable.ic_menu_view, "Screen call", actionIntent("screen", 4206))
            } else {
                builder.setStyle(NotificationCompat.CallStyle.forOngoingCall(person, hangUp))
                builder.addAction(
                    if (c.sp) android.R.drawable.ic_lock_silent_mode_off else android.R.drawable.ic_lock_silent_mode,
                    if (c.sp) "Speaker on" else "Speaker",
                    speaker
                )
                builder.addAction(
                    if (c.mu) android.R.drawable.ic_lock_silent_mode else android.R.drawable.ic_lock_silent_mode_off,
                    if (c.mu) "Unmute" else "Mute",
                    mute
                )
                builder.addAction(android.R.drawable.ic_menu_view, "Return to call", open)
            }
            NotificationManagerCompat.from(ctx).notify(callNotificationId, builder.build())
        } catch (_: SecurityException) { }
        catch (_: Exception) { }
    }

    fun clearCallNotification() {
        try { NotificationManagerCompat.from(ctx).cancel(callNotificationId) } catch (_: Exception) { }
    }

    fun handleCallNotificationAction(action: String?) {
        val active = call
        when (action) {
            "answer" -> { connectCall(); callMinimized = false }
            "decline", "end" -> { endCall(if (action == "end") "ended" else "declined"); clearCallNotification() }
            "open", "screen" -> { callMinimized = false }
            "speaker" -> active?.let { it.sp = !it.sp; showCallNotification(it) }
            "mute" -> active?.let { it.mu = !it.mu; showCallNotification(it) }
            "hold" -> active?.let { it.held = !it.held }
        }
    }

    fun contact(id: Int): Contact = Contacts.firstOrNull { it.id == id } ?: Contact(id, "Unknown", "👤")

    fun startCall(contactId: Int, video: Boolean, incoming: Boolean = false) {
        if (call != null) return
        val c = contact(contactId)
        endedCall = null
        call = ActiveCall(c.id, c.name, c.emoji, c.id, video, incoming)
        callMinimized = false
        if (incoming) hapPattern(longArrayOf(0, 300, 200, 300, 200, 300))
    }

    fun startCallWith(name: String, emoji: String, grad: Int, video: Boolean) {
        if (call != null) return
        endedCall = null
        call = ActiveCall(grad, name, emoji, grad, video, false)
        callMinimized = false
        // Notification is posted by MainActivity only after it moves to the background.
    }

    fun connectCall() {
        val c = call ?: return
        c.ok = true; c.secs = 0; c.status = "0:00"; hap(60)
    }

    fun endCall(why: String, showEndedPage: Boolean = true) {
        val c = call ?: return
        call = null
        callMinimized = false
        if (why == "ended" || why == "remote") endedCall = if (showEndedPage) c else null
        clearCallNotification()
        val dir = if (c.incoming) (if (c.ok) "in" else "miss") else "out"
        val un = c.incoming && !c.ok && why == "missed"
        calls.add(0, CallLog(++callId, c.contactId, dir, c.video, nowTime(), if (c.ok) c.secs else 0, 0, un))
        toast(
            if (c.ok) "Call ended · ${fmtDur(c.secs)}"
            else if (c.incoming) (if (un) "Missed call from ${c.name}" else "Call declined")
            else "No answer from ${c.name}", "", "📞"
        )
        val cid = chatId
        if (c.ok && cid != null && chat(cid)?.name == c.name) {
            addMessage(cid, Msg(0, "sys", "sys", "📞 Call ended · ${fmtDur(c.secs).let { if (it.length < 5) "0$it" else it }}"))
        }
    }

    // ----- shared UI: sheets, popups, confetti -----
    var sheetEntry by mutableStateOf<SheetEntry?>(null)
    private var sheetSeq = 0
    fun sheet(content: @Composable (dismiss: () -> Unit) -> Unit) { sheetEntry = SheetEntry(++sheetSeq, content) }
    fun closeSheet() { sheetEntry = null }

    var popup by mutableStateOf<PopupMsg?>(null)
    private var popSeq = 0
    fun toast(title: String, sub: String = "", icon: String = "✅", onClick: (() -> Unit)? = null) {
        popup = PopupMsg(++popSeq, title, sub, icon, onClick)
    }
    fun dismissPopup() { popup = null }

    val bursts = mutableStateListOf<BurstSpec>()
    private var burstSeq = 0
    fun burst(x: Float = 0.5f, y: Float = 0.45f, emojis: List<String> = listOf("🎉", "✨", "💖", "🥳", "🌸", "⭐", "🎊", "💛")) {
        bursts.add(BurstSpec(++burstSeq, emojis, x, y))
    }

    // ----- device helpers -----
    @Suppress("DEPRECATION")
    private val vib: Vibrator? = try {
        if (Build.VERSION.SDK_INT >= 31) ctx.getSystemService(VibratorManager::class.java)?.defaultVibrator
        else ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    } catch (e: Exception) { null }

    fun hap(ms: Long = 10) {
        if (!S.b("hap")) return
        try { vib?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE)) } catch (e: Exception) {}
    }

    fun hapPattern(p: LongArray) {
        if (!S.b("hap")) return
        try { vib?.vibrate(VibrationEffect.createWaveform(p, -1)) } catch (e: Exception) {}
    }

    fun beep(i: Int) {
        try {
            val tones = intArrayOf(ToneGenerator.TONE_PROP_BEEP, ToneGenerator.TONE_PROP_ACK, ToneGenerator.TONE_PROP_PROMPT, ToneGenerator.TONE_SUP_PIP, ToneGenerator.TONE_CDMA_PIP)
            val tg = ToneGenerator(AudioManager.STREAM_MUSIC, 55)
            tg.startTone(tones[Math.floorMod(i, tones.size)], 220)
            scope.launch { delay(500); tg.release() }
        } catch (e: Exception) {}
    }

    fun copy(text: String, msg: String) {
        try {
            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("cozy", text))
        } catch (e: Exception) {}
        toast(msg, "", "📋")
    }

    fun share(text: String) {
        try {
            val i = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) }
            ctx.startActivity(Intent.createChooser(i, "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) { copy(text, "Link copied · share it anywhere") }
    }

    // ----- theme -----
    fun palMode(systemDark: Boolean): String = when (S.s("theme")) {
        "Light" -> "light"
        "Dark" -> "dark"
        "AMOLED" -> "amoled"
        else -> if (systemDark) "dark" else "light"
    }

    /** Light/dark flip used by the "Switch light / dark" menu entries. */
    fun flipTheme(currentDark: Boolean) { S["theme"] = if (currentDark) "Light" else "Dark" }
}

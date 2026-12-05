@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.cozychat

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay

fun profileLink(app: AppState) = "https://cozy.chat/@${app.me.username}"

fun showQrSheet(app: AppState) {
    app.sheet { _ ->
        val pal = LocalPal.current
        SheetTitle("My QR code", center = true)
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { QrCode(3) }
        Head(app.me.name, Modifier.fillMaxWidth().padding(top = 12.dp), size = 17f, align = TextAlign.Center)
        Txt("@${app.me.username}", Modifier.fillMaxWidth(), color = pal.mu, align = TextAlign.Center)
    }
}

fun showAvatarSheet(app: AppState, onPick: () -> Unit, onApply: (String, Int) -> Unit, startEmoji: String, startGrad: Int) {
    app.sheet { dismiss ->
        val pal = LocalPal.current
        var emo by remember { mutableStateOf(AvatarEmojis.indexOf(startEmoji).coerceAtLeast(0)) }
        var gr by remember { mutableStateOf(startGrad) }
        SheetTitle("Change avatar", center = true)
        Box(Modifier.fillMaxWidth().padding(bottom = 10.dp), contentAlignment = Alignment.Center) {
            Avatar(AvatarEmojis[emo], gr, size = 96.dp, photo = app.photo, brush = avatarBrush(gr))
        }
        for (row in 0 until 2) {
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (col in 0 until 6) {
                    val i = row * 6 + col
                    Box(
                        Modifier.weight(1f).aspectRatio(1f).tap({ emo = i; app.removePhoto() })
                            .neu(RR(16), if (i == emo && app.photo == null) Neu.Inset else Neu.Clay, fill = pal.c2)
                            .then(if (i == emo && app.photo == null) Modifier.border(3.dp, pal.ac, RR(16)) else Modifier),
                        contentAlignment = Alignment.Center
                    ) { Txt(AvatarEmojis[i], size = 24f) }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.Center) {
            for (i in 0 until 6) {
                Box(
                    Modifier.padding(horizontal = 6.dp).size(38.dp).tap({ gr = i })
                        .background(avatarBrush(i), CircleShape).gloss(CircleShape)
                        .then(if (i == gr) Modifier.border(3.dp, pal.ac, CircleShape) else Modifier)
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SheetBtn("Upload a photo", { onPick() }, icon = "camera")
            if (app.photo != null) SheetBtn("Remove photo", { app.removePhoto() }, icon = "trash")
            PrimaryBtn("Use this avatar", { dismiss(); onApply(AvatarEmojis[emo], gr) })
        }
    }
}

private fun privacySheet(app: AppState, key: String, title: String) {
    app.sheet { dismiss ->
        val pal = LocalPal.current
        SheetTitle(title)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PrivacyOpts.forEach { o ->
                val on = app.S.s(key) == o
                SheetBtn(o, { app.S[key] = o; dismiss(); app.toast("$title: $o", "", "🔒") }, icon = if (on) "check" else "circle",
                    trailing = null)
            }
        }
    }
}

private fun devicesSheet(app: AppState) {
    app.sheet { dismiss ->
        val pal = LocalPal.current
        val devs = app.S.l("devs")
        SheetTitle("Logged-in devices")
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            devs.forEachIndexed { i, d ->
                val p = d.split("|")
                Row(
                    Modifier.fillMaxWidth().neu(RR(20), fill = pal.c2).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    EmojiIcon(p.getOrElse(0) { "📱" }, 26.dp)
                    Column(Modifier.weight(1f)) {
                        Txt(p.getOrElse(1) { "Device" }, weight = FontWeight.ExtraBold)
                        Txt(p.getOrElse(2) { "" }, size = 12.5f, color = pal.mu)
                    }
                    if (i > 0) SmallBtn("Log out", { app.S["devs"] = devs.filterIndexed { j, _ -> j != i }; app.toast("Device logged out", "", "📱"); dismiss() })
                }
            }
            if (devs.size > 1) SheetBtn("Log out all other devices", {
                app.S["devs"] = devs.take(1); dismiss(); app.toast("Other devices logged out", "", "📱")
            }, icon = "logout", danger = true)
        }
    }
}

@Composable
fun ProfileScreen() {
    val app = LocalApp.current
    val pal = LocalPal.current
    val me = app.me
    val pick = rememberPhotoPicker()
    var editing by remember { mutableStateOf(false) }
    var dName by remember { mutableStateOf(me.name) }
    var dUser by remember { mutableStateOf(me.username) }
    var dAbout by remember { mutableStateOf(me.about) }
    var dEmoji by remember { mutableStateOf(me.emoji) }
    var dGrad by remember { mutableStateOf(me.grad) }
    var uStatus by remember { mutableStateOf("ok") }
    var uMsg by remember { mutableStateOf("") }
    val changed = dName.trim() != me.name || dUser != me.username || dAbout.trim() != me.about || dEmoji != me.emoji || dGrad != me.grad

    fun startEdit() { dName = me.name; dUser = me.username; dAbout = me.about; dEmoji = me.emoji; dGrad = me.grad; uStatus = "ok"; uMsg = ""; editing = true }
    fun leaveEdit() {
        if (changed) app.sheet { dismiss -> ConfirmSheet("Discard changes?", "Your edits won’t be saved.", "Discard", "trash", { editing = false }, dismiss, "Keep editing") }
        else editing = false
    }
    BackHandler(enabled = editing && app.sheetEntry == null) { leaveEdit() }
    LaunchedEffect(dUser, editing) {
        if (!editing) return@LaunchedEffect
        if (dUser == me.username) { uStatus = "ok"; uMsg = ""; return@LaunchedEffect }
        if (dUser.isEmpty()) { uStatus = "no"; uMsg = "Username can’t be empty"; return@LaunchedEffect }
        uStatus = "chk"; uMsg = "Checking availability…"
        delay(650)
        if (dUser.length < 3) { uStatus = "no"; uMsg = "At least 3 characters" }
        else if (dUser in TakenNames) { uStatus = "no"; uMsg = "@$dUser is already taken" }
        else { uStatus = "ok"; uMsg = "@$dUser is available" }
    }

    val t = rememberInfiniteTransition(label = "prof")
    val pulse by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1800), RepeatMode.Restart), label = "pulse")
    val presenceColor = when (me.presence) { "away" -> Color(0xFFFFB400); "dnd" -> Red; else -> Green }
    val themeIdx = when (app.S.s("theme")) { "Light" -> 1; "Dark", "AMOLED" -> 2; else -> 0 }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 68.dp).padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically
        ) {
            if (editing) RoundBtn("back", { leaveEdit() })
            else LogoBadge("user")
            Column(Modifier.weight(1f)) {
                Head(if (editing) "Edit profile" else "My profile", size = 24.8f, maxLines = 1)
                Txt(if (editing) "Update how you appear" else "@${me.username}", size = 12.8f, color = pal.mu)
            }
            if (!editing) {
                RoundBtn("pencil", { startEdit() })
                RoundBtn("menu", { app.openSettings() })
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 14.dp).padding(bottom = if (editing) 16.dp else 140.dp)) {
            // ----- hero -----
            Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(148.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(132.dp).tap({ if (editing) showAvatarSheet(app, pick, { e, g -> dEmoji = e; dGrad = g }, dEmoji, dGrad) else showAvatarSheet(app, pick, { e, g -> app.saveMe(me.copy(emoji = e, grad = g)) }, me.emoji, me.grad) }, down = 0.96f)) {
                        Avatar(if (editing) dEmoji else me.emoji, if (editing) dGrad else me.grad, size = 132.dp, photo = app.photo, brush = avatarBrush(if (editing) dGrad else me.grad))
                    }
                    if (!editing) {
                        Box(Modifier.align(Alignment.BottomEnd).offset((-6).dp, (-6).dp)) {
                            Box(Modifier.size(22.dp).graphicsLayer { val s = 1f + pulse * 0.9f; scaleX = s; scaleY = s; alpha = 0.55f * (1f - pulse) }.background(presenceColor, CircleShape))
                            Box(Modifier.size(22.dp).background(pal.cd, CircleShape).padding(4.dp).background(presenceColor, CircleShape))
                        }
                    }
                    Box(
                        Modifier.align(Alignment.BottomStart).offset(4.dp, (-2).dp).size(38.dp)
                            .tap({ showAvatarSheet(app, pick, { e, g -> if (editing) { dEmoji = e; dGrad = g } else app.saveMe(me.copy(emoji = e, grad = g)) }, if (editing) dEmoji else me.emoji, if (editing) dGrad else me.grad) })
                            .neu(CircleShape, brush = pal.g), contentAlignment = Alignment.Center
                    ) { ZIcon("camera", size = 18.dp, tint = pal.on) }
                }
                if (!editing) {
                    Head(me.name, Modifier.padding(top = 10.dp), size = 27.2f, maxLines = 1)
                    Row(
                        Modifier.padding(top = 6.dp).tap({ app.copy("@${me.username}", "Username copied") }).neu(RoundedFull, Neu.Soft).padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) { Txt("@${me.username}", weight = FontWeight.Bold); Spacer(Modifier.width(6.dp)); ZIcon("copy", size = 14.dp, tint = pal.mu) }
                    Txt(me.about, Modifier.padding(top = 8.dp), color = pal.mu, align = TextAlign.Center)
                }
            }

            if (editing) {
                CField("Display name", dName, { dName = it }, placeholder = "Your name", maxLen = 24, caps = KeyboardCapitalization.Words)
                CField(
                    "Username", dUser, { v -> dUser = v.lowercase().filter { (it.isLetterOrDigit() && it.code < 128) || it == '.' || it == '_' } },
                    placeholder = "yourname", prefix = "@", maxLen = 20, labelExtra = "${dUser.length}/20",
                    trailing = {
                        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                            when (uStatus) {
                                "chk" -> BounceDots(pal.ac, 4.dp, 2.dp)
                                "ok" -> ZIcon("check", size = 20.dp, tint = DarkGreen, sw = 2.6f)
                                else -> ZIcon("x", size = 20.dp, tint = Red, sw = 2.6f)
                            }
                        }
                    }
                )
                Txt(uMsg, Modifier.padding(start = 8.dp, top = 2.dp).heightIn(min = 18.dp), size = 12.8f, weight = FontWeight.ExtraBold, color = if (uStatus == "ok") DarkGreen else if (uStatus == "no") Red else pal.mu)
                CField("About", dAbout, { dAbout = it }, placeholder = "Hey there! I’m using Cozy Chat", maxLen = 60, labelExtra = "${dAbout.length}/60", ime = ImeAction.Done)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AboutChips.forEach { a -> Txt(a, Modifier.tap({ dAbout = a }).neu(RoundedFull).padding(horizontal = 12.dp, vertical = 6.dp), size = 12.8f, weight = FontWeight.Bold, maxLines = 1) }
                }
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.weight(1f)) { GhostBtn("Cancel", { leaveEdit() }) }
                    Box(Modifier.weight(1.3f)) {
                        PrimaryBtn("Save changes", {
                            app.saveMe(me.copy(name = dName.trim(), username = dUser, about = dAbout.trim(), emoji = dEmoji, grad = dGrad))
                            editing = false; app.toast("Profile updated", "", "✅"); app.burst(0.5f, 0.3f)
                        }, enabled = changed && dName.trim().length >= 2 && uStatus == "ok")
                    }
                }
            } else {
                // ----- status -----
                Txt("Status", Modifier.padding(start = 8.dp, top = 6.dp, bottom = 8.dp), size = 12.8f, color = pal.mu, family = Fredoka)
                Segmented(PresenceList.map { it.second }, PresenceList.indexOfFirst { it.first == me.presence }.coerceAtLeast(0), { app.setPresence(PresenceList[it].first) })

                // ----- quick access -----
                Head("Quick access", Modifier.padding(top = 18.dp, bottom = 10.dp), size = 17.6f)
                val tiles = listOf(
                    Triple("qr", "QR code", pal.b1), Triple("share", "Share", pal.b2), Triple("link", "Copy link", pal.b3), Triple("moon", "Dark mode", pal.b4),
                    Triple("bell-off", "Do not disturb", pal.b2), Triple("shield", "Privacy", pal.b1), Triple("smartphone", "Devices · ${app.S.l("devs").size}", pal.b4), Triple("settings", "Settings", pal.b3)
                )
                for (row in 0 until 2) {
                    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        for (col in 0 until 4) {
                            val i = row * 4 + col
                            val (ic, label, tint) = tiles[i]
                            val active = (i == 3 && pal.dark) || (i == 4 && me.presence == "dnd")
                            Column(
                                Modifier.weight(1f).tap({
                                    when (i) {
                                        0 -> showQrSheet(app)
                                        1 -> app.share("Chat with me on Cozy Chat: ${profileLink(app)}")
                                        2 -> app.copy(profileLink(app), "Profile link copied")
                                        3 -> app.flipTheme(pal.dark)
                                        4 -> { app.setPresence(if (me.presence == "dnd") "online" else "dnd"); app.toast(if (me.presence == "dnd") "Do not disturb off" else "Do not disturb on", "", "🔕") }
                                        5 -> privacyOverview(app)
                                        6 -> devicesSheet(app)
                                        else -> app.openSettings()
                                    }
                                }, down = 0.93f)
                                    .neu(RR(22), fill = tint.compositeOver(pal.cd))
                                    .then(if (active) Modifier.border(2.dp, pal.ac, RR(22)) else Modifier)
                                    .padding(vertical = 12.dp, horizontal = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                ZIcon(ic, size = 24.dp, tint = pal.tx)
                                Txt(label, size = 11f, weight = FontWeight.Bold, maxLines = 2, align = TextAlign.Center, lineHeight = 13f)
                            }
                        }
                    }
                }

                // ----- appearance -----
                Head("Appearance", Modifier.padding(top = 10.dp, bottom = 10.dp), size = 17.6f)
                Segmented(listOf("System", "Light", "Dark"), themeIdx, { app.S["theme"] = listOf("System", "Light", "Dark")[it] }, icons = listOf("smartphone", "sun", "moon"))

                // ----- info -----
                Head("Your info", Modifier.padding(top = 18.dp, bottom = 10.dp), size = 17.6f)
                Column(Modifier.fillMaxWidth().neu(RR(26), Neu.Soft).padding(horizontal = 16.dp, vertical = 6.dp)) {
                    InfoRow("smartphone", "Phone", "+91 98••• ••210", null)
                    InfoRow("mail", "Email", me.email, "Verified")
                }

                // ----- privacy -----
                Head("Privacy · who can see", Modifier.padding(top = 18.dp, bottom = 10.dp), size = 17.6f)
                Column(Modifier.fillMaxWidth().neu(RR(26), Neu.Soft).padding(horizontal = 16.dp, vertical = 6.dp)) {
                    PrivRow("image", "Profile photo", "pPhoto", app)
                    PrivRow("pencil", "About", "pAbout", app)
                    PrivRow("eye", "Last seen & online", "pSeen", app)
                }

                // ----- account -----
                Head("Account", Modifier.padding(top = 18.dp, bottom = 10.dp), size = 17.6f)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SheetBtn("Change password", {
                        app.sheet { dismiss ->
                            ConfirmSheet("Change password?", "We’ll email a reset link to ${me.email}.", "Send reset link", "key", { app.toast("Reset link sent", me.email, "✉") }, dismiss)
                        }
                    }, icon = "key")
                    SheetBtn("Log out", {
                        app.sheet { dismiss -> ConfirmSheet("Log out?", "You can log back in anytime.", "Log out", "logout", { app.logout() }, dismiss) }
                    }, icon = "logout")
                    SheetBtn("Delete account", {
                        app.sheet { dismiss ->
                            var txt by remember { mutableStateOf("") }
                            SheetTitle("Delete account?")
                            SheetText("This permanently removes your chats and profile. Type DELETE to confirm.")
                            Box(Modifier.fillMaxWidth().neu(RR(20), Neu.Inset).padding(horizontal = 16.dp, vertical = 13.dp)) {
                                CInput(txt, { txt = it }, Modifier.fillMaxWidth(), placeholder = "DELETE", caps = KeyboardCapitalization.Characters)
                            }
                            Spacer(Modifier.height(12.dp))
                            PrimaryBtn("Delete forever", { dismiss(); app.toast("Account deleted", "", "🗑️"); app.logout() }, enabled = txt == "DELETE", danger = true)
                            Spacer(Modifier.height(10.dp))
                            SheetBtn("Cancel", dismiss)
                        }
                    }, icon = "trash", danger = true)
                }
            }
        }
    }
}

private fun privacyOverview(app: AppState) {
    app.sheet { dismiss ->
        SheetTitle("Privacy")
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SheetBtn("Profile photo · ${app.S.s("pPhoto")}", { privacySheet(app, "pPhoto", "Profile photo") }, icon = "image")
            SheetBtn("About · ${app.S.s("pAbout")}", { privacySheet(app, "pAbout", "About") }, icon = "pencil")
            SheetBtn("Last seen & online · ${app.S.s("pSeen")}", { privacySheet(app, "pSeen", "Last seen & online") }, icon = "eye")
            SheetBtn("More privacy settings", { dismiss(); app.settingsStack.clear(); app.settingsStack.add("privacy"); app.settingsOpen = true }, icon = "shield")
        }
    }
}

@Composable
private fun InfoRow(icon: String, label: String, value: String, chip: String?) {
    val pal = LocalPal.current
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        ZIcon(icon, size = 20.dp, tint = pal.mu)
        Column(Modifier.weight(1f)) {
            Txt(label, size = 12f, color = pal.mu)
            Txt(value, weight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (chip != null) Row(Modifier.background(pal.b2.compositeOver(pal.cd), RoundedFull).padding(horizontal = 10.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            ZIcon("check", size = 12.dp, tint = DarkGreen, sw = 2.8f); Spacer(Modifier.width(4.dp)); Txt(chip, size = 11.5f, color = DarkGreen, weight = FontWeight.ExtraBold)
        }
    }
}

@Composable
private fun PrivRow(icon: String, label: String, key: String, app: AppState) {
    val pal = LocalPal.current
    Row(
        Modifier.fillMaxWidth().plainTap({ privacySheet(app, key, label) }).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ZIcon(icon, size = 20.dp, tint = pal.mu)
        Txt(label, Modifier.weight(1f), weight = FontWeight.Bold)
        Txt(app.S.s(key), size = 13f, color = pal.mu)
        ZIcon("chev", size = 16.dp, tint = pal.mu)
    }
}

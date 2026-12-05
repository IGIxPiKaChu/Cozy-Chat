@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.cozychat

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import java.util.Locale

private val UpdRed = Color(0xFFFF5A5F)

private fun uMb(b: Long) = String.format(Locale.US, "%.1f", b / 1048576.0)
private fun uSpeed(bps: Double) =
    if (bps >= 1048576.0) String.format(Locale.US, "%.1f MB/s", bps / 1048576.0) else String.format(Locale.US, "%d KB/s", (bps / 1024.0).toInt())

private fun uEta(sec: Long): String =
    if (sec >= 3600) "${sec / 3600}:${((sec % 3600) / 60).toString().padStart(2, '0')}:${(sec % 60).toString().padStart(2, '0')}"
    else "${sec / 60}:${(sec % 60).toString().padStart(2, '0')}"

@Composable
private fun UT(
    text: String, size: Float = 15f, color: Color = LocalSP.current.tx, weight: FontWeight = FontWeight.Normal,
    modifier: Modifier = Modifier, align: TextAlign? = null
) = Txt(text, modifier, size, weight, color, FontFamily.Default, align = align)

@Composable
private fun UBtn(text: String, kind: Int, onClick: () -> Unit) {
    val sp = LocalSP.current
    val bg = when (kind) { 0 -> sp.ac; 2 -> lerp(sp.cd, UpdRed, 0.16f); else -> sp.c2 }
    val fg = when (kind) { 0 -> sp.on; 2 -> UpdRed; else -> sp.tx }
    Box(
        Modifier.fillMaxWidth().tap(onClick).background(bg, RR(14)).padding(horizontal = 18.dp, vertical = 13.dp),
        contentAlignment = Alignment.Center
    ) { UT(text, 15f, fg, FontWeight.Bold) }
}

@Composable
private fun USpinner() {
    val sp = LocalSP.current
    val t = rememberInfiniteTransition(label = "uspin")
    val r by t.animateFloat(0f, 360f, infiniteRepeatable(tween(800, easing = LinearEasing)), label = "ur")
    Canvas(Modifier.size(30.dp)) {
        val w = 4.dp.toPx()
        drawCircle(sp.c2, radius = (size.minDimension - w) / 2f, style = Stroke(w))
        rotate(r) {
            drawArc(sp.ac, 0f, 90f, false, Offset(w / 2f, w / 2f), Size(size.width - w, size.height - w), style = Stroke(w, cap = StrokeCap.Round))
        }
    }
}

@Composable
private fun USwitch(on: Boolean) {
    val sp = LocalSP.current
    val x by animateDpAsState(if (on) 23.dp else 3.dp, tween(200), label = "usw")
    Box(Modifier.size(48.dp, 28.dp).background(if (on) sp.ac else sp.c2, RoundedFull)) {
        Box(Modifier.offset(x, 3.dp).size(22.dp).background(Color.White, CircleShape))
    }
}

/** Progress seekbar: filled track + round thumb + % bubble that follows the thumb. */
@Composable
private fun USeek(frac: Float, paused: Boolean) {
    val sp = LocalSP.current
    val f by animateFloatAsState(frac.coerceIn(0f, 1f), tween(250, easing = LinearEasing), label = "useek")
    val t = rememberInfiniteTransition(label = "ustripe")
    val off by t.animateFloat(0f, 20f, infiniteRepeatable(tween(700, easing = LinearEasing)), label = "uoff")
    BoxWithConstraints(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 30.dp, bottom = 18.dp)) {
        val w = maxWidth
        Box(Modifier.fillMaxWidth().height(10.dp).background(sp.c2, RoundedFull)) {
            Box(
                Modifier.fillMaxWidth(f).fillMaxHeight().clip(RoundedFull)
                    .background(Brush.horizontalGradient(listOf(sp.ac, lerp(sp.ac, Color(0xFFFF6EA8), 0.8f))))
                    .drawWithContent {
                        drawContent()
                        if (!paused) {
                            val step = 20.dp.toPx()
                            var x = -step + off.dp.toPx()
                            while (x < this.size.width + step) {
                                drawLine(Color(0x47FFFFFF), Offset(x, this.size.height), Offset(x + this.size.height, 0f), 8.dp.toPx())
                                x += step
                            }
                        }
                    }
            )
            // % bubble
            Box(Modifier.offset(x = w * f - 30.dp, y = (-32).dp).requiredWidth(60.dp), contentAlignment = Alignment.Center) {
                UT("${(f * 100).toInt()}%", 11f, sp.bg, FontWeight.ExtraBold, Modifier.background(sp.tx, RR(8)).padding(horizontal = 7.dp, vertical = 2.dp))
            }
            // thumb
            Box(
                Modifier.offset(x = w * f - 11.dp, y = (-6).dp).size(22.dp)
                    .background(Color.White, CircleShape).border(4.dp, sp.ac, CircleShape)
            )
        }
    }
}

@Composable
private fun RowScope.UStat(label: String, value: String) {
    val sp = LocalSP.current
    Column(Modifier.weight(1f).background(sp.c2, RR(14)).padding(horizontal = 6.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        UT(label, 11.5f, sp.mu)
        UT(value, 15f, sp.tx, FontWeight.Bold, Modifier, TextAlign.Center)
    }
}

@Composable
private fun UToggleRow(emoji: String, hue: Float, title: String, sub: String, on: Boolean, onToggle: () -> Unit) {
    val sp = LocalSP.current
    Box(Modifier.fillMaxWidth().height(1.dp).background(sp.ln))
    Row(
        Modifier.fillMaxWidth().heightIn(min = 54.dp).plainTap(onToggle).padding(horizontal = 14.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(36.dp).background(Color.hsl(hue, 0.9f, 0.82f), RR(11)), contentAlignment = Alignment.Center) { EmojiIcon(emoji, 20.dp, Ink) }
        Column(Modifier.weight(1f)) {
            UT(title, 15f, sp.tx, FontWeight.SemiBold)
            if (sub.isNotEmpty()) UT(sub, 12.5f, sp.mu)
        }
        USwitch(on)
    }
}

/** The whole "App update" block of the Help & about page (card + 3 option rows). */
@Composable
fun UpdateSection(app: AppState) {
    val sp = LocalSP.current
    val u = remember { Updater.get(app) }
    val ph = u.phase
    val ver = Updater.currentVersion(app.ctx)
    val head = when (ph) {
        "checking" -> Triple("🔍", "Checking…", "Looking for a new version")
        "avail" -> Triple("🎁", "Update available", "Cozy Chat ${u.latest} · ${uMb(u.total)} MB")
        "dl" -> Triple(if (u.paused) "⏸" else "⬇️", if (u.paused) "Download paused" else "Downloading update", "Cozy Chat ${u.latest}")
        "verify" -> Triple("🔐", "Verifying…", "Almost there")
        "ready" -> Triple("✅", "Ready to install", "Cozy Chat ${u.latest}")
        "installing" -> Triple("⚙️", "Installing…", "Don’t close the app")
        else -> Triple("🔄", "App update", "You’re up to date · v$ver")
    }

    Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 16.dp, bottom = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(46.dp).background(lerp(sp.cd, sp.ac, 0.26f), RR(14)), contentAlignment = Alignment.Center) { Txt(head.first, size = 24f) }
            Column(Modifier.weight(1f)) {
                UT(head.second, 16.5f, sp.tx, FontWeight.Bold)
                UT(head.third, 12.5f, sp.mu)
            }
            if (ph == "avail") UT("NEW", 11f, sp.on, FontWeight.ExtraBold, Modifier.background(sp.ac, RoundedFull).padding(horizontal = 9.dp, vertical = 3.dp))
        }
        Spacer(Modifier.height(14.dp))

        when (ph) {
            "checking" -> Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                USpinner(); UT("Looking for a new version…", 13f, sp.mu)
            }
            "avail" -> {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    (if (u.notes.isEmpty()) listOf("Bug fixes and improvements") else u.notes).forEach { n ->
                        Row { UT("•  ", 13.5f, sp.ac, FontWeight.Bold); UT(n, 13.5f) }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.weight(1f)) { UBtn("Later", 1) { u.dismiss() } }
                    Box(Modifier.weight(1f)) { UBtn("Update now", 0) { u.download() } }
                }
            }
            "dl" -> {
                val frac = if (u.total > 0) (u.done.toFloat() / u.total.toFloat()).coerceIn(0f, 1f) else 0f
                val pct = (frac * 100).toInt()
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.Bottom) {
                        UT("$pct", 44f, sp.tx, FontWeight.ExtraBold)
                        UT("%", 22f, sp.tx, FontWeight.Bold, Modifier.padding(bottom = 6.dp))
                    }
                    UT("${uMb(u.done)} of ${uMb(u.total)} MB", 13f, sp.mu)
                }
                USeek(frac, u.paused)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    UStat("⚡ Speed", if (u.paused) "Paused" else uSpeed(u.speed))
                    UStat("⏱ Time left", if (u.paused || u.speed < 1.0) "—" else uEta(((u.total - u.done) / u.speed).toLong() + 1))
                    UStat("📦 Size", "${uMb(u.total)} MB")
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.weight(1f)) { UBtn("Cancel", 2) { u.cancel() } }
                    Box(Modifier.weight(1f)) { UBtn(if (u.paused) "Resume" else "Pause", 1) { if (u.paused) u.resume() else u.pause() } }
                }
            }
            "verify" -> Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                USpinner(); UT("Verifying download…", 13f, sp.mu)
            }
            "ready" -> {
                Column(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.size(54.dp).background(Color(0xFF2ECC71), CircleShape), contentAlignment = Alignment.Center) {
                        ZIcon("check", size = 30.dp, tint = Color.White, sw = 2.8f)
                    }
                    UT("Download complete. Install to finish updating.", 13f, sp.mu, align = TextAlign.Center)
                }
                UBtn("Install & restart", 0) { u.install() }
            }
            "installing" -> Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                IndeterminateBar(true)
                UT("Installing ${u.latest}… please don’t close the app", 13f, sp.mu, align = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
            else -> {
                UT("Last checked: ${u.lastChecked}", 12.5f, sp.mu)
                Spacer(Modifier.height(12.dp))
                UBtn("Check for updates", 0) { u.check() }
            }
        }
        if (u.error.isNotEmpty()) UT(u.error, 12.8f, UpdRed, FontWeight.SemiBold, Modifier.padding(top = 10.dp))
    }

    UToggleRow("📶", 200f, "Download on Wi-Fi only", "", u.wifiOnly) { u.updateWifiOnly(!u.wifiOnly) }
    UToggleRow("🔔", 140f, "Notify me about updates", "Show a banner when one is ready", u.notify) { u.updateNotify(!u.notify) }
    UToggleRow("🔁", 40f, "Auto-download", "Download in the background on Wi-Fi", u.auto) { u.updateAuto(!u.auto) }
}

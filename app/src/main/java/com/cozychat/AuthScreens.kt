@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.cozychat

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Opens the system photo picker and stores the chosen picture as the profile photo. */
@Composable
fun rememberPhotoPicker(): () -> Unit {
    val app = LocalApp.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) app.setPhotoFromUri(uri)
    }
    return { launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
}

private fun strength(p: String): Pair<List<Boolean>, Int> {
    val r = listOf(p.length >= 8, p.any { it.isDigit() }, p.any { it.isUpperCase() }, p.any { !it.isLetterOrDigit() })
    return r to r.count { it }
}

private val StrengthLabels = listOf("Too weak", "Weak", "Fair", "Good", "Strong")
private val StrengthColors = listOf(Color.Transparent, Red, Color(0xFFFF9B3D), Color(0xFF9BD23C), Green)

// ---------- Small building blocks ----------
@Composable
private fun Steps(n: Int, i: Int, modifier: Modifier = Modifier) {
    val pal = LocalPal.current
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        for (j in 0 until n) {
            val w = if (j == i) 2f else 1f
            Box(
                Modifier.weight(w).height(8.dp)
                    .neu(RoundedFull, if (j == i) Neu.Flat else Neu.Inset, fill = if (j < i) Green else pal.c2, brush = if (j == i) pal.g else null)
            )
        }
    }
}

@Composable
private fun AuthTop(onBack: (() -> Unit)?, n: Int, i: Int) {
    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) RoundBtn("back", onBack, size = 42.dp, radius = 16.dp, iconSize = 22.dp)
        else Spacer(Modifier.size(42.dp))
        Steps(n, i, Modifier.weight(1f))
    }
}

@Composable
private fun Hero(emoji: String) {
    val t = rememberInfiniteTransition(label = "hero")
    val y by t.animateFloat(0f, -10f, infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "hy")
    val r by t.animateFloat(-3f, 3f, infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "hr")
    Txt(emoji, Modifier.padding(top = 14.dp, bottom = 6.dp).graphicsLayer { translationY = y * density; rotationZ = r }, size = 54f)
}

@Composable
private fun TitleBlock(title: String, sub: String, center: Boolean = false) {
    val pal = LocalPal.current
    Head(title, Modifier.fillMaxWidth().padding(top = 4.dp), size = 28.8f, align = if (center) TextAlign.Center else null)
    if (sub.isNotEmpty()) Txt(sub, Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 10.dp), color = pal.mu, align = if (center) TextAlign.Center else null)
}

@Composable
private fun AuthPage(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().statusBarsPadding().imePadding().verticalScroll(rememberScrollState())
            .padding(start = 22.dp, end = 22.dp, top = 14.dp, bottom = 28.dp).navigationBarsPadding(),
        content = content
    )
}

@Composable
private fun CheckRow(checked: Boolean, label: String, onChange: (Boolean) -> Unit) {
    val pal = LocalPal.current
    Row(Modifier.fillMaxWidth().padding(top = 14.dp, start = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            Modifier.size(26.dp).tap({ onChange(!checked) }).neu(RR(9), if (checked) Neu.Flat else Neu.Inset, fill = pal.c2, brush = if (checked) pal.g else null),
            contentAlignment = Alignment.Center
        ) { if (checked) ZIcon("check", size = 16.dp, tint = pal.on, sw = 3f) }
        Txt(label, Modifier.weight(1f).plainTap({ onChange(!checked) }), size = 13.6f, color = pal.mu)
    }
}

/** Password + strength meter + rules + confirm + match message. */
@Composable
private fun PasswordBlock(pw: String, cf: String, onPw: (String) -> Unit, onCf: (String) -> Unit, onDone: () -> Unit = {}) {
    val pal = LocalPal.current
    val (rules, n) = strength(pw)
    CField("Password", pw, onPw, placeholder = "Create a password", password = true, ime = ImeAction.Next)
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 12.dp, bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (i in 0 until 4) {
            Box(Modifier.weight(1f).height(8.dp).neu(RoundedFull, if (i < n) Neu.Flat else Neu.Inset, fill = if (i < n) StrengthColors[n] else pal.c2))
        }
    }
    Txt(if (pw.isEmpty()) "" else StrengthLabels[n], Modifier.padding(start = 6.dp).heightIn(min = 18.dp), size = 12.5f, weight = FontWeight.ExtraBold, color = pal.mu)
    val names = listOf("8+ characters", "A number", "An uppercase letter", "A symbol (!@#)")
    Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (row in 0 until 2) {
            Row(Modifier.fillMaxWidth()) {
                for (col in 0 until 2) {
                    val i = row * 2 + col
                    val state = if (pw.isEmpty()) 0 else if (rules[i]) 1 else 2
                    val c = if (state == 1) DarkGreen else if (state == 2) Red else pal.mu
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        ZIcon(if (state == 1) "check" else if (state == 2) "x" else "circle", size = 15.dp, tint = c, sw = 2f)
                        Spacer(Modifier.width(7.dp))
                        Txt(names[i], size = 13.1f, color = c)
                    }
                }
            }
        }
    }
    CField("Confirm password", cf, onCf, placeholder = "Repeat password", password = true, ime = ImeAction.Done, onAction = onDone)
    val m = if (cf.isEmpty()) 0 else if (pw == cf) 1 else 2
    Txt(
        if (m == 1) "✔  Passwords match" else if (m == 2) "✖  Passwords don’t match" else "",
        Modifier.padding(start = 8.dp, top = 2.dp).heightIn(min = 20.dp), size = 12.8f, weight = FontWeight.ExtraBold,
        color = if (m == 1) DarkGreen else Red
    )
}

private fun pwOk(pw: String, cf: String) = strength(pw).second >= 3 && pw.length >= 8 && pw == cf

// ---------- Animated verification mark ----------
@Composable
private fun StatusMark(state: String) {
    val pal = LocalPal.current
    val prog = remember { Animatable(0f) }
    LaunchedEffect(state) {
        prog.snapTo(0f)
        if (state != "chk") prog.animateTo(1f, tween(if (state == "yes") 1000 else 800, easing = LinearEasing))
    }
    val t = rememberInfiniteTransition(label = "spin")
    val rot by t.animateFloat(0f, 360f, infiniteRepeatable(tween(800, easing = LinearEasing)), label = "rot")
    Canvas(Modifier.size(96.dp)) {
        val s = size.width / 52f
        val sw = 3.5f * s
        if (state == "chk") {
            drawCircle(pal.c2, size.width * 0.33f, center, style = Stroke(7f * density))
            rotate(rot) {
                drawArc(
                    pal.ac, 0f, 90f, false,
                    Offset(size.width * 0.17f, size.height * 0.17f), Size(size.width * 0.66f, size.height * 0.66f),
                    style = Stroke(7f * density, cap = StrokeCap.Round)
                )
            }
        } else {
            val col = if (state == "yes") Green else Red
            val p = prog.value
            val circleP = (p / 0.6f).coerceIn(0f, 1f)
            drawArc(col, -90f, 360f * circleP, false, Offset(2f * s, 2f * s), Size(48f * s, 48f * s), style = Stroke(sw, cap = StrokeCap.Round))
            val lp = ((p - 0.5f) / 0.5f).coerceIn(0f, 1f)
            if (lp > 0f) {
                val path = Path()
                if (state == "yes") {
                    val a = Offset(14f * s, 27f * s); val b = Offset(22f * s, 35f * s); val c = Offset(38f * s, 18f * s)
                    path.moveTo(a.x, a.y)
                    if (lp <= 0.33f) { val q = lp / 0.33f; path.lineTo(a.x + (b.x - a.x) * q, a.y + (b.y - a.y) * q) }
                    else { path.lineTo(b.x, b.y); val q = (lp - 0.33f) / 0.67f; path.lineTo(b.x + (c.x - b.x) * q, b.y + (c.y - b.y) * q) }
                    drawPath(path, col, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
                } else {
                    val q1 = (lp / 0.5f).coerceIn(0f, 1f); val q2 = ((lp - 0.5f) / 0.5f).coerceIn(0f, 1f)
                    drawLine(col, Offset(17f * s, 17f * s), Offset((17f + 18f * q1) * s, (17f + 18f * q1) * s), sw, StrokeCap.Round)
                    if (q2 > 0f) drawLine(col, Offset(35f * s, 17f * s), Offset((35f - 18f * q2) * s, (17f + 18f * q2) * s), sw, StrokeCap.Round)
                }
            }
        }
    }
}

@Composable
private fun BigCheck() {
    val prog = remember { Animatable(0f) }
    LaunchedEffect(Unit) { prog.animateTo(1f, tween(1000, easing = LinearEasing)) }
    Canvas(Modifier.size(110.dp)) {
        val s = size.width / 52f
        val p = prog.value
        drawArc(Green, -90f, 360f * (p / 0.6f).coerceIn(0f, 1f), false, Offset(2f * s, 2f * s), Size(48f * s, 48f * s), style = Stroke(3.5f * s, cap = StrokeCap.Round))
        val lp = ((p - 0.5f) / 0.5f).coerceIn(0f, 1f)
        if (lp > 0f) {
            val a = Offset(14f * s, 27f * s); val b = Offset(22f * s, 35f * s); val c = Offset(38f * s, 18f * s)
            val path = Path(); path.moveTo(a.x, a.y)
            if (lp <= 0.33f) { val q = lp / 0.33f; path.lineTo(a.x + (b.x - a.x) * q, a.y + (b.y - a.y) * q) }
            else { path.lineTo(b.x, b.y); val q = (lp - 0.33f) / 0.67f; path.lineTo(b.x + (c.x - b.x) * q, b.y + (c.y - b.y) * q) }
            drawPath(path, Green, style = Stroke(3.5f * s, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

// ---------- The flow ----------
@Composable
fun AuthFlow() {
    val app = LocalApp.current
    val pal = LocalPal.current
    val key = app.authKey
    var step by remember(key) { mutableStateOf("splash") }
    var goingBack by remember(key) { mutableStateOf(false) }
    val hist = remember(key) { mutableStateListOf<String>() }
    var mode by remember(key) { mutableStateOf("reg") }
    var email by remember(key) { mutableStateOf("") }
    var uname by remember(key) { mutableStateOf("") }
    var emoIdx by remember(key) { mutableStateOf(0) }
    var gradIdx by remember(key) { mutableStateOf(0) }
    var pName by remember(key) { mutableStateOf("") }
    var pAbout by remember(key) { mutableStateOf("") }
    var verified by remember(key) { mutableStateOf(false) }
    var npw by remember(key) { mutableStateOf("") }
    var ncf by remember(key) { mutableStateOf("") }

    fun show(s: String, back: Boolean = false) { goingBack = back; step = s }
    fun go(n: String) { if (step != "login" && step != "splash") hist.add(step); show(n); if (n == "login") hist.clear() }
    fun back() { val p = if (hist.isNotEmpty()) hist.removeAt(hist.lastIndex) else "login"; show(p, true) }

    LaunchedEffect(key) { delay(2600); if (step == "splash") show("login") }
    BackHandler(enabled = step != "splash" && step != "login") { back() }

    Box(Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = step,
            transitionSpec = {
                (slideInHorizontally(tween(450)) { w -> if (goingBack) -w / 8 else w / 8 } + fadeIn(tween(300))) togetherWith
                    (slideOutHorizontally(tween(250)) { w -> if (goingBack) w / 8 else -w / 8 } + fadeOut(tween(200)))
            },
            label = "auth"
        ) { s ->
            when (s) {
                "splash" -> SplashStep()
                "login" -> LoginStep(
                    onForgot = { mode = "fp"; go("fp1") },
                    onCreate = { mode = "reg"; go("reg") },
                    onLoggedIn = { mail -> if (mail.isNotEmpty()) app.saveMe(app.me.copy(email = mail)); app.login() }
                )
                "fp1" -> ForgotStep(email, onBack = { back() }, onSend = { m -> email = m; mode = "fp"; verified = false; go("ver") }, onLogin = { hist.clear(); show("login", true) })
                "ver" -> VerifyStep(
                    mode = mode, email = email, verified = verified, onVerified = { verified = it },
                    onBack = { back() },
                    onContinue = { if (mode == "fp") { go("fp3"); npw = ""; ncf = "" } else { hist.clear(); show("user") } }
                )
                "fp3" -> NewPasswordStep(npw, ncf, { npw = it }, { ncf = it }, onDone = { hist.clear(); show("fpok") })
                "fpok" -> FpOkStep(onLogin = { hist.clear(); show("login", true) })
                "reg" -> RegisterStep(email, { email = it }, onBack = { back() }, onCreate = { m -> email = m; mode = "reg"; verified = false; go("ver") }, onLogin = { hist.clear(); show("login", true) })
                "user" -> UsernameStep(uname, { uname = it }, onContinue = { hist.clear(); hist.add("user"); show("prof") })
                "prof" -> ProfileSetupStep(
                    emoIdx, gradIdx, pName, pAbout, { emoIdx = it }, { gradIdx = it }, { pName = it }, { pAbout = it },
                    onBack = { back() },
                    onFinish = { show("done") }
                )
                else -> DoneStep(
                    name = pName, uname = uname, emoji = AvatarEmojis[emoIdx], grad = gradIdx,
                    onGo = {
                        app.saveMe(Me(pName.trim(), uname, pAbout.trim().ifEmpty { "Hey there! I’m using Cozy Chat 🌸" }, AvatarEmojis[emoIdx], gradIdx, email.ifEmpty { app.me.email }, "online"))
                        app.login()
                    }
                )
            }
        }
    }
}

@Composable
private fun SplashStep() {
    val pal = LocalPal.current
    val t = rememberInfiniteTransition(label = "splash")
    val y by t.animateFloat(0f, -10f, infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "sy")
    val spin by t.animateFloat(0f, 360f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "ss")
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, spring(0.55f, Spring.StiffnessLow)) }
    Column(Modifier.fillMaxSize().padding(bottom = 60.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(
            Modifier.graphicsLayer { translationY = y * density; scaleX = enter.value; scaleY = enter.value }
                .size(116.dp).neu(RR(40), brush = pal.g),
            contentAlignment = Alignment.Center
        ) { ZIcon("logo", size = 58.dp, tint = Color.White) }
        Head("Cozy Chat", Modifier.padding(top = 22.dp, bottom = 2.dp).alpha(enter.value), size = 36.8f)
        Txt("Soft, cozy conversations", color = pal.mu, modifier = Modifier.alpha(enter.value))
        Box(Modifier.padding(top = 34.dp).size(58.dp).rotate(spin)) {
            Box(Modifier.offset(22.dp, 0.dp).size(13.dp).background(pal.ac, CircleShape))
            Box(Modifier.offset(3.dp, 41.dp).size(13.dp).background(P5, CircleShape))
            Box(Modifier.offset(42.dp, 41.dp).size(13.dp).background(P3, CircleShape))
        }
    }
}

@Composable
private fun LoginStep(onForgot: () -> Unit, onCreate: () -> Unit, onLoggedIn: (String) -> Unit) {
    val app = LocalApp.current
    val pal = LocalPal.current
    val scope = rememberCoroutineScope()
    var em by remember { mutableStateOf("") }
    var pw by remember { mutableStateOf("") }
    var emErr by remember { mutableStateOf("") }
    var pwErr by remember { mutableStateOf("") }
    var shakeE by remember { mutableStateOf(0) }
    var shakeP by remember { mutableStateOf(0) }
    var phase by remember { mutableStateOf(0) } // 0 idle, 1 busy, 2 welcome
    fun submit() {
        if (phase != 0) return
        var ok = true
        if (!EmailRe.matches(em.trim())) { emErr = "Enter a valid email address"; shakeE++; ok = false }
        if (pw.length < 6) { pwErr = "Password must be at least 6 characters"; shakeP++; ok = false }
        if (!ok) { app.hapPattern(longArrayOf(0, 20, 40, 20)); return }
        phase = 1
        scope.launch {
            delay(1200); phase = 2; app.hap(30)
            delay(700); onLoggedIn(em.trim()); delay(800); phase = 0
        }
    }
    AuthPage {
        Hero("👋")
        TitleBlock("Welcome back", "Log in to keep chatting")
        CField("Email", em, { em = it; emErr = "" }, placeholder = "you@example.com", keyboard = KeyboardType.Email, error = emErr, shake = shakeE)
        CField("Password", pw, { pw = it; pwErr = "" }, placeholder = "Your password", password = true, ime = ImeAction.Done, onAction = { submit() }, error = pwErr, shake = shakeP)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { LinkBtn("Forgot password?", onForgot) }
        Box(Modifier.padding(top = 14.dp)) {
            if (phase == 2) {
                Row(
                    Modifier.fillMaxWidth().neu(RR(24), brush = pal.g).padding(16.dp),
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
                ) { ZIcon("check", size = 20.dp, tint = pal.on, sw = 2.6f); Spacer(Modifier.width(8.dp)); Head("Welcome back!", size = 16.8f, color = pal.on) }
            } else PrimaryBtn("Log in", { submit() }, busy = phase == 1)
        }
        Row(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 4.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Txt("New here? ", color = pal.mu); LinkBtn("Create account", onCreate)
        }
        Txt("Prototype: any valid email and a 6+ character password works", Modifier.fillMaxWidth().padding(vertical = 6.dp), size = 12f, color = pal.mu, align = TextAlign.Center)
    }
}

@Composable
private fun ForgotStep(initial: String, onBack: () -> Unit, onSend: (String) -> Unit, onLogin: () -> Unit) {
    val app = LocalApp.current
    val pal = LocalPal.current
    val scope = rememberCoroutineScope()
    var em by remember { mutableStateOf(initial) }
    var err by remember { mutableStateOf("") }
    var shake by remember { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    fun submit() {
        if (!EmailRe.matches(em.trim())) { err = "Enter a valid email address"; shake++; return }
        busy = true
        scope.launch { delay(1000); busy = false; onSend(em.trim()) }
    }
    AuthPage {
        AuthTop(onBack, 3, 0)
        Hero("🔑")
        TitleBlock("Forgot password?", "Enter your email and we’ll send you a link to reset it.")
        CField("Email", em, { em = it; err = "" }, placeholder = "you@example.com", keyboard = KeyboardType.Email, ime = ImeAction.Done, onAction = { submit() }, error = err, shake = shake)
        Box(Modifier.padding(top = 14.dp)) { PrimaryBtn("Send reset link", { submit() }, busy = busy) }
        Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.Center) { LinkBtn("Back to login", onLogin) }
    }
}

@Composable
private fun VerifyStep(
    mode: String, email: String, verified: Boolean, onVerified: (Boolean) -> Unit,
    onBack: () -> Unit, onContinue: () -> Unit
) {
    val app = LocalApp.current
    val pal = LocalPal.current
    val scope = rememberCoroutineScope()
    val fp = mode == "fp"
    var vs by remember { mutableStateOf("chk") }
    var stamp by remember { mutableStateOf("") }
    var cdKey by remember { mutableStateOf(0) }
    var cd by remember { mutableStateOf(30) }
    var nudge by remember { mutableStateOf(0) }
    var verifiedNow by remember { mutableStateOf(verified) }

    fun setV(s: String) {
        vs = s
        stamp = SimpleDateFormat("h:mm:ss a", Locale.getDefault()).format(Date())
        if (s == "yes") { app.burst(0.5f, 0.5f); app.hapPattern(longArrayOf(0, 30, 50, 30)) }
    }
    fun check(manual: Boolean) {
        if (vs == "yes") return
        if (manual || vs != "no") vs = "chk"
        scope.launch { delay(if (manual) 950 else 700); setV(if (verifiedNow) "yes" else "no") }
    }
    LaunchedEffect(Unit) { delay(400); if (vs == "chk") check(false) }
    LaunchedEffect(Unit) { while (vs != "yes") { delay(6000); check(false) } }
    LaunchedEffect(cdKey) { cd = 30; while (cd > 0) { delay(1000); cd-- } }

    val t = rememberInfiniteTransition(label = "env")
    val bob by t.animateFloat(0f, -10f, infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "eb")
    val spinRf by t.animateFloat(0f, 360f, infiniteRepeatable(tween(800, easing = LinearEasing)), label = "rf")
    val nudgeY by animateFloatAsState(if (nudge % 2 == 1) -6f else 0f, spring(0.3f), label = "nudge")

    AuthPage {
        AuthTop(onBack, if (fp) 3 else 4, 1)
        Box(
            Modifier.align(Alignment.CenterHorizontally).padding(top = 6.dp, bottom = 12.dp).offset(y = bob.dp)
                .size(112.dp).neu(RR(38), brush = Brush.linearGradient(listOf(P3, P4))),
            contentAlignment = Alignment.Center
        ) {
            Txt("📨", size = 57f)
            Txt("✨", Modifier.align(Alignment.TopEnd).offset(10.dp, (-8).dp), size = 24f)
        }
        TitleBlock(if (fp) "Check your email" else "Verify your email", "")
        Txt(
            "We sent ${if (fp) "a reset" else "a verification"} link to $email. Tap it, then come back here and refresh.",
            Modifier.fillMaxWidth().padding(bottom = 10.dp), color = pal.mu
        )
        Column(
            Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp).neu(RR(30)).padding(horizontal = 16.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            StatusMark(vs)
            Head(
                if (vs == "chk") "Checking…" else if (vs == "no") "Not verified yet" else "Email verified!", size = 20f,
                color = if (vs == "yes") DarkGreen else if (vs == "no") Red else pal.tx
            )
            Txt(
                when (vs) {
                    "chk" -> "Looking for your verification"
                    "no" -> "Open the email, tap the link, then refresh · checked $stamp"
                    else -> "You’re good to go · checked $stamp"
                }, color = pal.mu, size = 13f, align = TextAlign.Center
            )
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.offset(y = nudgeY.dp).size(58.dp).tap({ check(true) }).neu(RR(22)), contentAlignment = Alignment.Center) {
                ZIcon("refresh", Modifier.rotate(if (vs == "chk") spinRf else 0f), size = 24.dp)
            }
            Box(Modifier.weight(1f)) { PrimaryBtn("Continue", onContinue, enabled = vs == "yes") }
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            LinkBtn(if (cd > 0) "Resend in ${cd}s" else "Resend email", {
                if (cd == 0) { cdKey++; app.toast("Email sent again", "", "✉"); vs = "chk"; scope.launch { delay(800); vs = "no" } }
            }, enabled = cd == 0)
            LinkBtn("Change email", onBack)
        }
        Txt(
            "🧪 Demo: pretend I tapped the link in my email",
            Modifier.align(Alignment.CenterHorizontally).padding(top = 12.dp).tap({
                verifiedNow = true; onVerified(true); nudge++
                app.toast("Link tapped in your inbox", "now refresh", "✉")
            }).neu(RoundedFull, Neu.Inset).padding(horizontal = 16.dp, vertical = 8.dp),
            size = 12.5f, weight = FontWeight.ExtraBold, color = pal.mu
        )
    }
}

@Composable
private fun NewPasswordStep(pw: String, cf: String, onPw: (String) -> Unit, onCf: (String) -> Unit, onDone: () -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    AuthPage {
        AuthTop(null, 3, 2)
        Hero("🔒")
        TitleBlock("Set a new password", "Pick something strong you’ll remember.")
        PasswordBlock(pw, cf, onPw, onCf)
        Box(Modifier.padding(top = 14.dp)) {
            PrimaryBtn("Reset password", {
                busy = true
                scope.launch { delay(1100); busy = false; onDone(); app.burst(); app.hapPattern(longArrayOf(0, 30, 50, 30)) }
            }, enabled = pwOk(pw, cf), busy = busy)
        }
    }
}

@Composable
private fun FpOkStep(onLogin: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        BigCheck()
        Head("Password updated", Modifier.padding(top = 16.dp), size = 28.8f)
        Txt("You can now log in with your new password.", Modifier.padding(top = 4.dp, bottom = 14.dp), color = LocalPal.current.mu, align = TextAlign.Center)
        Box(Modifier.widthIn(max = 320.dp)) { PrimaryBtn("Back to login", onLogin) }
    }
}

@Composable
private fun RegisterStep(email: String, onEmail: (String) -> Unit, onBack: () -> Unit, onCreate: (String) -> Unit, onLogin: () -> Unit) {
    val pal = LocalPal.current
    val scope = rememberCoroutineScope()
    var pw by remember { mutableStateOf("") }
    var cf by remember { mutableStateOf("") }
    var tc by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf("") }
    var shake by remember { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    val ok = pwOk(pw, cf) && tc
    fun submit() {
        if (!ok) return
        if (!EmailRe.matches(email.trim())) { err = "Enter a valid email address"; shake++; return }
        busy = true
        scope.launch { delay(1100); busy = false; onCreate(email.trim()) }
    }
    AuthPage {
        AuthTop(onBack, 4, 0)
        Hero("✨")
        TitleBlock("Create account", "Join in a minute. We’ll verify your email first.")
        CField("Email", email, { onEmail(it); err = "" }, placeholder = "you@example.com", keyboard = KeyboardType.Email, error = err, shake = shake)
        PasswordBlock(pw, cf, { pw = it }, { cf = it }, onDone = { submit() })
        CheckRow(tc, "I agree to the Terms and Privacy Policy") { tc = it }
        Box(Modifier.padding(top = 14.dp)) { PrimaryBtn("Create account", { submit() }, enabled = ok, busy = busy) }
        Row(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 4.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Txt("Already have an account? ", color = pal.mu); LinkBtn("Log in", onLogin)
        }
    }
}

@Composable
private fun UsernameStep(uname: String, onUname: (String) -> Unit, onContinue: () -> Unit) {
    val pal = LocalPal.current
    var status by remember { mutableStateOf("idle") } // idle chk ok no
    var msg by remember { mutableStateOf("3–20 letters, numbers, dots or underscores") }
    var sugg by remember { mutableStateOf(listOf<String>()) }
    var input by remember { mutableStateOf(uname) }
    LaunchedEffect(input) {
        sugg = emptyList()
        if (input.isEmpty()) { status = "idle"; msg = "3–20 letters, numbers, dots or underscores"; return@LaunchedEffect }
        status = "chk"; msg = "Checking availability…"
        delay(650)
        if (input.length < 3) { status = "no"; msg = "At least 3 characters" }
        else if (input in TakenNames) {
            status = "no"; msg = "@$input is already taken"
            val r = { (Math.random() * 90 + 10).toInt() }
            sugg = listOf(input + r(), input + "_" + r(), "the.$input").filter { it.length <= 20 && it !in TakenNames }
        } else { status = "ok"; msg = "@$input is available"; onUname(input) }
    }
    AuthPage {
        AuthTop(null, 4, 2)
        Hero("🏷️")
        TitleBlock("Pick a username", "This is how friends will find you.")
        CField(
            "Username", input, { v -> input = v.lowercase().filter { it.isLetterOrDigit() && it.code < 128 || it == '.' || it == '_' } },
            placeholder = "yourname", prefix = "@", maxLen = 20, ime = ImeAction.Done, onAction = { if (status == "ok") onContinue() },
            labelExtra = "${input.length}/20",
            trailing = {
                Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                    when (status) {
                        "chk" -> BounceDots(pal.ac, 4.dp, 2.dp)
                        "ok" -> ZIcon("check", size = 20.dp, tint = DarkGreen, sw = 2.6f)
                        "no" -> ZIcon("x", size = 20.dp, tint = Red, sw = 2.6f)
                    }
                }
            }
        )
        Txt(msg, Modifier.padding(start = 8.dp, top = 4.dp).heightIn(min = 20.dp), size = 12.8f, weight = FontWeight.ExtraBold,
            color = if (status == "ok") DarkGreen else if (status == "no") Red else pal.mu)
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            sugg.forEach { s -> Txt("@$s", Modifier.tap({ input = s }).neu(RoundedFull).padding(horizontal = 14.dp, vertical = 7.dp), weight = FontWeight.ExtraBold, maxLines = 1) }
        }
        Box(Modifier.padding(top = 14.dp)) { PrimaryBtn("Continue", onContinue, enabled = status == "ok") }
    }
}

@Composable
private fun ProfileSetupStep(
    emoIdx: Int, gradIdx: Int, name: String, about: String,
    onEmo: (Int) -> Unit, onGrad: (Int) -> Unit, onName: (String) -> Unit, onAbout: (String) -> Unit,
    onBack: () -> Unit, onFinish: () -> Unit
) {
    val app = LocalApp.current
    val pal = LocalPal.current
    val scope = rememberCoroutineScope()
    val pick = rememberPhotoPicker()
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf("") }
    var shake by remember { mutableStateOf(0) }
    val pop = remember { Animatable(1f) }
    LaunchedEffect(emoIdx, gradIdx) { pop.snapTo(0.6f); pop.animateTo(1f, spring(0.4f, Spring.StiffnessMedium)) }
    fun finish() {
        if (name.trim().length < 2) { err = "Please enter your name"; shake++; return }
        busy = true
        scope.launch { delay(1100); busy = false; onFinish(); delay(400); app.burst(0.5f, 0.3f); app.hapPattern(longArrayOf(0, 30, 50, 30)) }
    }
    AuthPage {
        AuthTop(onBack, 4, 3)
        TitleBlock("Set up your profile", "Choose how you look in chats.")
        Box(Modifier.align(Alignment.CenterHorizontally).padding(top = 6.dp, bottom = 10.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value }) {
            Avatar(AvatarEmojis[emoIdx], gradIdx, size = 118.dp, photo = app.photo, brush = avatarBrush(gradIdx))
        }
        for (row in 0 until 2) {
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (col in 0 until 6) {
                    val i = row * 6 + col
                    Box(
                        Modifier.weight(1f).aspectRatio(1f).tap({ onEmo(i); app.hap(8) })
                            .neu(RR(16), if (i == emoIdx) Neu.Inset else Neu.Clay)
                            .then(if (i == emoIdx) Modifier.border(3.dp, pal.ac, RR(16)) else Modifier),
                        contentAlignment = Alignment.Center
                    ) { Txt(AvatarEmojis[i], size = 24f) }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.Center) {
            for (i in 0 until 6) {
                Box(
                    Modifier.padding(horizontal = 6.dp).size(38.dp).tap({ onGrad(i); app.hap(8) })
                        .background(avatarBrush(i), CircleShape).gloss(CircleShape)
                        .then(if (i == gradIdx) Modifier.border(3.dp, pal.ac, CircleShape) else Modifier)
                )
            }
        }
        GhostBtn("Upload a photo instead", pick, icon = "camera")
        CField("Display name", name, { onName(it); err = "" }, placeholder = "Your name", maxLen = 24, error = err, shake = shake, caps = KeyboardCapitalization.Words)
        CField("About", about, onAbout, placeholder = "Hey there! I’m using Cozy Chat", maxLen = 60, labelExtra = "${about.length}/60", ime = ImeAction.Done, onAction = { finish() })
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AboutChips.forEach { a -> Txt(a, Modifier.tap({ onAbout(a) }).neu(RoundedFull).padding(horizontal = 12.dp, vertical = 6.dp), size = 12.8f, weight = FontWeight.Bold, maxLines = 1) }
        }
        Box(Modifier.padding(top = 14.dp)) { PrimaryBtn("Finish", { finish() }, enabled = name.trim().length >= 2, busy = busy) }
    }
}

@Composable
private fun DoneStep(name: String, uname: String, emoji: String, grad: Int, onGo: () -> Unit) {
    val app = LocalApp.current
    val pal = LocalPal.current
    Column(Modifier.fillMaxSize().padding(horizontal = 22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Avatar(emoji, grad, size = 118.dp, photo = app.photo)
        Head("You’re all set, ${name.trim().split(" ").firstOrNull().orEmpty()}!", Modifier.padding(top = 14.dp), size = 28.8f, align = TextAlign.Center)
        Txt("@$uname", Modifier.padding(top = 4.dp), color = pal.mu)
        Txt("Your account is ready. Time to start chatting!", Modifier.padding(top = 4.dp, bottom = 16.dp), color = pal.mu, align = TextAlign.Center)
        Box(Modifier.widthIn(max = 320.dp)) { PrimaryBtn("Start chatting", onGo) }
    }
}

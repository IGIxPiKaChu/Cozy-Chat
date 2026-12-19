@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.cozychat

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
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
    val active = Brush.linearGradient(listOf(Color(0xFFFFD45E), Color(0xFFFFA05F), Color(0xFFFF7F9A)))
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
        for (j in 0 until n) {
            Box(Modifier.weight(1f).height(8.dp).clip(RoundedFull)
                .then(if (j <= i) Modifier.background(active) else Modifier.background(if (pal.dark) pal.c2 else Color(0xFFD9CADD))))
        }
    }
}

@Composable
private fun AuthTop(onBack: (() -> Unit)?, n: Int, i: Int) {
    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) RoundBtn("back", onBack, size = 40.dp, radius = 50.dp, iconSize = 21.dp)
        else Spacer(Modifier.size(40.dp))
        Steps(n, i, Modifier.weight(1f))
    }
}

@Composable
private fun BrandFlower(size: Dp = 92.dp, modifier: Modifier = Modifier) {
    val pal = LocalPal.current
    Box(modifier.size(size + 16.dp).padding(5.dp)
        .border(2.dp, Color.White.copy(alpha = if (pal.dark) 0.55f else 0.92f), CircleShape)
        .padding(5.dp).border(1.dp, Color.White.copy(alpha = 0.7f), CircleShape).padding(5.dp)
        .background(Brush.linearGradient(listOf(Color(0xFFFFD86D), Color(0xFFFFA16F), Color(0xFFFF8E9A))), CircleShape),
        contentAlignment = Alignment.Center) {
        Txt("🌸", size = size.value * 0.53f)
    }
}

@Composable
private fun AuthAtmosphere() {
    val pal = LocalPal.current
    Box(Modifier.fillMaxSize().background(
        if (pal.dark) Brush.linearGradient(listOf(pal.bg, pal.cd, pal.bg))
        else Brush.linearGradient(listOf(Color(0xFFE9E5FF), Color(0xFFFFE5DE), Color(0xFFE2DEFF)))
    ).drawWithCache {
        onDrawBehind {
            if (!pal.dark) {
                drawCircle(Color(0x55FFFFFF), size.width * 0.34f, Offset(size.width * 0.92f, size.height * 0.20f))
                drawCircle(Color(0x44FFC2A9), size.width * 0.28f, Offset(size.width * 0.05f, size.height * 0.82f))
                drawCircle(Color(0x33BCA8FF), size.width * 0.24f, Offset(size.width * 0.98f, size.height * 0.88f))
                val star = Color.White.copy(alpha = 0.66f)
                drawCircle(star, 2.2.dp.toPx(), Offset(size.width * 0.10f, size.height * 0.18f))
                drawCircle(star, 1.5.dp.toPx(), Offset(size.width * 0.87f, size.height * 0.70f))
            }
        }
    })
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
    Head(title, Modifier.fillMaxWidth().padding(top = 4.dp), size = 28.8f,
        align = if (center) TextAlign.Center else null)
    if (sub.isNotEmpty()) Txt(sub, Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 10.dp),
        color = pal.mu, align = if (center) TextAlign.Center else null, size = 14.5f)
}

@Composable
private fun AuthPage(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().statusBarsPadding().imePadding().verticalScroll(rememberScrollState())
            .padding(start = 22.dp, end = 22.dp, top = 10.dp, bottom = 24.dp).navigationBarsPadding(),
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
private fun PasswordBlock(pw: String, cf: String, onPw: (String) -> Unit, onCf: (String) -> Unit,
                          onDone: () -> Unit = {}, authStyle: Boolean = false) {
    val pal = LocalPal.current
    val (rules, n) = strength(pw)
    CField("Password", pw, onPw, placeholder = "Create a password", password = true, ime = ImeAction.Next,
        authStyle = authStyle, leadingIcon = if (authStyle) "lock" else null)
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 12.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (i in 0 until 4) {
            Box(Modifier.weight(1f).height(7.dp).clip(RoundedFull)
                .background(if (i < n) Brush.linearGradient(listOf(Color(0xFFFFD45E), Color(0xFFFF8E9A))) else Brush.linearGradient(listOf(pal.c2, pal.c2))))
        }
    }
    Spacer(Modifier.height(4.dp))
    val names = listOf("8+ characters", "A number", "An uppercase letter", "A symbol (!@#)")
    Column(Modifier.padding(top = 8.dp, bottom = 2.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        for (row in 0 until 2) {
            Row(Modifier.fillMaxWidth()) {
                for (col in 0 until 2) {
                    val index = row * 2 + col
                    val passed = rules[index]
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(17.dp).background(if (passed) Color(0xFFFF967E) else Color.Transparent, CircleShape)
                            .border(1.dp, if (passed) Color(0xFFFF967E) else pal.sd.copy(alpha = 0.5f), CircleShape),
                            contentAlignment = Alignment.Center) {
                            if (passed) ZIcon("check", size = 11.dp, tint = Color.White, sw = 2.5f)
                        }
                        Spacer(Modifier.width(6.dp))
                        Txt(names[index], size = 12.3f, color = pal.mu)
                    }
                }
            }
        }
    }
    CField("Confirm password", cf, onCf, placeholder = "Repeat password", password = true, ime = ImeAction.Done,
        onAction = onDone, authStyle = authStyle, leadingIcon = if (authStyle) "lock" else null)
    val m = if (cf.isEmpty()) 0 else if (pw == cf) 1 else 2
    Txt(if (m == 1) "✔  Passwords match" else if (m == 2) "✖  Passwords don’t match" else "",
        Modifier.padding(start = 8.dp, top = 2.dp).heightIn(min = 18.dp), size = 12f,
        weight = FontWeight.Bold, color = if (m == 1) DarkGreen else Red)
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
        AuthAtmosphere()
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
private fun SocialAuthButton(label: String, symbol: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val pal = LocalPal.current
    Row(modifier.tap(onClick).neu(RR(15), Neu.Soft, fill = if (pal.dark) pal.cd else Color.White)
        .border(1.dp, pal.sd.copy(alpha = 0.18f), RR(15)).padding(horizontal = 8.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Head(symbol, size = 19f, color = if (symbol == "G") Color(0xFF4285F4) else pal.tx)
        Spacer(Modifier.width(7.dp))
        Txt(label, size = 11.8f, weight = FontWeight.Bold, maxLines = 1)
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
    var phase by remember { mutableStateOf(0) }
    fun submit() {
        if (phase != 0) return
        var ok = true
        if (!EmailRe.matches(em.trim())) { emErr = "Enter a valid email address"; shakeE++; ok = false }
        if (pw.length < 6) { pwErr = "Password must be at least 6 characters"; shakeP++; ok = false }
        if (!ok) { app.hapPattern(longArrayOf(0, 20, 40, 20)); return }
        phase = 1
        scope.launch { delay(1000); phase = 2; app.hap(30); delay(650); onLoggedIn(em.trim()) }
    }
    AuthPage {
        Spacer(Modifier.height(8.dp))
        Row(Modifier.align(Alignment.CenterHorizontally).neu(RoundedFull, Neu.Soft, fill = if (pal.dark) pal.cd else Color(0xF7FFFFFF))
            .border(1.dp, pal.sd.copy(alpha = 0.18f), RoundedFull).padding(horizontal = 15.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            ZIcon("lock", size = 14.dp, tint = pal.mu)
            Spacer(Modifier.width(7.dp))
            Txt("End-to-end encrypted", size = 12.5f, color = pal.mu, weight = FontWeight.Bold)
        }
        BrandFlower(112.dp, Modifier.align(Alignment.CenterHorizontally).padding(top = 24.dp, bottom = 16.dp))
        TitleBlock("Welcome back", "Log in to keep chatting", center = true)
        Spacer(Modifier.height(6.dp))
        CField("Email", em, { em = it; emErr = "" }, placeholder = "you@example.com", keyboard = KeyboardType.Email,
            error = emErr, shake = shakeE, authStyle = true, leadingIcon = "mail")
        CField("Password", pw, { pw = it; pwErr = "" }, placeholder = "Your password", password = true,
            ime = ImeAction.Done, onAction = { submit() }, error = pwErr, shake = shakeP, authStyle = true, leadingIcon = "lock")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { LinkBtn("Forgot password?", onForgot) }
        Box(Modifier.padding(top = 8.dp)) {
            if (phase == 2) {
                Row(Modifier.fillMaxWidth().neu(RR(17), brush = pal.g).padding(16.dp),
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    ZIcon("check", size = 20.dp, tint = pal.on, sw = 2.6f)
                    Spacer(Modifier.width(8.dp))
                    Head("Welcome back!", size = 16.8f, color = pal.on)
                }
            } else PrimaryBtn("Log in", { submit() }, busy = phase == 1)
        }
        Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).height(1.dp).background(pal.sd.copy(alpha = 0.35f)))
            Txt("  or continue with  ", size = 12.5f, color = pal.mu)
            Box(Modifier.weight(1f).height(1.dp).background(pal.sd.copy(alpha = 0.35f)))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SocialAuthButton("Apple", "●", { app.toast("Apple sign-in is not connected yet", "Use email to log in", "i") }, Modifier.weight(1f))
            SocialAuthButton("Google", "G", { app.toast("Google sign-in is not connected yet", "Use email to log in", "i") }, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 2.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Txt("New here? ", color = pal.mu); LinkBtn("Create account", onCreate)
        }
        Txt("By continuing, you agree to our Terms of Service & Privacy Policy",
            Modifier.fillMaxWidth().padding(top = 6.dp), size = 11.8f, color = pal.mu, align = TextAlign.Center)
    }
}

@Composable
private fun ForgotStep(initial: String, onBack: () -> Unit, onSend: (String) -> Unit, onLogin: () -> Unit) {
    val scope = rememberCoroutineScope()
    var em by remember { mutableStateOf(initial) }
    var err by remember { mutableStateOf("") }
    var shake by remember { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    fun submit() {
        if (!EmailRe.matches(em.trim())) { err = "Enter a valid email address"; shake++; return }
        busy = true
        scope.launch { delay(900); busy = false; onSend(em.trim()) }
    }
    AuthPage {
        AuthTop(onBack, 3, 0)
        Hero("🔑")
        TitleBlock("Forgot password?", "Enter your email and we’ll send you a reset code.", center = true)
        CField("Email", em, { em = it; err = "" }, placeholder = "you@example.com", keyboard = KeyboardType.Email,
            ime = ImeAction.Done, onAction = { submit() }, error = err, shake = shake, authStyle = true, leadingIcon = "mail")
        Box(Modifier.padding(top = 14.dp)) { PrimaryBtn("Send code", { submit() }, busy = busy) }
        Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.Center) { LinkBtn("Back to login", onLogin) }
    }
}

@Composable
private fun VerifyStep(mode: String, email: String, verified: Boolean, onVerified: (Boolean) -> Unit,
                       onBack: () -> Unit, onContinue: () -> Unit) {
    if (mode == "fp") ForgotOtpStep(email, onBack, onContinue)
    else EmailVerifyStep(email, verified, onVerified, onBack, onContinue)
}

@Composable
private fun ForgotOtpStep(email: String, onBack: () -> Unit, onContinue: () -> Unit) {
    val app = LocalApp.current
    val pal = LocalPal.current
    val scope = rememberCoroutineScope()
    var code by remember { mutableStateOf("") }
    var seconds by remember { mutableStateOf(45) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { while (seconds > 0) { delay(1000); seconds-- } }
    AuthPage {
        AuthTop(onBack, 3, 1)
        Hero("📩")
        TitleBlock("Email verification", "Enter the 6-digit code sent to $email.", center = true)
        BasicTextField(value = code, onValueChange = { value -> code = value.filter { it.isDigit() }.take(6); error = "" },
            modifier = Modifier.fillMaxWidth().height(62.dp), singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
            decorationBox = { inner ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        for (i in 0 until 6) {
                            val active = i == code.length && code.length < 6
                            Box(Modifier.weight(1f).height(58.dp)
                                .neu(RR(13), Neu.Soft, fill = if (pal.dark) pal.cd else Color(0xFFF9F7FC))
                                .border(1.dp, if (active) pal.ac.copy(alpha = 0.7f) else pal.sd.copy(alpha = 0.30f), RR(13)),
                                contentAlignment = Alignment.Center) {
                                Txt(code.getOrNull(i)?.toString() ?: "", size = 22f, weight = FontWeight.ExtraBold)
                            }
                        }
                    }
                    Box(Modifier.fillMaxSize().alpha(0.01f)) { inner() }
                }
            })
        Txt(error, Modifier.fillMaxWidth().heightIn(min = 18.dp), size = 12.5f, color = Red)
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.Center) {
            Txt("Didn’t receive code? ", color = pal.mu, size = 12.5f)
            LinkBtn(if (seconds > 0) "Resend in 0:${seconds.toString().padStart(2, '0')}" else "Resend code", {
                if (seconds == 0) { seconds = 45; code = ""; app.toast("Demo code reset", "Enter any 6 digits to continue", "✉") }
            }, enabled = seconds == 0)
        }
        Box(Modifier.padding(top = 24.dp)) {
            PrimaryBtn("Verify code", {
                if (code.length != 6) error = "Enter all 6 digits"
                else { busy = true; scope.launch { delay(650); busy = false; onContinue() } }
            }, enabled = code.length == 6 && !busy, busy = busy)
        }
        Txt("Prototype flow: code delivery is not connected yet.", Modifier.fillMaxWidth().padding(top = 12.dp),
            size = 11.8f, color = pal.mu, align = TextAlign.Center)
    }
}

@Composable
private fun EmailVerifyStep(email: String, verified: Boolean, onVerified: (Boolean) -> Unit,
                            onBack: () -> Unit, onContinue: () -> Unit) {
    val app = LocalApp.current
    val pal = LocalPal.current
    val scope = rememberCoroutineScope()
    var vs by remember { mutableStateOf("chk") }
    var stamp by remember { mutableStateOf("") }
    var cdKey by remember { mutableStateOf(0) }
    var cd by remember { mutableStateOf(30) }
    var nudge by remember { mutableStateOf(0) }
    var verifiedNow by remember { mutableStateOf(verified) }
    fun setV(s: String) {
        vs = s
        stamp = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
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
    val bob by t.animateFloat(0f, -8f, infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "eb")
    val spinRf by t.animateFloat(0f, 360f, infiniteRepeatable(tween(800, easing = LinearEasing)), label = "rf")
    val nudgeY by animateFloatAsState(if (nudge % 2 == 1) -6f else 0f, spring(0.3f), label = "nudge")
    AuthPage {
        AuthTop(onBack, 4, 0)
        Box(Modifier.align(Alignment.CenterHorizontally).padding(top = 6.dp, bottom = 12.dp).offset(y = bob.dp)
            .size(86.dp).neu(RR(27), brush = Brush.linearGradient(listOf(P1, P5, P4))),
            contentAlignment = Alignment.Center) { Txt("✉️", size = 43f) }
        TitleBlock("Verify your email", "We sent a verification link to $email. Tap it, then come back here and refresh.", center = true)
        Column(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp)
            .neu(RR(24), Neu.Soft, fill = if (pal.dark) pal.cd else Color(0xDFFFFFFF))
            .border(1.dp, pal.sd.copy(alpha = 0.22f), RR(24)).padding(horizontal = 16.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            StatusMark(vs)
            Head(if (vs == "chk") "Checking…" else if (vs == "no") "Not verified yet" else "Email verified!",
                size = 19f, color = if (vs == "yes") DarkGreen else if (vs == "no") Red else pal.tx)
            Txt(when (vs) {
                "chk" -> "Looking for your verification"
                "no" -> "Open the email, tap the link, then refresh · checked $stamp"
                else -> "You’re good to go · checked $stamp"
            }, color = pal.mu, size = 12.5f, align = TextAlign.Center)
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            SmallBtn("↻ Refresh", { check(true) }, Modifier.offset(y = nudgeY.dp))
            Box(Modifier.weight(1f)) { PrimaryBtn("Continue", onContinue, enabled = vs == "yes") }
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            LinkBtn(if (cd > 0) "Resend in ${cd}s" else "Resend email", {
                if (cd == 0) { cdKey++; app.toast("Email sent again", "", "✉"); vs = "chk"; scope.launch { delay(800); vs = "no" } }
            }, enabled = cd == 0)
            LinkBtn("Change email", onBack)
        }
        Txt("🧪 Demo: pretend I tapped the link in my email",
            Modifier.align(Alignment.CenterHorizontally).padding(top = 12.dp).tap({
                verifiedNow = true; onVerified(true); nudge++
                app.toast("Link tapped in your inbox", "now refresh", "✉")
            }).neu(RoundedFull, Neu.Inset).padding(horizontal = 16.dp, vertical = 8.dp),
            size = 12.2f, weight = FontWeight.ExtraBold, color = pal.mu)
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
        TitleBlock("Set a new password", "Pick something strong you’ll remember.", center = true)
        PasswordBlock(pw, cf, onPw, onCf, authStyle = true)
        Box(Modifier.padding(top = 14.dp)) {
            PrimaryBtn("Reset password", {
                busy = true
                scope.launch { delay(850); busy = false; onDone(); app.burst(); app.hapPattern(longArrayOf(0, 30, 50, 30)) }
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
        if (!EmailRe.matches(email.trim())) { err = "Enter a valid email address"; shake++; return }
        if (!ok) return
        busy = true
        scope.launch { delay(850); busy = false; onCreate(email.trim()) }
    }
    AuthPage {
        AuthTop(onBack, 4, 0)
        BrandFlower(68.dp, Modifier.align(Alignment.CenterHorizontally).padding(top = 12.dp, bottom = 8.dp))
        TitleBlock("Create account", "Join in a minute. We’ll verify your email first.", center = true)
        CField("Email", email, { onEmail(it); err = "" }, placeholder = "you@example.com", keyboard = KeyboardType.Email,
            error = err, shake = shake, authStyle = true, leadingIcon = "mail")
        PasswordBlock(pw, cf, { pw = it }, { cf = it }, authStyle = true)
        CheckRow(tc, "I agree to the Terms and Privacy Policy") { tc = it }
        Box(Modifier.padding(top = 14.dp)) { PrimaryBtn("Create account", { submit() }, enabled = ok, busy = busy) }
        Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 4.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Txt("Already have an account? ", color = pal.mu); LinkBtn("Log in", onLogin)
        }
    }
}

@Composable
private fun UsernameStep(uname: String, onUname: (String) -> Unit, onContinue: () -> Unit) {
    val pal = LocalPal.current
    var status by remember { mutableStateOf("idle") }
    var msg by remember { mutableStateOf("3–20 letters, numbers, dots or underscores") }
    var sugg by remember { mutableStateOf(listOf<String>()) }
    var input by remember { mutableStateOf(uname) }
    LaunchedEffect(input) {
        sugg = emptyList()
        if (input.isEmpty()) { status = "idle"; msg = "3–20 letters, numbers, dots or underscores"; return@LaunchedEffect }
        status = "chk"; msg = "Checking availability…"
        delay(500)
        if (input.length < 3) { status = "no"; msg = "At least 3 characters" }
        else if (input in TakenNames) {
            status = "no"; msg = "@$input is already taken"
            val r = { (Math.random() * 90 + 10).toInt() }
            sugg = listOf(input + r(), input + "_" + r(), "the.$input").filter { it.length <= 20 && it !in TakenNames }
        } else { status = "ok"; msg = "@$input is available"; onUname(input) }
    }
    AuthPage {
        AuthTop(null, 4, 0)
        Hero("🪪")
        TitleBlock("Pick a username", "This is how friends will find you.", center = true)
        Column(Modifier.fillMaxWidth().padding(top = 8.dp)
            .neu(RR(24), Neu.Soft, fill = if (pal.dark) pal.cd else Color(0xDFFFFFFF))
            .border(1.dp, pal.sd.copy(alpha = 0.22f), RR(24)).padding(horizontal = 15.dp, vertical = 12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Txt("Username", size = 12.5f, color = pal.tx, weight = FontWeight.Bold)
                Txt("${input.length}/20", size = 11.8f, color = pal.mu)
            }
            CField("", input, { v -> input = v.lowercase().filter { (it.isLetterOrDigit() && it.code < 128) || it == '.' || it == '_' } },
                placeholder = "username", prefix = "@", maxLen = 20, ime = ImeAction.Done, onAction = { if (status == "ok") onContinue() },
                trailing = {
                    Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                        when (status) {
                            "chk" -> BounceDots(pal.ac, 4.dp, 2.dp)
                            "ok" -> ZIcon("check", size = 20.dp, tint = DarkGreen, sw = 2.6f)
                            "no" -> ZIcon("x", size = 20.dp, tint = Red, sw = 2.6f)
                        }
                    }
                }, authStyle = true)
            Txt(msg, Modifier.padding(start = 6.dp, top = 3.dp).heightIn(min = 18.dp), size = 12f, weight = FontWeight.Bold,
                color = if (status == "ok") DarkGreen else if (status == "no") Red else pal.mu)
        }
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
    LaunchedEffect(emoIdx, gradIdx) { pop.snapTo(0.78f); pop.animateTo(1f, spring(0.4f, Spring.StiffnessMedium)) }
    fun finish() {
        if (name.trim().length < 2) { err = "Please enter your name"; shake++; return }
        busy = true
        scope.launch { delay(850); busy = false; onFinish(); delay(350); app.burst(0.5f, 0.3f); app.hapPattern(longArrayOf(0, 30, 50, 30)) }
    }
    AuthPage {
        AuthTop(onBack, 4, 3)
        TitleBlock("Set up your profile", "Choose how you look in chats.")
        Box(Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp, bottom = 12.dp)
            .size(138.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value }, contentAlignment = Alignment.Center) {
            Box(Modifier.size(126.dp).border(2.dp, Color.White.copy(alpha = 0.9f), CircleShape).padding(5.dp)
                .border(1.dp, pal.sd.copy(alpha = 0.3f), CircleShape).padding(4.dp)) {
                Avatar(AvatarEmojis[emoIdx], gradIdx, size = 108.dp, photo = app.photo, brush = avatarBrush(gradIdx))
            }
            RoundBtn("camera", pick, Modifier.align(Alignment.BottomEnd).offset((-2).dp, (-1).dp),
                size = 42.dp, radius = 50.dp, iconSize = 19.dp)
        }
        for (row in 0 until 2) {
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (col in 0 until 6) {
                    val index = row * 6 + col
                    Box(Modifier.weight(1f).aspectRatio(1f).tap({ onEmo(index); app.hap(8) })
                        .neu(RoundedFull, if (index == emoIdx) Neu.Soft else Neu.Clay, fill = if (pal.dark) pal.cd else Color(0xDFFFFFFF))
                        .then(if (index == emoIdx) Modifier.border(2.dp, Color(0xFFFFA0B3), RoundedFull) else Modifier),
                        contentAlignment = Alignment.Center) { Txt(AvatarEmojis[index], size = 23f) }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.Center) {
            for (i in 0 until 6) {
                Box(Modifier.padding(horizontal = 5.dp).size(38.dp).tap({ onGrad(i); app.hap(8) })
                    .background(avatarBrush(i), CircleShape).gloss(CircleShape)
                    .then(if (i == gradIdx) Modifier.border(3.dp, Color.White, CircleShape).border(1.dp, pal.ac, CircleShape) else Modifier))
            }
        }
        GhostBtn("Upload a photo instead", pick, icon = "camera")
        CField("Display name", name, { onName(it); err = "" }, placeholder = "Your name", maxLen = 24,
            error = err, shake = shake, caps = KeyboardCapitalization.Words, authStyle = true)
        CField("About", about, onAbout, placeholder = "Hey there! I’m using Cozy Chat", maxLen = 60,
            labelExtra = "${about.length}/60", ime = ImeAction.Done, onAction = { finish() }, authStyle = true)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AboutChips.forEach { a -> Txt(a, Modifier.tap({ onAbout(a) })
                .neu(RoundedFull, Neu.Soft, fill = if (pal.dark) pal.cd else Color(0xDFFFFFFF))
                .padding(horizontal = 12.dp, vertical = 7.dp), size = 12.2f, weight = FontWeight.Bold, maxLines = 1) }
        }
        Box(Modifier.padding(top = 14.dp)) { PrimaryBtn("Finish", { finish() }, enabled = name.trim().length >= 2, busy = busy) }
    }
}

@Composable
private fun DoneStep(name: String, uname: String, emoji: String, grad: Int, onGo: () -> Unit) {
    val app = LocalApp.current
    val pal = LocalPal.current
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 22.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.weight(0.55f))
        BrandFlower(126.dp)
        Head("You’re all set, ${name.trim().split(" ").firstOrNull().orEmpty()}!",
            Modifier.fillMaxWidth().padding(top = 18.dp), size = 29f, align = TextAlign.Center)
        Txt("@$uname", Modifier.padding(top = 7.dp).neu(RoundedFull, Neu.Soft).padding(horizontal = 16.dp, vertical = 7.dp),
            color = pal.mu, weight = FontWeight.ExtraBold)
        Txt("Your account is ready. Time to start chatting!",
            Modifier.fillMaxWidth().padding(top = 12.dp), color = pal.mu, align = TextAlign.Center, size = 15f)
        Row(Modifier.fillMaxWidth().padding(top = 32.dp)
            .neu(RR(24), Neu.Soft, fill = if (pal.dark) pal.cd else Color(0xDFFFFFFF))
            .border(1.dp, Color.White.copy(alpha = 0.8f), RR(24)).padding(15.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Avatar(emoji, grad, size = 58.dp, photo = app.photo)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Txt(name.trim().ifEmpty { "Cozy Chat user" }, weight = FontWeight.ExtraBold, size = 15f)
                    Txt("  •  @$uname", color = pal.mu, size = 11.8f, maxLines = 1)
                }
                Txt("Hey there! I’m using Cozy Chat 🌸", Modifier.padding(top = 5.dp), color = pal.mu, size = 13f)
            }
            Txt("✨", size = 22f)
        }
        Spacer(Modifier.weight(1f))
        PrimaryBtn("Start chatting", onGo)
    }
}

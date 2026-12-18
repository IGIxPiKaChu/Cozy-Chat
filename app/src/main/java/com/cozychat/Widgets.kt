@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.cozychat

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay

// ---------- Icons (SVG set from the HTML file) ----------
private class Shp(val kind: Char, val path: Path?, val a: FloatArray, val fill: Boolean, val stroke: Boolean)

private val tagRe = Regex("<(path|circle|rect)\\s([^>]*?)/?>")
private val attrRe = Regex("([a-zA-Z-]+)=\"([^\"]*)\"")
private val iconCache = HashMap<String, List<Shp>>()

private fun iconShapes(name: String): List<Shp> = iconCache.getOrPut(name) {
    val src = IconSvg.map[name] ?: return@getOrPut emptyList()
    tagRe.findAll(src).map { m ->
        val attrs = HashMap<String, String>()
        attrRe.findAll(m.groupValues[2]).forEach { attrs[it.groupValues[1]] = it.groupValues[2] }
        fun f(k: String) = attrs[k]?.toFloatOrNull() ?: 0f
        val fill = attrs["fill"] == "currentColor"
        val stroke = attrs["stroke"] != "none"
        when (m.groupValues[1]) {
            "path" -> Shp('p', PathParser().parsePathString(attrs["d"] ?: "").toPath(), FloatArray(0), fill, stroke)
            "circle" -> Shp('c', null, floatArrayOf(f("cx"), f("cy"), f("r")), fill, stroke)
            else -> Shp('r', null, floatArrayOf(f("x"), f("y"), f("width"), f("height"), f("rx")), fill, stroke)
        }
    }.toList()
}

@Composable
fun ZIcon(
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    tint: Color = LocalPal.current.tx,
    sw: Float = 1.8f,
    filled: Boolean = false
) {
    val shapes = remember(name) { iconShapes(name) }
    Canvas(modifier.size(size)) {
        val sc = this.size.width / 24f
        scale(sc, sc, pivot = Offset.Zero) {
            val st = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
            for (s in shapes) {
                val doFill = s.fill || filled
                when (s.kind) {
                    'p' -> {
                        if (doFill) drawPath(s.path!!, tint)
                        if (s.stroke) drawPath(s.path!!, tint, style = st)
                    }
                    'c' -> {
                        val c = Offset(s.a[0], s.a[1])
                        if (doFill) drawCircle(tint, s.a[2], c)
                        if (s.stroke) drawCircle(tint, s.a[2], c, style = st)
                    }
                    else -> {
                        val tl = Offset(s.a[0], s.a[1])
                        val sz = Size(s.a[2], s.a[3])
                        val cr = CornerRadius(s.a[4], s.a[4])
                        if (doFill) drawRoundRect(tint, tl, sz, cr)
                        if (s.stroke) drawRoundRect(tint, tl, sz, cr, style = st)
                    }
                }
            }
        }
    }
}

// ---------- Avatars ----------
@Composable
fun Avatar(
    emoji: String,
    grad: Int,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    group: Boolean = false,
    online: Boolean = false,
    photo: ImageBitmap? = null,
    checked: Boolean = false,
    brush: Brush? = null
) {
    val pal = LocalPal.current
    val shape: Shape = if (group) RoundedCornerShape(size * 0.357f) else CircleShape
    Box(modifier.size(size)) {
        Box(
            Modifier
                .fillMaxSize()
                .avatarShade(shape, pal.sd, pal.cd)
                .background(brush ?: avatarBrush(grad), shape)
                .gloss(shape)
                .clip(shape),
            contentAlignment = Alignment.Center
        ) {
            if (photo != null) {
                Image(bitmap = photo, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Txt(emoji, size = size.value * 0.5f, maxLines = 1)
            }
            if (checked) {
                Box(Modifier.fillMaxSize().background(Color(0xAA000000)), Alignment.Center) {
                    ZIcon("check", tint = Color.White, size = (size.value * 0.46f).dp, sw = 2.6f)
                }
            }
        }
        if (online) {
            Box(
                Modifier
                    .size(15.dp)
                    .align(Alignment.BottomEnd)
                    .offset(1.dp, 0.dp)
                    .background(pal.cd, CircleShape)
                    .padding(3.dp)
                    .background(Green, CircleShape)
            )
        }
    }
}

// ---------- Buttons ----------
@Composable
fun RoundBtn(
    icon: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    radius: Dp = 15.dp,
    iconSize: Dp = 20.dp,
    brush: Brush? = null,
    tint: Color? = null
) {
    val pal = LocalPal.current
    Box(
        modifier
            .size(size)
            .tap(onClick, down = 0.88f)
            .neu(RoundedCornerShape(radius), brush = brush),
        contentAlignment = Alignment.Center
    ) {
        ZIcon(icon, size = iconSize, tint = tint ?: if (brush != null) pal.on else pal.tx)
    }
}

@Composable
fun PrimaryBtn(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    busy: Boolean = false,
    danger: Boolean = false
) {
    val pal = LocalPal.current
    val shape = RR(24)
    val ok = enabled && !busy
    Box(
        modifier
            .fillMaxWidth()
            .tap(onClick, enabled = ok)
            .neu(
                shape,
                if (enabled) Neu.Clay else Neu.Inset,
                fill = if (danger && enabled) Red else if (enabled) null else pal.c2,
                brush = if (danger && enabled) null else if (enabled) pal.g else null
            )
            .padding(vertical = 16.dp, horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.heightIn(min = 22.dp), contentAlignment = Alignment.Center) {
            if (busy) BounceDots(if (danger) Color.White else pal.on)
            else Head(text, size = 16.8f, color = if (danger && enabled) Color.White else if (enabled) pal.on else pal.mu, maxLines = 1)
        }
    }
}

@Composable
fun GhostBtn(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: String? = null) {
    val pal = LocalPal.current
    Row(
        modifier
            .fillMaxWidth()
            .tap(onClick)
            .neu(RR(20))
            .padding(12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) { ZIcon(icon, size = 18.dp); Spacer(Modifier.width(8.dp)) }
        Txt(text, weight = FontWeight.ExtraBold)
    }
}

@Composable
fun LinkBtn(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val pal = LocalPal.current
    Txt(
        text,
        modifier.tap(onClick, enabled = enabled).padding(horizontal = 4.dp, vertical = 6.dp).alpha(if (enabled) 1f else 0.6f),
        weight = FontWeight.ExtraBold, color = pal.lk
    )
}

@Composable
fun SmallBtn(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Txt(
        text,
        modifier.tap(onClick).neu(RR(10)).padding(horizontal = 12.dp, vertical = 7.dp),
        size = 12.8f, weight = FontWeight.Bold
    )
}

// ---------- Small visuals ----------
@Composable
fun BounceDots(color: Color, size: Dp = 8.dp, gap: Dp = 5.dp) {
    val t = rememberInfiniteTransition(label = "dots")
    Row(horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.height(size * 2.2f)) {
        for (i in 0 until 3) {
            val y by t.animateFloat(
                0f, 0f,
                infiniteRepeatable(
                    keyframes {
                        durationMillis = 900
                        0f at 0 + i * 120
                        -5f at 270 + i * 120 using FastOutSlowInEasing
                        0f at 540 + i * 120
                    }
                ), label = "dot$i"
            )
            Box(Modifier.offset(y = y.dp).size(size).background(color, CircleShape))
        }
    }
}

@Composable
fun TypingIndicator(style: String, color: Color) {
    if (style == "Text") {
        Txt("typing…", size = 13f, color = color.copy(alpha = 0.7f), weight = FontWeight.Bold)
        return
    }
    val t = rememberInfiniteTransition(label = "typ")
    val n = if (style == "Dots") 3 else if (style == "Wave") 5 else 1
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.height(20.dp)) {
        for (i in 0 until n) {
            val p by t.animateFloat(
                0f, 1f,
                infiniteRepeatable(tween(900, delayMillis = i * 120, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "t$i"
            )
            when (style) {
                "Wave" -> Box(Modifier.width(3.dp).height(14.dp).graphicsLayer { scaleY = 1f - 0.65f * p }.background(color.copy(alpha = 0.7f), RR(2)))
                "Pulse" -> Box(Modifier.size(12.dp).graphicsLayer { scaleX = 1f + 0.6f * p; scaleY = 1f + 0.6f * p; alpha = 1f - 0.8f * p }.background(color, CircleShape))
                else -> Box(Modifier.offset(y = (-5f * p).dp).size(7.dp).alpha(0.6f + 0.4f * p).background(color, CircleShape))
            }
        }
    }
}

@Composable
fun SectionPill(text: String, idx: Int, modifier: Modifier = Modifier, icon: String? = null) {
    val bg = when (idx) { 1 -> P1; 2 -> P2; 3 -> P3; 4 -> P4; 5 -> P5; else -> Pastels[Math.floorMod(idx, 6)] }
    val rot = when (idx % 3) { 1 -> -2f; 2 -> 1.5f; else -> -1f }
    Row(
        modifier
            .graphicsLayer { rotationZ = rot }
            .neu(RoundedFull, fill = bg)
            .padding(horizontal = 14.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) { ZIcon(icon, size = 14.dp, tint = Ink); Spacer(Modifier.width(5.dp)) }
        Txt(text, size = 11.8f, color = Ink, family = Fredoka, weight = FontWeight.SemiBold)
    }
}

@Composable
fun EmptyState(emoji: String, text: String, modifier: Modifier = Modifier) {
    val pal = LocalPal.current
    val t = rememberInfiniteTransition(label = "empty")
    val y by t.animateFloat(0f, -6f, infiniteRepeatable(tween(800, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "ey")
    Column(modifier.fillMaxWidth().padding(vertical = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Txt(emoji, Modifier.offset(y = y.dp), size = 54f)
        Spacer(Modifier.height(8.dp))
        Txt(text, color = pal.mu, align = TextAlign.Center)
    }
}

@Composable
fun SkeletonRow(modifier: Modifier = Modifier) {
    val sh = shimmerBrush()
    Row(
        modifier.fillMaxWidth().padding(bottom = 8.dp).neu(RR(26), Neu.Soft).padding(horizontal = 12.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(56.dp).background(sh, CircleShape))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.fillMaxWidth(0.55f).height(13.dp).background(sh, RR(7)))
            Box(Modifier.fillMaxWidth(0.8f).height(10.dp).background(sh, RR(7)))
        }
    }
}

// ---------- Search + filter chips ----------
@Composable
fun SearchBar(value: String, onChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier) {
    val pal = LocalPal.current
    Row(
        modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp)
            .neu(RR(22), Neu.Inset).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ZIcon("search", size = 18.dp, tint = pal.mu)
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            CInput(value, onChange, Modifier.fillMaxWidth(), placeholder = placeholder, ime = ImeAction.Search)
        }
    }
}

@Composable
fun FilterChips(items: List<Pair<String, String>>, selected: String, counts: Map<String, Int> = emptyMap(), onSelect: (String) -> Unit) {
    val pal = LocalPal.current
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        for ((k, label) in items) {
            val on = k == selected
            Row(
                Modifier
                    .tap({ onSelect(k) })
                    .neu(RoundedFull, brush = if (on) pal.g else null)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Txt(label, weight = FontWeight.Bold, color = if (on) pal.on else pal.tx)
                val c = counts[k] ?: 0
                if (c > 0) Txt(c.toString(), Modifier.padding(start = 6.dp).alpha(0.8f), size = 11.2f, color = if (on) pal.on else pal.tx)
            }
        }
    }
}

// ---------- Text inputs ----------
@Composable
fun CInput(
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
    password: Boolean = false,
    keyboard: KeyboardType = KeyboardType.Text,
    ime: ImeAction = ImeAction.Done,
    onAction: (() -> Unit)? = null,
    maxLen: Int = Int.MAX_VALUE,
    size: Float = 15f,
    caps: KeyboardCapitalization = KeyboardCapitalization.None,
    weight: FontWeight = FontWeight.SemiBold,
    textColor: Color = LocalPal.current.tx
) {
    val pal = LocalPal.current
    BasicTextField(
        value = value,
        onValueChange = { if (it.length <= maxLen) onChange(it) },
        modifier = modifier,
        textStyle = TextStyle(color = textColor, fontSize = size.sp, fontFamily = Nunito, fontWeight = weight),
        cursorBrush = SolidColor(pal.ac),
        singleLine = singleLine,
        keyboardOptions = KeyboardOptions(capitalization = caps, keyboardType = keyboard, imeAction = ime),
        keyboardActions = KeyboardActions(
            onDone = { onAction?.invoke() }, onSend = { onAction?.invoke() },
            onSearch = { onAction?.invoke() }, onGo = { onAction?.invoke() }
        ),
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
        decorationBox = { inner ->
            Box(contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) Txt(placeholder, size = size, color = pal.mu.copy(alpha = 0.75f), weight = weight, maxLines = 1)
                inner()
            }
        }
    )
}

/** Labeled inset field (.fld). */
@Composable
fun CField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    password: Boolean = false,
    keyboard: KeyboardType = KeyboardType.Text,
    ime: ImeAction = ImeAction.Next,
    onAction: (() -> Unit)? = null,
    prefix: String? = null,
    maxLen: Int = Int.MAX_VALUE,
    error: String = "",
    shake: Int = 0,
    caps: KeyboardCapitalization = KeyboardCapitalization.None,
    trailing: (@Composable () -> Unit)? = null,
    labelExtra: String = "",
    authStyle: Boolean = false,
    leadingIcon: String? = null
) {
    val pal = LocalPal.current
    var focused by remember { mutableStateOf(false) }
    var reveal by remember { mutableStateOf(false) }
    val off = remember { Animatable(0f) }
    LaunchedEffect(shake) {
        if (shake > 0) {
            for (v in listOf(-8f, 8f, -8f, 8f, 0f)) off.animateTo(v, tween(70))
        }
    }
    Column(modifier.padding(top = 12.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Txt(label, Modifier.weight(1f), size = if (authStyle) 14.5f else 12.8f, color = if (authStyle) pal.tx else pal.mu, family = Fredoka, weight = if (authStyle) FontWeight.Bold else FontWeight.SemiBold)
            if (labelExtra.isNotEmpty()) Txt(labelExtra, Modifier.padding(end = 8.dp), size = 12f, color = pal.mu)
        }
        Row(
            Modifier
                .fillMaxWidth()
                .offset { IntOffset(off.value.dp.roundToPx(), 0) }
                .neu(if (authStyle) RR(14) else RR(20), Neu.Inset, fill = if (authStyle && !pal.dark) Color(0xFFF9F7FC) else null)
                .then(if (authStyle) Modifier.border(1.dp, pal.sd.copy(alpha = 0.48f), RR(14)) else if (focused) Modifier.border(3.dp, pal.ac.copy(alpha = 0.65f), RR(20)) else Modifier)
                .padding(start = if (authStyle) 14.dp else 18.dp, end = 12.dp, top = if (authStyle) 12.dp else 15.dp, bottom = if (authStyle) 12.dp else 15.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingIcon != null) {
                ZIcon(leadingIcon, Modifier.padding(end = 10.dp), size = 20.dp, tint = pal.mu)
            }
            if (prefix != null) Txt(prefix, Modifier.padding(end = 4.dp), color = pal.mu, weight = FontWeight.ExtraBold)
            CInput(
                value, onChange, Modifier.weight(1f).onFocusChanged { focused = it.isFocused },
                placeholder = placeholder, password = password && !reveal, keyboard = keyboard, ime = ime,
                onAction = onAction, maxLen = maxLen, caps = caps
            )
            if (password) {
                Box(Modifier.size(28.dp).tap({ reveal = !reveal }), contentAlignment = Alignment.Center) {
                    ZIcon(if (reveal) "eye-off" else "eye", size = 20.dp, tint = pal.mu)
                }
            }
            if (trailing != null) trailing()
        }
        Txt(error, Modifier.padding(start = 10.dp, top = 2.dp).heightIn(min = 18.dp), size = 12.5f, color = Red, weight = FontWeight.ExtraBold)
    }
}

// ---------- Switch / segmented ----------
@Composable
fun CSwitch(on: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val pal = LocalPal.current
    val x by animateDpAsState(if (on) 25.dp else 3.dp, spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium), label = "sw")
    Box(
        modifier
            .size(52.dp, 30.dp)
            .tap(onToggle, down = 0.94f)
            .neu(RoundedFull, if (on) Neu.Flat else Neu.Inset, fill = if (on) pal.ac else pal.c2, brush = if (on) pal.g else null)
    ) {
        Box(
            Modifier
                .offset(x, 3.dp)
                .size(24.dp)
                .neu(CircleShape, Neu.Soft, fill = Color.White)
        )
    }
}

@Composable
fun Segmented(
    items: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    icons: List<String>? = null
) {
    val pal = LocalPal.current
    BoxWithConstraints(modifier.fillMaxWidth().neu(RR(24), Neu.Inset).padding(5.dp)) {
        val w = maxWidth / items.size
        val x by animateDpAsState(w * selected, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium), label = "seg")
        Box(Modifier.offset(x, 0.dp).width(w).height(40.dp).neu(RR(19), brush = pal.g))
        Row(Modifier.fillMaxWidth()) {
            items.forEachIndexed { i, t ->
                Box(
                    Modifier.weight(1f).height(40.dp).plainTap({ onSelect(i) }),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (icons != null) { ZIcon(icons[i], size = 16.dp, tint = if (i == selected) pal.on else pal.tx); Spacer(Modifier.width(6.dp)) }
                        Txt(t, size = 13.5f, weight = FontWeight.Bold, color = if (i == selected) pal.on else pal.tx, maxLines = 1)
                    }
                }
            }
        }
    }
}

// ---------- Headers ----------
@Composable
fun LogoBadge(icon: String, size: Dp = 44.dp, emoji: String? = null) {
    val pal = LocalPal.current
    Box(Modifier.size(size).neu(RR(16), brush = pal.g), contentAlignment = Alignment.Center) {
        if (emoji != null && emoji != "💬") Txt(emoji, size = size.value * 0.5f)
        else ZIcon(if (icon == "chat") "logo" else icon, size = size * 0.5f, tint = Color.White, sw = 1.8f)
    }
}

@Composable
fun ScreenHeader(icon: String, title: String, subtitle: String, onMenu: (() -> Unit)? = null, emoji: String? = null) {
    val pal = LocalPal.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 68.dp).padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        LogoBadge(icon, emoji = emoji)
        Column(Modifier.weight(1f)) {
            Head(title, size = 24.8f, maxLines = 1)
            Txt(subtitle, size = 12.8f, color = pal.mu, maxLines = 1)
        }
        if (onMenu != null) RoundBtn("dots", onMenu)
    }
}

@Composable
fun BackHeader(title: String, onBack: () -> Unit, modifier: Modifier = Modifier, trailing: (@Composable RowScope.() -> Unit)? = null) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        RoundBtn("back", onBack, size = 42.dp, radius = 16.dp, iconSize = 22.dp)
        Head(title, Modifier.weight(1f), size = 22f, maxLines = 1)
        if (trailing != null) trailing()
    }
}

// ---------- QR (decorative, same pattern generator as the HTML) ----------
@Composable
fun QrCode(seed: Int, modifier: Modifier = Modifier) {
    Canvas(modifier.size(220.dp).background(Color.White, RR(20))) {
        val d = density
        val pad = 12f * d
        val gap = 2f * d
        val cell = (size.width - 2 * pad - 14 * gap) / 15f
        for (r in 0 until 15) for (k in 0 until 15) {
            val f = (r < 6 && k < 6) || (r < 6 && k > 8) || (r > 8 && k < 6)
            if (!f && (r * 7 + k * 13 + r * k + seed) % 5 < 2) {
                drawRoundRect(
                    Ink, Offset(pad + k * (cell + gap), pad + r * (cell + gap)), Size(cell, cell), CornerRadius(2f * d)
                )
            }
        }
        fun finder(x: Float, y: Float) {
            val s = 70f * d
            val b = 7f * d
            drawRoundRect(Ink, Offset(x + b / 2, y + b / 2), Size(s - b, s - b), CornerRadius(10f * d), style = Stroke(b))
            drawRoundRect(Ink, Offset(x + 21f * d, y + 21f * d), Size(28f * d, 28f * d), CornerRadius(5f * d))
        }
        finder(pad, pad)
        finder(size.width - pad - 70f * d, pad)
        finder(pad, size.height - pad - 70f * d)
    }
}

// ---------- Confetti-style rising emoji ----------
@Composable
fun RiseEmoji(emoji: String, delayMs: Int, dx: Float, rot: Float, onDone: () -> Unit) {
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(delayMs.toLong())
        p.animateTo(1f, tween(1150, easing = LinearOutSlowInEasing))
        onDone()
    }
    if (p.value > 0f && p.value < 1f) {
        Txt(
            emoji,
            Modifier.graphicsLayer {
                translationX = dx * density * p.value
                translationY = -150f * density * p.value
                val s = 0.4f + 1.0f * p.value
                scaleX = s; scaleY = s
                rotationZ = rot * p.value
                alpha = if (p.value < 0.5f) 1f else 1f - (p.value - 0.5f) * 2f
            },
            size = 24f
        )
    }
}

@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.cozychat

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*

// ---------- Fonts ----------
val Nunito = FontFamily(
    Font(R.font.nunito_semibold, FontWeight.SemiBold),
    Font(R.font.nunito_bold, FontWeight.Bold),
    Font(R.font.nunito_extrabold, FontWeight.ExtraBold)
)
val Fredoka = FontFamily(
    Font(R.font.fredoka_medium, FontWeight.Medium),
    Font(R.font.fredoka_semibold, FontWeight.SemiBold)
)

// ---------- Palette (mirrors the CSS variables of Cozy_Chat.html) ----------
val P0 = Color(0xFFFF9B8A)
val P1 = Color(0xFFFFD98A)
val P2 = Color(0xFF8BE3C4)
val P3 = Color(0xFF8CCBFF)
val P4 = Color(0xFFC4B0FF)
val P5 = Color(0xFFFFABD5)
val Pastels = listOf(P0, P1, P2, P3, P4, P5)
val BubblePastels = listOf(P4, P3, P5, P2)          // --p4,--p3,--p5,--p2 (chat "her" bubbles)
val AvatarGrads = listOf(
    P5 to P4, P1 to P0, P2 to P3, P4 to P3, P5 to P1, P3 to P2
)
val Red = Color(0xFFFF5A6A)
val Green = Color(0xFF35D07F)
val DarkGreen = Color(0xFF2FB86F)
val Blue = Color(0xFF2F8CFF)
val Ink = Color(0xFF3F3358)

fun avatarBrush(i: Int): Brush = AvatarGrads[Math.floorMod(i, 6)].let { Brush.linearGradient(listOf(it.first, it.second)) }
fun pairBrush(a: Color, b: Color): Brush = Brush.linearGradient(listOf(a, b))
fun hex(s: String): Color = try { Color(android.graphics.Color.parseColor(s)) } catch (e: Exception) { Color(0xFFFFB400) }

class Pal(
    val mode: String, // light | dark | amoled
    val bg: Color, val cd: Color, val c2: Color, val tx: Color, val mu: Color,
    val sd: Color, val sl: Color, val h1: Color, val h2: Color,
    val b1: Color, val b2: Color, val b3: Color, val b4: Color, val dt: Color, val lk: Color,
    val ac: Color, val on: Color, val hc: Boolean = false
) {
    val dark get() = mode != "light"
    val gEnd: Color get() = lerp(ac, Color(0xFFFF6EA8), 0.55f)
    val g: Brush get() = Brush.linearGradient(listOf(ac, gEnd))
    val line: Color get() = if (dark) Color(0x12FFFFFF) else Color(0x145A3FA0)
}

fun makePal(mode: String, ac: Color, hc: Boolean = false): Pal {
    val lum = ac.red * 255 * 0.3f + ac.green * 255 * 0.6f + ac.blue * 255 * 0.1f
    val on = if (lum > 140f) Color(0xFF3A2A2A) else Color.White
    return when (mode) {
        "light" -> Pal(
            "light", Color(0xFFEFE8FF), Color(0xFFF8F4FF), Color(0xFFE3D8FB), Color(0xFF3F3358), Color(0xFF8777A8),
            Color(0xB3BCAEE0), Color(0xF0FFFFFF), Color.White, Color(0xAAD5C8F2),
            Color(0xFFFFC9E0), Color(0xFFC7F0E2), Color(0xFFD6C8FF), Color(0xFFFFE6A6), Color(0x228D74C5), Color(0xFFC47A00),
            ac, on, hc
        )
        "amoled" -> Pal(
            "amoled", Color(0xFF0D0817), Color(0xFF1B1330), Color(0xFF291D44), Color(0xFFF6EFFF), Color(0xFFC3B4E4),
            Color(0xDD000000), Color(0xAA33255A), Color(0x1CFFFFFF), Color(0x44000000),
            Color(0x30FF9CCD), Color(0x286FDCB9), Color(0x3AB69CFF), Color(0x28FFD166), Color(0x14FFFFFF), Color(0xFFFFC83D),
            ac, on, hc
        )
        else -> Pal(
            "dark", Color(0xFF241C36), Color(0xFF32284A), Color(0xFF40345E), Color(0xFFF6EFFF), Color(0xFFC3B4E4),
            Color(0xCC130D22), Color(0xAA5A4A82), Color(0x1CFFFFFF), Color(0x44000000),
            Color(0x30FF9CCD), Color(0x286FDCB9), Color(0x3AB69CFF), Color(0x28FFD166), Color(0x14FFFFFF), Color(0xFFFFC83D),
            ac, on, hc
        )
    }
}

val LocalPal = staticCompositionLocalOf { makePal("light", Color(0xFFFFB400)) }

// ---------- Text ----------
@Composable
fun Txt(
    text: String,
    modifier: Modifier = Modifier,
    size: Float = 15f,
    weight: FontWeight = FontWeight.SemiBold,
    color: Color = LocalPal.current.tx,
    family: FontFamily = Nunito,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    align: TextAlign? = null,
    lineHeight: Float? = null,
    letterSpacing: Float? = null,
    textDecoration: TextDecoration? = null
) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        fontSize = size.sp,
        fontWeight = weight,
        fontFamily = family,
        maxLines = maxLines,
        overflow = overflow,
        textAlign = align,
        lineHeight = if (lineHeight != null) lineHeight.sp else TextUnit.Unspecified,
        letterSpacing = if (letterSpacing != null) letterSpacing.sp else TextUnit.Unspecified,
        textDecoration = textDecoration
    )
}

/** Fredoka heading text. */
@Composable
fun Head(
    text: String,
    modifier: Modifier = Modifier,
    size: Float = 17f,
    color: Color = LocalPal.current.tx,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    align: TextAlign? = null,
    letterSpacing: Float? = null
) = Txt(text, modifier, size, FontWeight.SemiBold, color, Fredoka, maxLines, overflow, align, null, letterSpacing)

// ---------- Neumorphic ("clay") drawing ----------
enum class Neu { Clay, Soft, Inset, Flat }

private fun outlinePath(o: Outline): Path {
    val p = Path()
    when (o) {
        is Outline.Rectangle -> p.addRect(o.rect)
        is Outline.Rounded -> p.addRoundRect(o.roundRect)
        is Outline.Generic -> p.addPath(o.path)
    }
    return p
}

private fun shadowPaint(base: Color, dx: Float, dy: Float, blur: Float, color: Color) =
    android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        this.color = base.copy(alpha = 1f).toArgb()
        setShadowLayer(blur * 0.85f, dx, dy, color.toArgb())
    }

private fun inversePath(path: android.graphics.Path, w: Float, h: Float) =
    android.graphics.Path().apply {
        fillType = android.graphics.Path.FillType.EVEN_ODD
        addRect(-400f, -400f, w + 400f, h + 400f, android.graphics.Path.Direction.CW)
        addPath(path)
    }

private fun DrawScope.outerShadow(path: android.graphics.Path, paint: android.graphics.Paint) {
    drawIntoCanvas { c ->
        val nc = c.nativeCanvas
        nc.save()
        nc.clipOutPath(path)   // shadow only outside the shape -> no dark fringe on the edge
        nc.drawPath(path, paint)
        nc.restore()
    }
}

private fun DrawScope.innerShadow(path: android.graphics.Path, inverse: android.graphics.Path, paint: android.graphics.Paint) {
    drawIntoCanvas { c ->
        val nc = c.nativeCanvas
        nc.save()
        nc.clipPath(path)
        nc.drawPath(inverse, paint)
        nc.restore()
    }
}

/**
 * Soft clay surface. Clay = --cl, Soft = --rs, Inset = --ci (pressed field), Flat = fill only.
 * Pass [brush] for gradient surfaces (the accent gradient etc.).
 */
@Composable
fun Modifier.neu(shape: Shape, kind: Neu = Neu.Clay, fill: Color? = null, brush: Brush? = null): Modifier {
    val pal = LocalPal.current
    val base = fill ?: if (kind == Neu.Inset) pal.c2 else pal.cd
    return this.drawWithCache {
        val d = density
        val outline = shape.createOutline(size, layoutDirection, this)
        val comp = outlinePath(outline)
        val path = comp.asAndroidPath()
        val inverse = if (kind == Neu.Clay || kind == Neu.Inset) inversePath(path, size.width, size.height) else null
        val outerDark = when (kind) {
            Neu.Clay -> shadowPaint(base, 8f * d, 10f * d, 22f * d, pal.sd)
            Neu.Soft -> shadowPaint(base, 5f * d, 6f * d, 14f * d, pal.sd)
            else -> null
        }
        val outerLight = when (kind) {
            Neu.Clay -> shadowPaint(base, -6f * d, -6f * d, 16f * d, pal.sl)
            Neu.Soft -> shadowPaint(base, -4f * d, -4f * d, 10f * d, pal.sl)
            else -> null
        }
        val innerTop = when (kind) {
            Neu.Clay -> shadowPaint(base, 2f * d, 2f * d, 4f * d, pal.h1)
            Neu.Inset -> shadowPaint(base, 4f * d, 5f * d, 10f * d, pal.sd)
            else -> null
        }
        val innerBottom = when (kind) {
            Neu.Clay -> shadowPaint(base, -3f * d, -4f * d, 8f * d, pal.h2)
            Neu.Inset -> shadowPaint(base, -3f * d, -4f * d, 8f * d, pal.sl)
            else -> null
        }
        onDrawBehind {
            when (kind) {
                Neu.Clay -> {
                    outerShadow(path, outerDark!!)
                    outerShadow(path, outerLight!!)
                }
                Neu.Soft -> {
                    outerShadow(path, outerDark!!)
                    outerShadow(path, outerLight!!)
                }
                else -> {}
            }
            if (brush != null) drawPath(comp, brush) else drawPath(comp, base)
            when (kind) {
                Neu.Clay -> {
                    innerShadow(path, inverse!!, innerTop!!)
                    innerShadow(path, inverse, innerBottom!!)
                }
                Neu.Inset -> {
                    innerShadow(path, inverse!!, innerTop!!)
                    innerShadow(path, inverse, innerBottom!!)
                }
                else -> {}
            }
        }
    }
}

/** Avatar-style raised bubble: inset 2/2 white + inset -3/-4 dark + outer 4/5/10. */
fun Modifier.avatarShade(shape: Shape, shadow: Color, base: Color = Color(0xFFF8F4FF)): Modifier = this.drawWithCache {
    val d = density
    val outline = shape.createOutline(size, layoutDirection, this)
    val path = outlinePath(outline).asAndroidPath()
    val paint = shadowPaint(base, 4f * d, 5f * d, 10f * d, shadow)
    onDrawBehind { outerShadow(path, paint) }
}

/** Glossy inner highlight used by avatars: inset 2 2 4 #fff9, inset -3 -4 6 #0002. */
fun Modifier.gloss(shape: Shape, edge: Color = Color(0xFFE6D8FA)): Modifier = this.drawWithCache {
    val d = density
    val outline = shape.createOutline(size, layoutDirection, this)
    val path = outlinePath(outline).asAndroidPath()
    val inverse = inversePath(path, size.width, size.height)
    val light = shadowPaint(edge, 2f * d, 2f * d, 4f * d, Color(0x99FFFFFF))
    val dark = shadowPaint(edge, -3f * d, -4f * d, 6f * d, Color(0x33000000))
    onDrawBehind {
        innerShadow(path, inverse, light)
        innerShadow(path, inverse, dark)
    }
}

// ---------- Interaction ----------
@Composable
fun Modifier.tap(
    onClick: () -> Unit,
    onLong: (() -> Unit)? = null,
    down: Float = 0.9f,
    enabled: Boolean = true
): Modifier {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val s by animateFloatAsState(
        if (pressed && enabled) down else 1f,
        spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium), label = "tap"
    )
    return this
        .graphicsLayer { scaleX = s; scaleY = s }
        .combinedClickable(interactionSource = src, indication = null, enabled = enabled, onClick = onClick, onLongClick = onLong)
}

/** Click without scale feedback (rows with their own highlight). */
@Composable
fun Modifier.plainTap(onClick: () -> Unit, onLong: (() -> Unit)? = null): Modifier {
    val src = remember { MutableInteractionSource() }
    return this.combinedClickable(interactionSource = src, indication = null, onClick = onClick, onLongClick = onLong)
}

// ---------- Backdrop (dots + pastel blobs) ----------
@Composable
fun Backdrop(modifier: Modifier = Modifier) {
    val pal = LocalPal.current
    Box(
        modifier
            .fillMaxSize()
            .background(pal.bg)
            .drawWithCache {
                val d = density
                val step = 22f * d
                val widthPx = size.width
                val heightPx = size.height
                val dots = buildList<Offset> {
                    var y = 0f
                    while (y < heightPx) {
                        var x = 0f
                        while (x < widthPx) {
                            add(Offset(x + step / 2, y + step / 2))
                            x += step
                        }
                        y += step
                    }
                }
                onDrawBehind {
                    drawPoints(dots, PointMode.Points, pal.dt, strokeWidth = 4f * d, cap = StrokeCap.Round)
                    drawCircle(pal.b1, 110f * d, Offset(size.width * 0.08f, size.height * 0.06f))
                    drawCircle(pal.b2, 80f * d, Offset(size.width * 0.96f, size.height * 0.24f))
                    drawCircle(pal.b3, 130f * d, Offset(size.width * 0.92f, size.height * 0.68f))
                    drawCircle(pal.b4, 100f * d, Offset(size.width * 0.02f, size.height * 0.86f))
                }
            }
    )
}

// ---------- Shimmer / progress helpers ----------
@Composable
fun shimmerBrush(): Brush {
    val pal = LocalPal.current
    val t = rememberInfiniteTransition(label = "shimmer")
    val x by t.animateFloat(-600f, 1200f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "sx")
    return Brush.linearGradient(
        listOf(pal.c2, pal.cd, pal.c2),
        start = Offset(x, 0f), end = Offset(x + 500f, 120f)
    )
}

@Composable
fun IndeterminateBar(visible: Boolean, modifier: Modifier = Modifier, light: Boolean = false) {
    val pal = LocalPal.current
    val a by animateFloatAsState(if (visible) 1f else 0f, tween(400), label = "ib")
    Box(
        modifier
            .fillMaxWidth()
            .height(4.dp)
            .alpha(a)
            .clip(RoundedCornerShape(4.dp))
            .background(if (light) Color(0x66FFFFFF) else pal.c2)
    ) {
        if (visible) IndeterminateBarStripe()
    }
}

@Composable
private fun IndeterminateBarStripe() {
    val pal = LocalPal.current
    val t = rememberInfiniteTransition(label = "ibar")
    val p by t.animateFloat(-0.4f, 1.0f, infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing)), label = "ibp")
    Box(
        Modifier
            .fillMaxHeight()
            .fillMaxWidth(0.4f)
            .graphicsLayer { translationX = p * size.width * 2.5f }
            .clip(RoundedCornerShape(4.dp))
            .background(pal.g)
    )
}

val RoundedFull = RoundedCornerShape(percent = 50)
fun RR(dp: Int) = RoundedCornerShape(dp.dp)

@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.cozychat

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

class NavStyle(val key: String, val label: String, val floating: Boolean)

val NavStyles = listOf(
    NavStyle("cozy", "Cozy Clay", true),
    NavStyle("clean", "Minimal Clean", false),
    NavStyle("glass", "Glassmorphism", true),
    NavStyle("float", "Floating", true),
    NavStyle("neu", "Neumorphic", false),
    NavStyle("pill", "Pill Highlight", false),
    NavStyle("fab", "Center FAB", false),
    NavStyle("bold", "Gradient Bold", false),
    NavStyle("line", "Outline Line", false),
    NavStyle("top", "Top Indicator", false),
    NavStyle("curve", "Curved Pill", true),
    NavStyle("dock", "Dock", true),
    NavStyle("logo", "Pill Bar", true),
    NavStyle("acc", "Accent Bar", true),
    NavStyle("dark", "Dark Bar", true)
)

private val NavIcons = listOf("nav-chat", "nav-call", "nav-plus", "nav-disc", "nav-user")
private val NavLabels = listOf("Chats", "Calls", "New", "Discover", "Profile")

fun navIsFloating(key: String) = NavStyles.firstOrNull { it.key == key }?.floating ?: true

@Composable
fun CozyNav(
    active: Int,
    styleKey: String,
    labels: Boolean,
    onTap: (Int) -> Unit,
    modifier: Modifier = Modifier,
    badges: Map<Int, Int> = emptyMap(),
    mini: Boolean = false
) {
    val pal = LocalPal.current
    val floating = navIsFloating(styleKey)
    val shape: Shape = when (styleKey) {
        "cozy" -> RR(30)
        "glass" -> RR(26)
        "float" -> RR(28)
        "neu" -> RR(26)
        "fab" -> RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
        "bold" -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        "curve" -> RR(36)
        "dock" -> RR(30)
        "logo", "acc", "dark" -> RR(40)
        else -> RectangleShape
    }
    val bold = styleKey == "bold" || styleKey == "curve"
    val inactive: Color = when {
        bold -> pal.on.copy(alpha = 0.7f)
        styleKey == "acc" -> pal.on.copy(alpha = 0.6f)
        styleKey == "dark" -> Color(0xFF8D8D99)
        else -> pal.mu
    }
    val activeC: Color = when {
        bold || styleKey == "acc" -> pal.on
        else -> pal.ac
    }
    val container: Modifier = when (styleKey) {
        "cozy" -> Modifier.neu(shape)
        "float" -> Modifier.neu(shape, Neu.Soft).border(1.dp, pal.line, shape)
        "neu" -> Modifier.neu(shape, Neu.Inset, fill = pal.c2)
        "glass" -> Modifier.shadow(10.dp, shape, clip = false, ambientColor = pal.sd, spotColor = pal.sd)
            .background(pal.cd.copy(alpha = 0.55f), shape).border(1.dp, Color(0x30FFFFFF), shape)
        "dock" -> Modifier.shadow(10.dp, shape, clip = false, ambientColor = pal.sd, spotColor = pal.sd)
            .background(pal.cd.copy(alpha = 0.72f), shape).border(1.dp, pal.line, shape)
        "logo" -> Modifier.shadow(8.dp, shape, clip = false, ambientColor = pal.sd, spotColor = pal.sd)
            .background(pal.cd, shape).border(1.dp, pal.line, shape)
        "bold" -> Modifier.shadow(10.dp, shape, clip = false, ambientColor = pal.sd, spotColor = pal.sd)
            .background(Brush.horizontalGradient(listOf(pal.ac, lerp(pal.ac, Color(0xFFFF2D9A), 0.7f))), shape)
        "curve" -> Modifier.shadow(10.dp, shape, clip = false, ambientColor = pal.sd, spotColor = pal.sd)
            .background(Brush.horizontalGradient(listOf(pal.ac, lerp(pal.ac, Color(0xFF6A4CFF), 0.65f))), shape)
        "acc" -> Modifier.shadow(8.dp, shape, clip = false, ambientColor = pal.sd, spotColor = pal.sd).background(pal.ac, shape)
        "dark" -> Modifier.shadow(8.dp, shape, clip = false, ambientColor = pal.sd, spotColor = pal.sd).background(Color(0xFF17171B), shape)
        else -> Modifier.shadow(12.dp, shape, clip = false, ambientColor = pal.sd, spotColor = pal.sd).background(pal.cd, shape)
    }

    Row(
        modifier.then(container).then(if (!floating && !mini) Modifier.navigationBarsPadding() else Modifier).padding(horizontal = 6.dp, vertical = 8.dp).heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.SpaceAround, verticalAlignment = Alignment.CenterVertically
    ) {
        for (i in 0 until 5) {
            val on = i == active
            val col = if (on) activeC else inactive
            if (i == 2) {
                val sizeC = when (styleKey) { "cozy" -> 56.dp; "float" -> 54.dp; "fab" -> 58.dp; else -> 46.dp }
                val lift = when (styleKey) { "cozy" -> (-10).dp; "float" -> (-6).dp; "fab" -> (-14).dp; else -> 0.dp }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    val fancy = styleKey == "cozy" || styleKey == "float" || styleKey == "fab"
                    Box(
                        Modifier
                            .offset(y = lift)
                            .size(sizeC)
                            .tap({ if (!mini) onTap(i) }, down = 0.9f)
                            .then(
                                when (styleKey) {
                                    "cozy" -> Modifier.neu(CircleShape, brush = pal.g)
                                    "float" -> Modifier.neu(CircleShape, Neu.Soft, fill = pal.ac)
                                    "fab" -> Modifier.border(6.dp, pal.bg, CircleShape).neu(CircleShape, Neu.Soft, fill = pal.ac)
                                    else -> Modifier
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        ZIcon(NavIcons[2], size = 26.dp, tint = if (fancy) pal.on else inactive, sw = 2.3f)
                    }
                }
            } else {
                Box(
                    Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .tap({ if (!mini) onTap(i) }, down = 0.9f)
                        .then(
                            if (on) when (styleKey) {
                                "pill" -> Modifier.background(pal.ac.copy(alpha = 0.2f), RR(16))
                                "neu" -> Modifier.neu(RR(16), Neu.Soft, fill = pal.c2)
                                "bold", "curve" -> Modifier.background(Color(0x40FFFFFF), RR(18))
                                "acc" -> Modifier.background(pal.on.copy(alpha = 0.15f), RR(18))
                                else -> Modifier
                            } else Modifier
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        val sc by animateFloatAsState(if (on) 1.12f else 1f, spring(0.5f, Spring.StiffnessMedium), label = "ni")
                        Box(Modifier.graphicsLayer { scaleX = sc; scaleY = sc }) {
                            ZIcon(NavIcons[i], size = 24.dp, tint = col, sw = if (styleKey == "line") 1.4f else 1.8f)
                            val b = badges[i] ?: 0
                            if (b > 0) {
                                Txt(
                                    if (b > 99) "99+" else b.toString(),
                                    Modifier.align(Alignment.TopEnd).offset(10.dp, (-6).dp)
                                        .background(Red, RoundedFull).padding(horizontal = 5.dp).widthIn(min = 19.dp),
                                    size = 10.4f, weight = FontWeight.ExtraBold, color = Color.White, align = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                        if (labels) Txt(NavLabels[i], size = 10.5f, color = col)
                        if (on && (styleKey == "cozy" || styleKey == "clean" || styleKey == "dock")) {
                            Box(Modifier.size(4.dp).background(pal.ac, CircleShape))
                        }
                        if (on && styleKey == "line") Box(Modifier.size(20.dp, 3.dp).background(pal.ac, RR(2)))
                    }
                    if (on && styleKey == "top") {
                        Box(Modifier.align(Alignment.TopCenter).fillMaxWidth(0.56f).height(3.dp).background(pal.ac, RoundedCornerShape(bottomStart = 3.dp, bottomEnd = 3.dp)))
                    }
                }
            }
        }
    }
}

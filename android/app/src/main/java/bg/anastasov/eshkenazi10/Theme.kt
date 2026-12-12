@file:OptIn(ExperimentalTextApi::class)

package bg.anastasov.eshkenazi10

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/* ---------- colors ---------- */
object P {
    val deep = Color(0xFF0A3A33)
    val mid = Color(0xFF0F6B5E)
    val paper = Color(0xFFF7FBFA)
    val ink = Color(0xFF12302B)
    val mute = Color(0xFF5E7570)
    val light = Color(0xFFCFE7E1)
    val amber = Color(0xFFF2A93B)
    val amberInk = Color(0xFF2A1B05)
    val green = Color(0xFF4CD38E)
    val red = Color(0xFFFF8A73)
    val dash = Color(0xFFDCE6E3)
}

data class Pal(
    val dark: Boolean, val bg: Color, val bg2: Color, val surface: Color, val ink: Color, val muted: Color, val line: Color, val field: Color,
    val accent: Color, val accentSoft: Color, val good: Color, val goodSoft: Color, val bad: Color, val badSoft: Color, val warn: Color, val warnSoft: Color
)

val LightPal = Pal(
    false, Color(0xFFE7EFEC), Color(0xFFD5E6E0), Color.White, Color(0xFF12302B), Color(0xFF5E7570), Color(0xFFD8E3E0), Color(0xFFF1F6F4),
    Color(0xFF0E6B5E), Color(0xFFDDEFEA), Color(0xFF1F8A55), Color(0xFFDDF3E6), Color(0xFFC2412D), Color(0xFFFBE3DE), Color(0xFFA8650A), Color(0xFFFCEBD0)
)
val DarkPal = Pal(
    true, Color(0xFF0B1715), Color(0xFF10302B), Color(0xFF14272A), Color(0xFFE6F1EE), Color(0xFF93AAA5), Color(0xFF24403D), Color(0xFF0F2023),
    Color(0xFF3FC1A8), Color(0xFF173A36), Color(0xFF5BD394), Color(0xFF163A2A), Color(0xFFF07A64), Color(0xFF3D211C), Color(0xFFF5B95A), Color(0xFF3A2E18)
)
val LocalPal = staticCompositionLocalOf { LightPal }

/* ---------- type ---------- */
private fun uFont(w: Int) = Font(R.font.unbounded, weight = FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
private fun mFont(w: Int) = Font(R.font.manrope, weight = FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
val Display = FontFamily(uFont(500), uFont(700))
val Body = FontFamily(mFont(400), mFont(500), mFont(600), mFont(700), mFont(800))

fun disp(size: TextUnit, color: Color = Color.Unspecified) = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = size, color = color)
fun body(size: TextUnit = 15.sp, weight: Int = 600, color: Color = Color.Unspecified) = TextStyle(fontFamily = Body, fontWeight = FontWeight(weight), fontSize = size, color = color)
fun label(color: Color) = TextStyle(fontFamily = Body, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, letterSpacing = 1.4.sp, color = color)

/* ---------- icons (same drawings as the website) ---------- */
private fun icon(vararg paths: String): ImageVector = ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f).apply {
    paths.forEach {
        addPath(pathData = addPathNodes(it), fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
    }
}.build()

object Ico {
    val lift = icon("M7.5 3H16.5A2.5 2.5 0 0 1 19 5.5V18.5A2.5 2.5 0 0 1 16.5 21H7.5A2.5 2.5 0 0 1 5 18.5V5.5A2.5 2.5 0 0 1 7.5 3Z", "M9.5 10L12 7L14.5 10M9.5 14L12 17L14.5 14")
    val clean = icon("M9 3H15L14 9H10Z", "M6 21L8 9H16L18 21Z", "M10 14V17M14 14V17")
    val power = icon("M13 2L4.5 13.5H11L10 22L18.5 10.5H12Z")
    val water = icon("M12 3C12 3 18 9.8 18 14A6 6 0 0 1 6 14C6 9.8 12 3 12 3Z")
    val gas = icon("M12 2.5C12.8 6.3 17 7.7 17 12.7A5 5 0 0 1 7 12.7C7 9.9 8.7 8.7 9.2 6.7C10.1 7.9 10.8 8.6 12 8.9C11.8 6.6 11.2 4.6 12 2.5Z")
    val person = icon("M16 8A4 4 0 1 1 8 8A4 4 0 1 1 16 8Z", "M4 21C5 17 8 15 12 15C16 15 19 17 20 21")
    val party = icon("M5 9H19M5 15H19M10 3L8 21M16 3L14 21")
    val key = icon("M12 15A4 4 0 1 1 4 15A4 4 0 1 1 12 15Z", "M11 12L20 3M17 6L20 9M14.5 8.5L16.5 10.5")
    val cam = icon("M5.5 7H13.5A2.5 2.5 0 0 1 16 9.5V14.5A2.5 2.5 0 0 1 13.5 17H5.5A2.5 2.5 0 0 1 3 14.5V9.5A2.5 2.5 0 0 1 5.5 7Z", "M16 11L21 8V16L16 13")
    val doc = icon("M7 3H14L19 8V21H7Z", "M14 3V8H19M10 13H16M10 17H14")
    val bell = icon("M6 16V11A6 6 0 0 1 18 11V16L20 18H4Z", "M10 20.5A2 2 0 0 0 14 20.5")
    val phone = icon("M5 4H9L11 9L8.5 10.5A11 11 0 0 0 13.5 15.5L15 13L20 15V19A2 2 0 0 1 18 21A16 16 0 0 1 3 6A2 2 0 0 1 5 4Z")
    val copy = icon("M11.5 9H17.5A2.5 2.5 0 0 1 20 11.5V17.5A2.5 2.5 0 0 1 17.5 20H11.5A2.5 2.5 0 0 1 9 17.5V11.5A2.5 2.5 0 0 1 11.5 9Z", "M5 15V5A2 2 0 0 1 7 3H15")
    val eye = icon("M2 12C2 12 5.6 5 12 5C18.4 5 22 12 22 12C22 12 18.4 19 12 19C5.6 19 2 12 2 12Z", "M15 12A3 3 0 1 1 9 12A3 3 0 1 1 15 12Z")
    val eyeOff = icon("M3 3L21 21", "M10.6 5.1A10 10 0 0 1 12 5C18.4 5 22 12 22 12A17 17 0 0 1 18.8 16", "M6.6 6.6A17 17 0 0 0 2 12C2 12 5.6 19 12 19A9.6 9.6 0 0 0 17.4 17.4", "M9.9 9.9A3 3 0 0 0 14.1 14.1")
    val lock = icon("M7 10.5H17A2.5 2.5 0 0 1 19.5 13V18A2.5 2.5 0 0 1 17 20.5H7A2.5 2.5 0 0 1 4.5 18V13A2.5 2.5 0 0 1 7 10.5Z", "M8 10.5V7.5A4 4 0 0 1 16 7.5V10.5")
    val folder = icon("M3 7.5A2.5 2.5 0 0 1 5.5 5H9L11 7H18.5A2.5 2.5 0 0 1 21 9.5V17.5A2.5 2.5 0 0 1 18.5 20H5.5A2.5 2.5 0 0 1 3 17.5Z", "M10.5 12.2H13.5A1 1 0 0 1 14.5 13.2V15.5A1 1 0 0 1 13.5 16.5H10.5A1 1 0 0 1 9.5 15.5V13.2A1 1 0 0 1 10.5 12.2Z", "M10.6 12.2V11.1A1.4 1.4 0 0 1 13.4 11.1V12.2")
    val sliders = icon("M4 6H13M17 6H20M4 12H7M11 12H20M4 18H15M19 18H20", "M17 6A2 2 0 1 1 13 6A2 2 0 1 1 17 6Z", "M11 12A2 2 0 1 1 7 12A2 2 0 1 1 11 12Z", "M19 18A2 2 0 1 1 15 18A2 2 0 1 1 19 18Z")
    val download = icon("M12 4V15M12 15L8 11M12 15L16 11M5 19H19")
    val check = icon("M5 12.5L10 17L19 7.5")
    val cross = icon("M6 6L18 18M18 6L6 18")
    val left = icon("M15 6L9 12L15 18")
    val right = icon("M9 6L15 12L9 18")
    val plus = icon("M12 5V19M5 12H19")
    val refresh = icon("M20 12A8 8 0 1 1 17.7 6.3", "M20 4V9H15")
    val shield = icon("M12 3L20 6V12C20 17 16.5 20 12 21C7.5 20 4 17 4 12V6Z", "M8.5 12L11 14.5L15.5 9.5")
}

@Composable
fun Ic(v: ImageVector, tint: Color, size: Dp = 20.dp, modifier: Modifier = Modifier) =
    Image(rememberVectorPainter(v), null, modifier.size(size), colorFilter = ColorFilter.tint(tint))

/* ---------- small components ---------- */
@Composable
fun Modifier.bounceClick(enabled: Boolean = true, onClick: () -> Unit): Modifier {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) 0.94f else 1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium), label = "press")
    return this.scale(s).clickable(interactionSource = src, indication = null, enabled = enabled, onClick = onClick)
}

@Composable
fun BigButton(text: String, modifier: Modifier = Modifier, color: Color = P.amber, textColor: Color = P.amberInk, enabled: Boolean = true, icon: ImageVector? = null, onClick: () -> Unit) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (enabled) color else color.copy(alpha = 0.5f)).bounceClick(enabled, onClick).padding(vertical = 14.dp, horizontal = 16.dp),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center, verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) { Ic(icon, textColor, 18.dp); Spacer(Modifier.width(8.dp)) }
        Text(text, style = body(15.sp, 800, textColor))
    }
}

@Composable
fun GhostButton(text: String, modifier: Modifier = Modifier, color: Color = LocalPal.current.ink, onClick: () -> Unit) {
    val pal = LocalPal.current
    Box(modifier.clip(RoundedCornerShape(16.dp)).border(1.5.dp, pal.line, RoundedCornerShape(16.dp)).bounceClick(onClick = onClick).padding(vertical = 13.dp, horizontal = 14.dp), contentAlignment = Alignment.Center) {
        Text(text, style = body(14.sp, 800, color), textAlign = TextAlign.Center)
    }
}

@Composable
fun Field(
    value: String, onValue: (String) -> Unit, modifier: Modifier = Modifier, placeholder: String = "", keyboard: KeyboardType = KeyboardType.Text,
    password: Boolean = false, singleLine: Boolean = true, align: TextAlign = TextAlign.Start, weight: Int = 700, minHeight: Dp = 0.dp
) {
    val pal = LocalPal.current
    var focused by remember { mutableStateOf(false) }
    BasicTextField(
        value = value, onValueChange = onValue, singleLine = singleLine,
        textStyle = body(15.sp, weight, pal.ink).copy(textAlign = align),
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
        cursorBrush = SolidColor(pal.accent),
        modifier = modifier.onFocusChanged { focused = it.isFocused },
        decorationBox = { inner ->
            Box(
                Modifier.clip(RoundedCornerShape(12.dp)).background(if (focused) pal.surface else pal.field)
                    .border(1.5.dp, if (focused) pal.accent else Color.Transparent, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 11.dp)
                    .then(if (minHeight > 0.dp) Modifier.height(minHeight) else Modifier),
                contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart
            ) {
                if (value.isEmpty()) Text(placeholder, style = body(15.sp, 500, pal.muted).copy(textAlign = align), modifier = Modifier.fillMaxWidth())
                inner()
            }
        }
    )
}

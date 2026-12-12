package bg.anastasov.eshkenazi10

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val DOTS = listOf(0xFF0E6B5E, 0xFFF2A93B, 0xFF3FA7C1, 0xFFE2725B, 0xFF7A6FD0, 0xFF5BAF6E, 0xFFD4669B).map { Color(it) }

/** The monthly notice: bills, total, share per apartment and who has paid. */
@Composable
fun Poster(key: String, onPrev: () -> Unit, onNext: () -> Unit, onPiggy: () -> Unit, onVault: () -> Unit, wiggle: Int) {
    val m = Store.month(key)
    val inf = rememberInfiniteTransition(label = "blobs")
    val drift by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(9000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "drift")
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(P.deep, P.mid)))
    ) {
        Box(Modifier.align(Alignment.TopEnd).offset(x = (110 - drift * 30).dp, y = (-150 + drift * 24).dp).size(340.dp).background(Brush.radialGradient(listOf(P.amber.copy(alpha = 0.28f), Color.Transparent)), CircleShape))
        Box(Modifier.align(Alignment.CenterStart).offset(x = (-130 + drift * 26).dp, y = (60 - drift * 30).dp).size(260.dp).background(Brush.radialGradient(listOf(P.green.copy(alpha = 0.16f), Color.Transparent)), CircleShape))
        Column(Modifier.padding(start = 22.dp, end = 22.dp, top = 26.dp, bottom = 22.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text("МЕСЕЧНИ РАЗХОДИ", style = label(P.amber).copy(fontSize = 12.sp))
                    Spacer(Modifier.height(6.dp))
                    Text("Ешкенази 10", style = disp(34.sp, Color.White), maxLines = 1, softWrap = false, overflow = TextOverflow.Visible)
                    Spacer(Modifier.height(10.dp))
                    MonthPill(key, onPrev, onNext)
                }
                Spacer(Modifier.width(10.dp))
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PiggyButton(onPiggy, wiggle)
                    VaultButton(onVault, Store.dueSoon())
                }
            }
            AnimatedContent(
                targetState = key,
                transitionSpec = { (slideInHorizontally(tween(380)) { w -> if (targetState > initialState) w / 5 else -w / 5 } + fadeIn(tween(380))) togetherWith fadeOut(tween(180)) },
                label = "month"
            ) { k -> MonthBody(k) }
        }
    }
}

@Composable
private fun MonthPill(key: String, onPrev: () -> Unit, onNext: () -> Unit) {
    Row(Modifier.clip(RoundedCornerShape(99.dp)).background(Color.White.copy(alpha = 0.1f)).padding(3.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(32.dp).clip(CircleShape).bounceClick(onClick = onPrev), contentAlignment = Alignment.Center) { Ic(Ico.left, Color.White, 18.dp) }
        Text(monthLabel(key), style = body(14.sp, 800, Color.White), modifier = Modifier.padding(horizontal = 8.dp))
        Box(Modifier.size(32.dp).clip(CircleShape).bounceClick(onClick = onNext), contentAlignment = Alignment.Center) { Ic(Ico.right, Color.White, 18.dp) }
    }
}

private val pigBody = PathParser().parsePathString("M8 22C8 15.9 13.6 12 21 12C25.2 12 28.6 13.2 30.7 15.3L34 14L33.4 18.4C34.2 19.3 34.8 20.3 35.1 21.4H37V26.6H34.6C33.7 28.2 32.3 29.5 30.6 30.4V34H26.2L25.6 31.6C24.6 31.8 23.6 31.9 22.5 31.9C21.5 31.9 20.5 31.8 19.6 31.7L19 34H14.6V30.4C10.6 28.6 8 25.6 8 22Z").toPath()

@Composable
fun PiggyButton(onClick: () -> Unit, wiggle: Int) {
    val inf = rememberInfiniteTransition(label = "coin")
    val coin by inf.animateFloat(0f, 1f, infiniteRepeatable(keyframes { durationMillis = 3200; 0f at 0; 0f at 1760; 1f at 2240; 0f at 2272; 0f at 3200 }), label = "coinY")
    val rot = remember { Animatable(0f) }
    LaunchedEffect(wiggle) {
        if (wiggle > 0) { for (a in listOf(-14f, 10f, -6f, 3f, 0f)) rot.animateTo(a, tween(110)) }
    }
    Box(
        Modifier.rotate(rot.value).size(58.dp).clip(RoundedCornerShape(18.dp)).background(P.amber).bounceClick(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(36.dp)) {
            val s = size.width / 40f
            scale(s, pivot = Offset.Zero) {
                val dy = if (coin < 0.5f) coin * 2 * 5f else 0f
                val a = if (coin in 0.4f..0.99f) 0f else 1f
                drawCircle(P.amberInk.copy(alpha = a), radius = 4f, center = Offset(20f, 6f + dy))
                drawPath(pigBody, P.amberInk)
                drawRoundRect(P.amber, topLeft = Offset(16f, 15.4f), size = androidx.compose.ui.geometry.Size(8f, 2f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(1f))
                drawCircle(P.amber, radius = 1.5f, center = Offset(28.5f, 20.5f))
                val tail = Path().apply { moveTo(8.4f, 21.5f); cubicTo(6.4f, 21.5f, 5.2f, 20.5f, 5f, 18.9f) }
                drawPath(tail, P.amberInk, style = Stroke(2f, cap = StrokeCap.Round))
            }
        }
    }
}

@Composable
private fun VaultButton(onClick: () -> Unit, badge: Int) {
    Box {
        Box(Modifier.size(58.dp, 46.dp).clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.12f)).bounceClick(onClick = onClick), contentAlignment = Alignment.Center) {
            Ic(Ico.folder, Color.White, 24.dp)
        }
        if (badge > 0) {
            val pop = remember { Animatable(0.4f) }
            LaunchedEffect(badge) { pop.snapTo(0.4f); pop.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMediumLow)) }
            Box(
                Modifier.align(Alignment.TopEnd).offset(x = 7.dp, y = (-7).dp).scale(pop.value).border(3.dp, P.deep, CircleShape).padding(3.dp)
                    .size(18.dp).clip(CircleShape).background(P.red),
                contentAlignment = Alignment.Center
            ) { Text("$badge", style = body(11.sp, 800, Color(0xFF3A0D05))) }
        }
    }
}

@Composable
private fun MonthBody(key: String) {
    val m = Store.month(key)
    val total = m.total()
    val per = total / APTS
    val paid = m.paidCount()
    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        // bills
        val shown = m.items.filter { it.total() > 0 || it.fixed }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(P.paper).padding(horizontal = 18.dp, vertical = 6.dp)) {
            shown.forEachIndexed { i, b ->
                val has = b.total() > 0
                Row(Modifier.fillMaxWidth().padding(vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(DOTS[i % DOTS.size]))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(b.name.ifBlank { "Други" }, style = body(15.sp, 700, P.ink))
                        if (b.hasQty && has && num(b.qty) != 1.0) Text("${qtyText(b.qty)} × ${eur(num(b.price))}", style = body(12.sp, 600, P.mute))
                    }
                    if (has) Text(eur(b.total()), style = body(15.sp, 800, P.ink))
                    else Text("очаква се", style = body(13.sp, 600, P.mute), modifier = Modifier.clip(RoundedCornerShape(99.dp)).background(Color(0xFFEAF1EF)).padding(horizontal = 10.dp, vertical = 2.dp))
                }
                if (i < shown.size - 1) Canvas(Modifier.fillMaxWidth().height(1.5.dp)) {
                    drawLine(P.dash, Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = size.height, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f)))
                }
            }
        }
        // totals
        val aTotal by animateFloatAsState(total.toFloat(), tween(650), label = "total")
        val aPer by animateFloatAsState(per.toFloat(), tween(650), label = "per")
        val filled = m.items.count { it.total() > 0 }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(Color.White.copy(alpha = 0.09f)).border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(20.dp)).padding(horizontal = 16.dp, vertical = 14.dp)) {
                Text("ОБЩО", style = label(P.light))
                Text(eur(aTotal.toDouble()), style = disp(22.sp, Color.White), maxLines = 1, softWrap = false)
                Text(if (filled == 1) "1 сметка" else "$filled сметки", style = body(12.sp, 600, P.light))
            }
            Column(Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(P.amber).padding(horizontal = 16.dp, vertical = 14.dp)) {
                Text("НА АПАРТАМЕНТ", style = label(P.amberInk.copy(alpha = 0.78f)))
                Text(eur(aPer.toDouble()), style = disp(22.sp, P.amberInk), maxLines = 1, softWrap = false)
                Text("общото ÷ 7", style = body(12.sp, 600, P.amberInk.copy(alpha = 0.78f)))
            }
        }
        // payments
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                Text("ПЛАЩАНИЯ", style = label(P.light).copy(fontSize = 12.sp), modifier = Modifier.weight(1f))
                Text("$paid от $APTS платени", style = body(14.sp, 800, Color.White))
            }
            val bar by animateFloatAsState(paid / APTS.toFloat(), tween(800), label = "bar")
            Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(99.dp)).background(Color.White.copy(alpha = 0.12f))) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(bar.coerceIn(0f, 1f)).clip(RoundedCornerShape(99.dp)).background(Brush.horizontalGradient(listOf(P.green, Color(0xFFA6F0C6)))))
            }
            for (row in 0..1) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (col in 0..3) {
                        val a = row * 4 + col + 1
                        if (a <= APTS) AptCell(a, m.paid[a] != null, Modifier.weight(1f)) else Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        // footer
        Row(Modifier.fillMaxWidth()) {
            Text(if (paid == APTS) "Всички са платили. Благодарим!" else "Остава да се съберат ${eur(per * (APTS - paid))}", style = body(12.sp, 600, P.light.copy(alpha = 0.85f)), modifier = Modifier.weight(1f))
            m.updated?.let { Text("Обновено ${shortDate(it)}", style = body(12.sp, 600, P.light.copy(alpha = 0.85f))) }
        }
    }
}

@Composable
private fun AptCell(n: Int, paid: Boolean, modifier: Modifier) {
    val bg by animateColorAsState(if (paid) P.green.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.06f), tween(350), label = "bg")
    val br by animateColorAsState(if (paid) P.green.copy(alpha = 0.7f) else P.red.copy(alpha = 0.45f), tween(350), label = "br")
    val pop = remember { Animatable(1f) }
    val first = remember { booleanArrayOf(true) }
    LaunchedEffect(paid) {
        if (first[0]) { first[0] = false; return@LaunchedEffect }
        pop.animateTo(1.12f, tween(160)); pop.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessMedium))
    }
    Column(
        modifier.scale(pop.value).clip(RoundedCornerShape(14.dp)).background(bg).border(1.5.dp, br, RoundedCornerShape(14.dp)).padding(horizontal = 9.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text("$n", style = disp(20.sp, Color.White))
            Spacer(Modifier.width(4.dp))
            Text("ап.", style = body(11.sp, 700, P.light))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Ic(if (paid) Ico.check else Ico.cross, if (paid) P.green else P.red, 12.dp)
            Spacer(Modifier.width(3.dp))
            Text(if (paid) "Платено" else "Неплатено", style = body(10.sp, 800, if (paid) P.green else P.red), maxLines = 1, softWrap = false)
        }
    }
}

/** Small round icon button used on light surfaces. */
@Composable
fun IconBtn(icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit, tint: Color = LocalPal.current.ink, bg: Color = LocalPal.current.field, size: Int = 40) {
    Box(Modifier.size(size.dp).clip(RoundedCornerShape(12.dp)).background(bg).bounceClick(onClick = onClick), contentAlignment = Alignment.Center) { Ic(icon, tint, 18.dp) }
}

@Composable
fun ScreenFrame(content: @Composable () -> Unit) {
    val pal = LocalPal.current
    Box(Modifier.fillMaxSize().background(pal.surface)) { content() }
}

package bg.anastasov.eshkenazi10

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun Tabs(names: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val pal = LocalPal.current
    BoxWithConstraints(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(pal.field).padding(4.dp)) {
        val w = maxWidth / names.size
        val x by animateDpAsState(w * selected, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow), label = "tab")
        Box(Modifier.offset(x = x).width(w).height(38.dp).clip(RoundedCornerShape(10.dp)).background(pal.surface))
        Row {
            names.forEachIndexed { i, n ->
                val c by animateColorAsState(if (i == selected) pal.ink else pal.muted, label = "tabc")
                Box(Modifier.width(w).height(38.dp).clip(RoundedCornerShape(10.dp)).bounceClick { onSelect(i) }, contentAlignment = Alignment.Center) {
                    Text(n, style = body(14.sp, 800, c), maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun SheetHeader(title: String, onClose: () -> Unit, extra: @Composable () -> Unit = {}) {
    val pal = LocalPal.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = disp(20.sp, pal.ink), modifier = Modifier.weight(1f))
        extra()
        Spacer(Modifier.width(8.dp))
        IconBtn(Ico.cross, onClose)
    }
}

@Composable
fun MonthSwitch(key: String, onChange: (String) -> Unit) {
    val pal = LocalPal.current
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(pal.field).padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).bounceClick { onChange(shiftMonth(key, -1)) }, contentAlignment = Alignment.Center) { Ic(Ico.left, pal.ink, 18.dp) }
        Text(monthLabel(key), style = body(15.sp, 800, pal.ink), modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
        Box(Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).bounceClick { onChange(shiftMonth(key, 1)) }, contentAlignment = Alignment.Center) { Ic(Ico.right, pal.ink, 18.dp) }
    }
}

/** Owner screen: bills, payments, history. */
@Composable
fun EditScreen(key: String, onKey: (String) -> Unit, onClose: () -> Unit, onPaid: () -> Unit) {
    val pal = LocalPal.current
    var tab by remember { mutableIntStateOf(0) }
    ScreenFrame {
        Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
            Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SheetHeader("Попълване", onClose)
                MonthSwitch(key, onKey)
                Tabs(listOf("Сметки", "Плащания", "История"), tab) { tab = it }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(pal.line))
            AnimatedContent(targetState = tab, transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(120)) }, label = "edtab", modifier = Modifier.weight(1f)) { t ->
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 8.dp)) {
                    when (t) {
                        0 -> BillsTab(key)
                        1 -> PayTab(key, onPaid)
                        else -> HistoryTab(key) { onKey(it); tab = 0 }
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun BillsTab(key: String) {
    val pal = LocalPal.current
    val m = Store.month(key)
    fun update(b: Bill) = Store.setMonth(key, m.copy(items = m.items.map { if (it.id == b.id) b else it }))
    m.items.forEach { b ->
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                if (b.fixed) {
                    Text(b.name, style = body(15.sp, 700, pal.ink))
                    if (b.hasQty) Text("${qtyText(b.qty)} пъти × ${eur(num(b.price))} = ${eur(b.total())}", style = body(12.sp, 600, pal.muted))
                } else {
                    Field(b.name, { update(b.copy(name = it)) }, Modifier.fillMaxWidth(), placeholder = "Описание")
                }
            }
            Spacer(Modifier.width(10.dp))
            if (b.hasQty) {
                Field(b.qty, { update(b.copy(qty = it)) }, Modifier.width(50.dp), keyboard = KeyboardType.Number, align = TextAlign.Center, weight = 800)
                Text("×", style = body(15.sp, 800, pal.muted), modifier = Modifier.padding(horizontal = 6.dp))
            }
            Box(contentAlignment = Alignment.CenterEnd) {
                Field(b.price, { update(b.copy(price = it)) }, Modifier.width(112.dp), placeholder = "0,00", keyboard = KeyboardType.Decimal, align = TextAlign.End, weight = 800)
            }
            Text("€", style = body(14.sp, 700, pal.muted), modifier = Modifier.padding(start = 6.dp))
            if (!b.fixed) {
                Spacer(Modifier.width(4.dp))
                Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).bounceClick { Store.setMonth(key, m.copy(items = m.items.filter { it.id != b.id }), 0) }, contentAlignment = Alignment.Center) { Ic(Ico.cross, pal.bad, 16.dp) }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(pal.line))
    }
    Spacer(Modifier.height(14.dp))
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).border(1.5.dp, pal.accent, RoundedCornerShape(14.dp))
            .bounceClick { Store.setMonth(key, m.copy(items = m.items + Bill(newId(), "Други", fixed = false)), 0) }.padding(12.dp),
        contentAlignment = Alignment.Center
    ) { Text("+ Добави разход", style = body(14.sp, 800, pal.accent)) }
    Row(Modifier.fillMaxWidth().padding(top = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Общо", style = body(15.sp, 800, pal.ink), modifier = Modifier.weight(1f))
        Text(eur(m.total()), style = disp(20.sp, pal.ink))
    }
}

@Composable
private fun PayTab(key: String, onPaid: () -> Unit) {
    val pal = LocalPal.current
    val m = Store.month(key)
    val per = m.total() / APTS
    fun set(list: List<Int>, on: Boolean) {
        val p = m.paid.toMutableMap()
        list.forEach { a -> if (on) p.putIfAbsent(a, today()) else p.remove(a) }
        Store.setMonth(key, m.copy(paid = p), 0)
        if (on) onPaid()
    }
    for (a in 1..APTS) {
        val paidOn = m.paid[a]
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Апартамент $a", style = body(15.sp, 800, pal.ink))
                Text(eur(per) + (paidOn?.let { " · платено на ${shortDate(it)}" } ?: ""), style = body(12.sp, 600, pal.muted))
            }
            PaySwitch(paidOn != null) { set(listOf(a), paidOn == null) }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(pal.line))
    }
    Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        GhostButton("Всички платени", Modifier.weight(1f)) { set((1..APTS).toList(), true) }
        GhostButton("Изчисти отметките", Modifier.weight(1f)) { set((1..APTS).toList(), false) }
    }
}

@Composable
fun PaySwitch(on: Boolean, onToggle: () -> Unit) {
    val pal = LocalPal.current
    val bg by animateColorAsState(if (on) pal.goodSoft else pal.badSoft, label = "swbg")
    val fg by animateColorAsState(if (on) pal.good else pal.bad, label = "swfg")
    val x by animateDpAsState(if (on) 90.dp else 0.dp, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium), label = "swx")
    Box(Modifier.width(128.dp).height(38.dp).clip(RoundedCornerShape(99.dp)).background(bg).bounceClick(onClick = onToggle), contentAlignment = Alignment.CenterStart) {
        Box(Modifier.offset(x = 5.dp + x).size(28.dp).clip(CircleShape).background(fg))
        Text(
            if (on) "Платено" else "Неплатено", style = body(13.sp, 800, fg),
            modifier = Modifier.fillMaxWidth().padding(start = if (on) 14.dp else 40.dp, end = if (on) 40.dp else 10.dp),
            textAlign = if (on) TextAlign.Start else TextAlign.Start
        )
    }
}

@Composable
private fun HistoryTab(current: String, onPick: (String) -> Unit) {
    val pal = LocalPal.current
    val keys = Store.months.keys.sortedDescending()
    if (keys.isEmpty()) { Text("Още няма запазени месеци.", style = body(14.sp, 600, pal.muted), modifier = Modifier.padding(vertical = 16.dp)); return }
    keys.forEach { k ->
        val m = Store.months[k] ?: return@forEach
        val p = m.paidCount()
        Column(
            Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (k == current) pal.accentSoft else pal.field)
                .then(if (k == current) Modifier.border(2.dp, pal.accent, RoundedCornerShape(14.dp)) else Modifier)
                .bounceClick { onPick(k) }.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(monthLabel(k), style = body(15.sp, 800, pal.ink))
                Text(" · платили $p от $APTS", style = body(12.sp, 600, pal.muted), modifier = Modifier.weight(1f))
                Text(eur(m.total()), style = body(15.sp, 800, pal.ink))
            }
            val w by animateFloatAsState(p / APTS.toFloat(), label = "hb")
            Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(9.dp)).background(pal.line)) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(w).clip(RoundedCornerShape(9.dp)).background(pal.good))
            }
        }
    }
}

@Suppress("unused")
private val unusedColor = Color.Unspecified

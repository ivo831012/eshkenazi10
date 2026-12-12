@file:OptIn(ExperimentalLayoutApi::class)

package bg.anastasov.eshkenazi10

import android.app.DatePickerDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import java.time.LocalDate

data class Kind(val name: String, val color: Color, val icon: ImageVector)
val CATS = linkedMapOf(
    "lift" to Kind("Асансьор", Color(0xFF3FA7C1), Ico.lift),
    "clean" to Kind("Почистване", Color(0xFF4FA866), Ico.clean),
    "power" to Kind("Ток", Color(0xFFE39B26), Ico.power),
    "water" to Kind("ВиК", Color(0xFF3F7FC1), Ico.water),
    "gas" to Kind("Газ", Color(0xFFE2725B), Ico.gas),
    "other" to Kind("Друго", Color(0xFF7A6FD0), Ico.person)
)
val KINDS = linkedMapOf(
    "party" to Kind("Партида", Color(0xFF0E6B5E), Ico.party),
    "pass" to Kind("Парола", Color(0xFFD4669B), Ico.key),
    "cam" to Kind("Камери", Color(0xFF5468C9), Ico.cam),
    "other" to Kind("Друго", Color(0xFF7A8A86), Ico.doc)
)

fun copyText(ctx: Context, text: String) {
    ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Ешкенази 10", text))
    Store.say("Копирано")
}

sealed class EdTarget { data class C(val item: Contact?) : EdTarget(); data class D(val item: Doc?) : EdTarget(); data class R(val item: Reminder?) : EdTarget() }

@Composable
fun VaultScreen(onClose: () -> Unit, onOwnerKey: () -> Unit) {
    val pal = LocalPal.current
    var tab by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<EdTarget?>(null) }
    val v = Store.vault
    ScreenFrame {
        Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
            Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SheetHeader("Входът", onClose) {
                    if (v != null) IconBtn(Ico.lock, { Store.lock(); Store.say("Заключено") })
                }
                if (v != null) Tabs(listOf("Контакти", "Документи", "Напомняния"), tab) { tab = it }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(pal.line))
            Box(Modifier.weight(1f)) {
                AnimatedContent(targetState = if (v == null) -1 else tab, transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(120)) }, label = "vtab") { t ->
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 8.dp)) {
                        when (t) {
                            -1 -> LockPanel()
                            0 -> ContactsList { editing = it }
                            1 -> DocsList { editing = it }
                            else -> RemindersList { editing = it }
                        }
                        Spacer(Modifier.height(24.dp))
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(pal.line))
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Разработено от Ивайло Анастасов · v${BuildConfig.VERSION_NAME}", style = body(12.sp, 600, pal.muted), modifier = Modifier.weight(1f))
                if (!Store.isOwner) Text("Вход за домоуправителя", style = body(12.sp, 800, pal.accent), modifier = Modifier.bounceClick(onClick = onOwnerKey))
            }
        }
    }
    editing?.let { EditorDialog(it) { editing = null } }
}

@Composable
private fun LockPanel() {
    val pal = LocalPal.current
    val scope = rememberCoroutineScope()
    var pass by remember { mutableStateOf("") }
    var pass2 by remember { mutableStateOf("") }
    var keep by remember { mutableStateOf(true) }
    var err by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val shake = remember { Animatable(0f) }
    val creating = Store.loaded && Store.vaultRaw == null
    Column(Modifier.fillMaxWidth().offset(x = shake.value.dp).padding(top = 26.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(78.dp).clip(RoundedCornerShape(24.dp)).background(Brush.linearGradient(listOf(P.deep, P.mid))), contentAlignment = Alignment.Center) { Ic(Ico.lock, P.amber, 38.dp) }
        when {
            !Store.loaded -> Text("Зарежда…", style = disp(18.sp, pal.ink))
            creating && !Store.isOwner -> {
                Text("Още няма нищо тук", style = disp(18.sp, pal.ink), textAlign = TextAlign.Center)
                Text("Тук ще са телефоните за поддръжка, документите и напомнянията на входа. Домоуправителят ще ги добави.", style = body(13.sp, 500, pal.muted), textAlign = TextAlign.Center)
            }
            creating -> {
                Text("Създай парола за входа", style = disp(18.sp, pal.ink), textAlign = TextAlign.Center)
                Text("С нея съседите отварят контактите, документите и напомнянията. Всичко се шифрова на телефона и в GitHub стои само неразбираем текст. Ползвай поне 10 знака, например няколко думи. Ако я забравиш, съдържанието не може да се възстанови.", style = body(13.sp, 500, pal.muted), textAlign = TextAlign.Center)
                Field(pass, { pass = it }, Modifier.fillMaxWidth(), placeholder = "Нова парола", password = true, align = TextAlign.Center)
                Field(pass2, { pass2 = it }, Modifier.fillMaxWidth(), placeholder = "Повтори паролата", password = true, align = TextAlign.Center)
                if (err.isNotEmpty()) Text(err, style = body(13.sp, 700, pal.bad))
                BigButton(if (busy) "Създава…" else "Създай", enabled = !busy) {
                    when {
                        pass.length < 10 -> err = "Паролата трябва да е поне 10 знака"
                        pass != pass2 -> err = "Двете пароли не съвпадат"
                        else -> { busy = true; err = ""; scope.launch { val e = Store.createVault(pass); busy = false; if (e != null) err = e else Store.say("Паролата е създадена") } }
                    }
                }
            }
            else -> {
                Text("Входът е заключен", style = disp(18.sp, pal.ink))
                Text("Въведи паролата на входа, за да видиш контактите, документите и напомнянията.", style = body(13.sp, 500, pal.muted), textAlign = TextAlign.Center)
                Field(pass, { pass = it }, Modifier.fillMaxWidth(), placeholder = "Парола", password = true, align = TextAlign.Center)
                Row(Modifier.bounceClick { keep = !keep }, verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(20.dp).clip(RoundedCornerShape(6.dp)).background(if (keep) pal.accent else pal.field).border(1.5.dp, pal.accent, RoundedCornerShape(6.dp)), contentAlignment = Alignment.Center) {
                        if (keep) Ic(Ico.check, pal.surface, 14.dp)
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("Запомни на този телефон", style = body(13.sp, 600, pal.muted))
                }
                if (err.isNotEmpty()) Text(err, style = body(13.sp, 700, pal.bad))
                BigButton(if (busy) "Проверява…" else "Отключи", enabled = !busy && pass.isNotEmpty()) {
                    busy = true; err = ""
                    scope.launch {
                        val ok = Store.unlock(pass, keep)
                        busy = false
                        if (!ok) {
                            err = "Грешна парола"
                            for (x in listOf(-10f, 10f, -6f, 6f, 0f)) shake.animateTo(x, tween(60))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ItemCard(
    index: Int, color: Color, icon: ImageVector, title: String, onTap: (() -> Unit)?, dim: Boolean = false,
    actions: @Composable () -> Unit = {}, value: @Composable () -> Unit = {}, note: String = ""
) {
    val pal = LocalPal.current
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(index * 40L); appear.animateTo(1f, tween(320)) }
    Row(
        Modifier.padding(top = 8.dp).fillMaxWidth().offset(y = ((1f - appear.value) * 10).dp).scale(0.98f + appear.value * 0.02f)
            .clip(RoundedCornerShape(16.dp)).background(pal.field.copy(alpha = if (dim) 0.6f else 1f))
            .then(if (onTap != null) Modifier.bounceClick(onClick = onTap) else Modifier).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(color), contentAlignment = Alignment.Center) { Ic(icon, Color.White, 22.dp) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = body(15.sp, 800, pal.ink.copy(alpha = if (dim) 0.6f else 1f)))
            value()
            if (note.isNotBlank()) Text(note, style = body(12.sp, 600, pal.muted), modifier = Modifier.padding(top = 2.dp))
        }
        Spacer(Modifier.width(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { actions() }
    }
}

@Composable
private fun AddButton(text: String, onClick: () -> Unit) {
    if (!Store.isOwner) return
    val pal = LocalPal.current
    Box(
        Modifier.padding(top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).border(1.5.dp, pal.accent, RoundedCornerShape(14.dp)).bounceClick(onClick = onClick).padding(12.dp),
        contentAlignment = Alignment.Center
    ) { Text("+ $text", style = body(14.sp, 800, pal.accent)) }
}

@Composable
private fun Empty(text: String) {
    Text(text, style = body(14.sp, 500, LocalPal.current.muted), modifier = Modifier.padding(vertical = 16.dp))
}

@Composable
private fun ContactsList(onEdit: (EdTarget) -> Unit) {
    val pal = LocalPal.current
    val ctx = LocalContext.current
    val list = Store.vault?.contacts ?: return
    if (list.isEmpty()) Empty("Още няма контакти." + if (Store.isOwner) " Добави телефона за асансьора, чистачите и др." else "")
    list.forEachIndexed { i, c ->
        val k = CATS[c.cat] ?: CATS.getValue("other")
        val tel = c.phone.filter { it.isDigit() || it == '+' }
        ItemCard(i, k.color, k.icon, c.name.ifBlank { k.name }, if (Store.isOwner) ({ onEdit(EdTarget.C(c)) }) else null,
            actions = {
                if (tel.isNotEmpty()) {
                    IconBtn(Ico.copy, { copyText(ctx, c.phone) }, bg = pal.surface)
                    IconBtn(Ico.phone, { ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$tel"))) }, tint = Color.White, bg = pal.good)
                }
            },
            value = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(c.phone.ifBlank { "—" }, style = body(15.sp, 700, pal.ink))
                    Spacer(Modifier.width(8.dp))
                    Text(k.name, style = body(12.sp, 600, pal.muted))
                }
            }, note = c.note)
    }
    AddButton("Добави контакт") { onEdit(EdTarget.C(null)) }
}

@Composable
private fun DocsList(onEdit: (EdTarget) -> Unit) {
    val pal = LocalPal.current
    val ctx = LocalContext.current
    val shown = remember { mutableStateMapOf<String, Boolean>() }
    val list = Store.vault?.docs ?: return
    if (list.isEmpty()) Empty("Още няма документи." + if (Store.isOwner) " Добави партидни номера, пароли за камерите и др." else "")
    list.forEachIndexed { i, d ->
        val k = KINDS[d.kind] ?: KINDS.getValue("other")
        val secret = d.kind == "pass" || d.kind == "cam"
        val show = !secret || shown[d.id] == true
        ItemCard(i, k.color, k.icon, d.title.ifBlank { k.name }, if (Store.isOwner) ({ onEdit(EdTarget.D(d)) }) else null,
            actions = {
                if (secret) IconBtn(if (show) Ico.eyeOff else Ico.eye, { shown[d.id] = !show }, bg = pal.surface)
                if (d.value.isNotEmpty()) IconBtn(Ico.copy, { copyText(ctx, d.value) }, bg = pal.surface)
            },
            value = { Text(if (show) d.value.ifBlank { "—" } else "••••••••", style = body(15.sp, 700, pal.ink).copy(fontFamily = FontFamily.Monospace)) },
            note = d.note)
    }
    AddButton("Добави документ") { onEdit(EdTarget.D(null)) }
}

@Composable
private fun RemindersList(onEdit: (EdTarget) -> Unit) {
    val pal = LocalPal.current
    var showDone by remember { mutableStateOf(false) }
    val v = Store.vault ?: return
    val open = v.reminders.filter { !it.done }.sortedBy { it.date.ifEmpty { "9" } }
    val done = v.reminders.filter { it.done }.sortedByDescending { it.doneAt ?: "" }
    @Composable
    fun card(i: Int, r: Reminder) {
        val (lvl, txt) = dueInfo(r.date)
        val color = when { r.done -> Color(0xFF7A8A86); lvl == Due.LATE -> Color(0xFFC2412D); lvl == Due.SOON -> Color(0xFFE39B26); else -> Color(0xFF0E6B5E) }
        ItemCard(i, color, Ico.bell, r.title, if (Store.isOwner) ({ onEdit(EdTarget.R(r)) }) else null, dim = r.done,
            actions = {
                if (Store.isOwner && !r.done) {
                    Box(Modifier.clip(RoundedCornerShape(12.dp)).background(pal.goodSoft).bounceClick {
                        val upd = if (r.repeat > 0) r.copy(date = addMonths(r.date.ifEmpty { today() }, r.repeat), last = today()) else r.copy(done = true, doneAt = today())
                        Store.saveVault(v.copy(reminders = v.reminders.map { if (it.id == r.id) upd else it }), if (r.repeat > 0) "Следващият път: ${longDate(upd.date)}" else "Отбелязано като направено")
                    }.padding(horizontal = 11.dp, vertical = 9.dp)) { Text("Направено", style = body(12.5.sp, 800, pal.good)) }
                }
            },
            value = {
                if (r.done) Text("Направено на ${longDate(r.doneAt ?: "")}", style = body(12.sp, 600, pal.muted))
                else FlowRow(verticalArrangement = Arrangement.spacedBy(2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val (cbg, cfg) = when (lvl) { Due.LATE -> pal.badSoft to pal.bad; Due.SOON -> pal.warnSoft to pal.warn; else -> pal.accentSoft to pal.accent }
                    Text(txt, style = body(11.5.sp, 800, cfg), modifier = Modifier.clip(RoundedCornerShape(99.dp)).background(cbg).padding(horizontal = 9.dp, vertical = 2.dp))
                    Text(longDate(r.date) + if (r.repeat > 0) " · " + repeatName(r.repeat).lowercase() else "", style = body(12.sp, 600, pal.muted))
                }
            }, note = r.note)
    }
    if (open.isEmpty()) Empty("Няма предстоящи напомняния." + if (Store.isOwner) " Добави профилактика на котлите, почистване на септичната яма и др." else "")
    open.forEachIndexed { i, r -> card(i, r) }
    AddButton("Добави напомняне") { onEdit(EdTarget.R(null)) }
    if (done.isNotEmpty()) {
        Row(Modifier.padding(top = 20.dp).fillMaxWidth()) {
            Text("НАПРАВЕНИ (${done.size})", style = label(pal.muted), modifier = Modifier.weight(1f))
            Text(if (showDone) "СКРИЙ" else "ПОКАЖИ", style = label(pal.accent), modifier = Modifier.bounceClick { showDone = !showDone })
        }
        if (showDone) done.forEachIndexed { i, r -> card(i, r) }
    }
}

@Composable
private fun Chips(options: List<Triple<String, String, ImageVector?>>, selected: String, onPick: (String) -> Unit) {
    val pal = LocalPal.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { (value, name, icon) ->
            val on = value == selected
            Row(
                Modifier.clip(RoundedCornerShape(99.dp)).background(if (on) pal.accent else Color.Transparent)
                    .border(1.5.dp, if (on) pal.accent else pal.line, RoundedCornerShape(99.dp)).bounceClick { onPick(value) }.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (icon != null) { Ic(icon, if (on) pal.surface else pal.ink, 15.dp); Spacer(Modifier.width(6.dp)) }
                Text(name, style = body(13.sp, 700, if (on) pal.surface else pal.ink))
            }
        }
    }
}

@Composable
private fun FieldLabel(text: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(text, style = body(12.sp, 800, LocalPal.current.muted))
        content()
    }
}

@Composable
private fun EditorDialog(target: EdTarget, onDismiss: () -> Unit) {
    val pal = LocalPal.current
    val ctx = LocalContext.current
    val v = Store.vault ?: return
    var kind by remember { mutableStateOf(when (target) { is EdTarget.C -> target.item?.cat ?: "lift"; is EdTarget.D -> target.item?.kind ?: "party"; is EdTarget.R -> (target.item?.repeat ?: 12).toString() }) }
    var a by remember { mutableStateOf(when (target) { is EdTarget.C -> target.item?.name ?: ""; is EdTarget.D -> target.item?.title ?: ""; is EdTarget.R -> target.item?.title ?: "" }) }
    var b by remember { mutableStateOf(when (target) { is EdTarget.C -> target.item?.phone ?: ""; is EdTarget.D -> target.item?.value ?: ""; is EdTarget.R -> target.item?.date ?: today() }) }
    var note by remember { mutableStateOf(when (target) { is EdTarget.C -> target.item?.note ?: ""; is EdTarget.D -> target.item?.note ?: ""; is EdTarget.R -> target.item?.note ?: "" }) }
    var err by remember { mutableStateOf("") }
    var armed by remember { mutableStateOf(false) }
    val isNew = when (target) { is EdTarget.C -> target.item == null; is EdTarget.D -> target.item == null; is EdTarget.R -> target.item == null }
    val appear = remember { Animatable(0.92f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium)) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.padding(16.dp).widthIn(max = 440.dp).fillMaxWidth().scale(appear.value).clip(RoundedCornerShape(24.dp)).background(pal.surface)
                .verticalScroll(rememberScrollState()).padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (target) {
                is EdTarget.C -> {
                    Text(if (isNew) "Нов контакт" else "Контакт", style = disp(18.sp, pal.ink))
                    FieldLabel("Вид") { Chips(CATS.map { Triple(it.key, it.value.name, it.value.icon) }, kind) { kind = it } }
                    FieldLabel("Име или фирма") { Field(a, { a = it }, Modifier.fillMaxWidth(), placeholder = "напр. Асансьорен сервиз „Лифт“") }
                    FieldLabel("Телефон") { Field(b, { b = it }, Modifier.fillMaxWidth(), placeholder = "0888 123 456", keyboard = KeyboardType.Phone) }
                    FieldLabel("Бележка") { Field(note, { note = it }, Modifier.fillMaxWidth(), placeholder = "Работно време, лице за контакт…", singleLine = false, minHeight = 56.dp) }
                }
                is EdTarget.D -> {
                    Text(if (isNew) "Нов документ" else "Документ", style = disp(18.sp, pal.ink))
                    FieldLabel("Вид") { Chips(KINDS.map { Triple(it.key, it.value.name, it.value.icon) }, kind) { kind = it } }
                    FieldLabel("Заглавие") { Field(a, { a = it }, Modifier.fillMaxWidth(), placeholder = "напр. Партида за ток – общи части") }
                    FieldLabel("Номер, парола или текст") { Field(b, { b = it }, Modifier.fillMaxWidth(), placeholder = "напр. 1234567890") }
                    FieldLabel("Бележка") { Field(note, { note = it }, Modifier.fillMaxWidth(), placeholder = "Потребител, доставчик, къде се плаща…", singleLine = false, minHeight = 56.dp) }
                }
                is EdTarget.R -> {
                    Text(if (isNew) "Ново напомняне" else "Напомняне", style = disp(18.sp, pal.ink))
                    FieldLabel("Какво") { Field(a, { a = it }, Modifier.fillMaxWidth(), placeholder = "напр. Профилактика на газовите котли") }
                    FieldLabel("Кога") {
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(pal.field).bounceClick {
                                val d = runCatching { LocalDate.parse(b) }.getOrDefault(LocalDate.now())
                                DatePickerDialog(ctx, { _, y, m, day -> b = LocalDate.of(y, m + 1, day).toString() }, d.year, d.monthValue - 1, d.dayOfMonth).show()
                            }.padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Ic(Ico.bell, pal.accent, 18.dp); Spacer(Modifier.width(10.dp))
                            Text(if (b.isEmpty()) "Избери дата" else longDate(b), style = body(15.sp, 700, pal.ink))
                        }
                    }
                    FieldLabel("Повтаряне") { Chips(REPEATS.map { Triple(it.first.toString(), it.second, null) }, kind) { kind = it } }
                    FieldLabel("Бележка") { Field(note, { note = it }, Modifier.fillMaxWidth(), placeholder = "Фирма, телефон, цена…", singleLine = false, minHeight = 56.dp) }
                }
            }
            if (err.isNotEmpty()) Text(err, style = body(13.sp, 700, pal.bad))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GhostButton("Отказ", Modifier.weight(1f), onClick = onDismiss)
                BigButton("Запази", Modifier.weight(1f)) {
                    val nv: Vault? = when (target) {
                        is EdTarget.C -> if (a.isBlank() && b.isBlank()) { err = "Въведи име или телефон"; null } else {
                            val item = (target.item ?: Contact(newId())).copy(cat = kind, name = a.trim(), phone = b.trim(), note = note.trim())
                            v.copy(contacts = if (target.item == null) v.contacts + item else v.contacts.map { if (it.id == item.id) item else it })
                        }
                        is EdTarget.D -> if (a.isBlank()) { err = "Въведи заглавие"; null } else {
                            val item = (target.item ?: Doc(newId())).copy(kind = kind, title = a.trim(), value = b.trim(), note = note.trim())
                            v.copy(docs = if (target.item == null) v.docs + item else v.docs.map { if (it.id == item.id) item else it })
                        }
                        is EdTarget.R -> if (a.isBlank()) { err = "Напиши какво да се направи"; null } else if (b.isBlank()) { err = "Избери дата"; null } else {
                            val item = (target.item ?: Reminder(newId())).copy(title = a.trim(), date = b, repeat = kind.toIntOrNull() ?: 0, note = note.trim())
                            v.copy(reminders = if (target.item == null) v.reminders + item else v.reminders.map { if (it.id == item.id) item else it })
                        }
                    }
                    if (nv != null) { Store.saveVault(nv); onDismiss() }
                }
            }
            if (!isNew) {
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (armed) pal.bad else pal.badSoft).bounceClick {
                        if (!armed) { armed = true; return@bounceClick }
                        val nv = when (target) {
                            is EdTarget.C -> v.copy(contacts = v.contacts.filter { it.id != target.item?.id })
                            is EdTarget.D -> v.copy(docs = v.docs.filter { it.id != target.item?.id })
                            is EdTarget.R -> v.copy(reminders = v.reminders.filter { it.id != target.item?.id })
                        }
                        Store.saveVault(nv, "Изтрито"); onDismiss()
                    }.padding(13.dp),
                    contentAlignment = Alignment.Center
                ) { Text(if (armed) "Натисни пак, за да изтриеш" else "Изтрий", style = body(14.sp, 800, if (armed) Color.White else pal.bad)) }
            }
        }
    }
}

@Suppress("unused") private val keepRotate = Modifier.rotate(0f)
@Suppress("unused") private val keepSlide = slideInVertically()
@Suppress("unused") private val keepCircle = CircleShape

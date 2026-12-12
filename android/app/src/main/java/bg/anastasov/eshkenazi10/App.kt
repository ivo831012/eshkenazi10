package bg.anastasov.eshkenazi10

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun App(openVaultAtStart: Boolean) {
    val pal = if (isSystemInDarkTheme()) DarkPal else LightPal
    CompositionLocalProvider(LocalPal provides pal) {
        var key by remember { mutableStateOf(monthKey()) }
        var edit by remember { mutableStateOf(false) }
        var vault by remember { mutableStateOf(openVaultAtStart) }
        var settings by remember { mutableStateOf(false) }
        var tokenAsk by remember { mutableStateOf<(() -> Unit)?>(null) }
        var wiggle by remember { mutableIntStateOf(0) }

        LaunchedEffect(Unit) { if (!Store.offline) while (true) { if (!edit) Store.refresh(); delay(180_000) } }
        LaunchedEffect(Unit) { if (!Store.offline) { delay(1500); Store.checkUpdate() } }

        BackHandler(enabled = edit || vault || settings) { when { settings -> settings = false; vault -> vault = false; else -> edit = false } }

        Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(pal.bg2, pal.bg), radius = 1600f)).background(pal.bg.copy(alpha = 0f))) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).systemBarsPadding().padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(Modifier.widthIn(max = 600.dp)) {
                    Poster(
                        key, onPrev = { key = shiftMonth(key, -1) }, onNext = { key = shiftMonth(key, 1) },
                        onPiggy = { if (Store.isOwner) edit = true else tokenAsk = { edit = true } },
                        onVault = { vault = true }, wiggle = wiggle
                    )
                }
                Store.update?.let { u ->
                    Row(
                        Modifier.widthIn(max = 600.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(pal.accentSoft).bounceClick { settings = true }.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Ic(Ico.download, pal.accent, 20.dp)
                        Spacer(Modifier.size(10.dp))
                        Text("Има нова версия ${u.name}. Натисни, за да обновиш.", style = body(14.sp, 700, pal.ink), modifier = Modifier.weight(1f))
                    }
                }
                Row(Modifier.widthIn(max = 600.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(Store.status, style = body(12.sp, 600, pal.muted), modifier = Modifier.weight(1f))
                    IconBtn(Ico.sliders, { settings = true }, bg = pal.surface)
                }
                Text("Разработено от Ивайло Анастасов · v${BuildConfig.VERSION_NAME}", style = body(12.sp, 600, pal.muted), textAlign = TextAlign.Center)
            }

            Overlay(edit) { EditScreen(key, { key = it }, { edit = false }, { wiggle++ }) }
            Overlay(vault) { VaultScreen({ vault = false }, { tokenAsk = { } }) }
            Overlay(settings) { SettingsScreen({ settings = false }, { tokenAsk = { } }) }

            ToastHost()
        }
        tokenAsk?.let { then -> TokenDialog({ tokenAsk = null }) { tokenAsk = null; then() } }
    }
}

@Composable
private fun Overlay(visible: Boolean, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible,
        enter = slideInVertically(spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)) { it } + fadeIn(tween(200)),
        exit = slideOutVertically(tween(260)) { it } + fadeOut(tween(200))
    ) { content() }
}

@Composable
private fun ToastHost() {
    val t = Store.toast
    var shown by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(t) { if (t != null) { shown = t.first; delay(2200); shown = null } }
    val pal = LocalPal.current
    Box(Modifier.fillMaxSize().navigationBarsPadding().padding(bottom = 24.dp), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(shown != null, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
            Text(shown ?: "", style = body(13.sp, 700, pal.surface), modifier = Modifier.clip(RoundedCornerShape(99.dp)).background(pal.ink).padding(horizontal = 18.dp, vertical = 10.dp))
        }
    }
}

@Composable
fun TokenDialog(onDismiss: () -> Unit, onOk: () -> Unit) {
    val pal = LocalPal.current
    val scope = rememberCoroutineScope()
    var t by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.padding(16.dp).widthIn(max = 400.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(pal.surface).padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Ключ за попълване", style = disp(18.sp, pal.ink))
            Text("Само домоуправителят може да попълва сметки, плащания и данните във „Входът“. Постави ключа си от GitHub. Телефонът ще го запомни.", style = body(13.sp, 500, pal.muted))
            Field(t, { t = it.trim() }, Modifier.fillMaxWidth(), placeholder = "github_pat_…", password = true, align = TextAlign.Center)
            if (err.isNotEmpty()) Text(err, style = body(13.sp, 700, pal.bad))
            BigButton(if (busy) "Проверява…" else "Отключи", enabled = !busy && t.isNotEmpty()) {
                busy = true; err = ""
                scope.launch {
                    val ok = Store.checkToken(t)
                    busy = false
                    if (ok) { Store.saveToken(t); Store.refresh(); onOk() } else err = "Този ключ не дава достъп до таблото"
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(onClose: () -> Unit, onTokenAsk: () -> Unit) {
    val pal = LocalPal.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(-1f) }
    var msg by remember { mutableStateOf("") }
    ScreenFrame {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 12.dp)) { SheetHeader("Настройки", onClose) }
            Box(Modifier.fillMaxWidth().height(1.dp).background(pal.line))
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                SettingCard(Ico.download, "Обновления", "Инсталирана версия ${BuildConfig.VERSION_NAME}") {
                    val u = Store.update
                    when {
                        progress >= 0f -> {
                            Text("Изтегля… ${(progress * 100).toInt()}%", style = body(13.sp, 700, pal.ink))
                            Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(99.dp)).background(pal.line)) {
                                Box(Modifier.fillMaxHeight().fillMaxWidth(progress.coerceIn(0f, 1f)).clip(RoundedCornerShape(99.dp)).background(pal.accent))
                            }
                        }
                        u != null -> BigButton("Изтегли и инсталирай ${u.name}", icon = Ico.download) {
                            progress = 0f; msg = ""
                            scope.launch {
                                try {
                                    val f = File(ctx.cacheDir, "updates/eshkenazi10.apk")
                                    withContext(Dispatchers.IO) { Gh.download(u.url, f) { p -> progress = p } }
                                    progress = -1f
                                    install(ctx, f)
                                } catch (e: Exception) { progress = -1f; msg = "Не се изтегли. Провери връзката." }
                            }
                        }
                        else -> BigButton(if (checking) "Проверява…" else "Провери за обновление", icon = Ico.refresh, color = pal.accentSoft, textColor = pal.accent, enabled = !checking) {
                            checking = true; msg = ""
                            scope.launch { val r = Store.checkUpdate(); checking = false; if (r == null) msg = "Имаш последната версия." }
                        }
                    }
                    if (msg.isNotEmpty()) Text(msg, style = body(13.sp, 600, pal.muted))
                }
                SettingCard(Ico.key, "Ключ за попълване", if (Store.isOwner) "Въведен. Можеш да попълваш сметки, плащания и „Входът“." else "Няма. Нужен е само на домоуправителя.") {
                    if (Store.isOwner) GhostButton("Премахни ключа", Modifier.fillMaxWidth(), pal.bad) { Store.forgetToken(); Store.say("Ключът е премахнат") }
                    else BigButton("Постави ключ") { onTokenAsk() }
                }
                SettingCard(Ico.lock, "Парола на входа", if (Store.vault != null) "Отключено на този телефон." else "Заключено.") {
                    if (Store.vault != null) GhostButton("Заключи", Modifier.fillMaxWidth()) { Store.lock(); Store.say("Заключено") }
                }
                SettingCard(Ico.bell, "Известия", "Напомнянията от „Входът“ идват като известия около 9:00 сутринта: 7, 3 и 1 ден преди срока и в деня на срока. Нужно е входът да е отключен на телефона.") {
                    GhostButton("Настройки на известията", Modifier.fillMaxWidth()) {
                        ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName))
                    }
                }
                Text("Разработено от Ивайло Анастасов · v${BuildConfig.VERSION_NAME}", style = body(12.sp, 600, pal.muted), modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun SettingCard(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, text: String, content: @Composable () -> Unit) {
    val pal = LocalPal.current
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(pal.field).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(Brush.linearGradient(listOf(P.deep, P.mid))), contentAlignment = Alignment.Center) { Ic(icon, P.amber, 20.dp) }
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = body(15.sp, 800, pal.ink))
                Text(text, style = body(12.5.sp, 500, pal.muted))
            }
        }
        content()
    }
}

fun install(ctx: Context, file: File) {
    if (!ctx.packageManager.canRequestPackageInstalls()) {
        Store.say("Разреши инсталиране от това приложение и натисни пак")
        ctx.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}")))
        return
    }
    val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", file)
    ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
}

package bg.anastasov.eshkenazi10

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.time.Instant

/** App state shared by all screens; the source of truth is data.json in GitHub. */
object Store {
    private lateinit var app: Context
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val writeLock = Mutex()
    private val jobs = mutableMapOf<String, Job>()
    private val dirty = mutableSetOf<String>()

    val months = mutableStateMapOf<String, Month>()
    var loaded by mutableStateOf(false)
    var status by mutableStateOf("Зарежда…")
    var token by mutableStateOf("")
    var vaultRaw by mutableStateOf<JSONObject?>(null)
    var vault by mutableStateOf<Vault?>(null)
    var vaultPass by mutableStateOf("")
    var toast by mutableStateOf<Pair<String, Long>?>(null)
    var update by mutableStateOf<Gh.Release?>(null)
    var updateChecked by mutableStateOf(false)
    /** Screenshot tests run without network. */
    var offline = false

    private val prefs get() = app.getSharedPreferences("e10", Context.MODE_PRIVATE)
    private val cacheFile get() = File(app.filesDir, "data.json")
    val isOwner get() = token.isNotBlank()

    fun init(ctx: Context) {
        if (::app.isInitialized) return
        app = ctx.applicationContext
        token = prefs.getString("token", "") ?: ""
        vaultPass = prefs.getString("vp", "") ?: ""
        runCatching { apply(JSONObject(cacheFile.readText())); status = "Последно заредено" }
    }

    fun say(text: String) { toast = text to System.currentTimeMillis() }

    fun month(key: String): Month = months[key] ?: defaultsFor(key, months)

    private fun apply(data: JSONObject) {
        val m = data.optJSONObject("months") ?: JSONObject()
        val incoming = mutableMapOf<String, Month>()
        m.keys().forEach { k -> runCatching { incoming[k] = monthFromJson(m.getJSONObject(k)) } }
        months.keys.toList().forEach { k -> if (k !in incoming && k !in dirty) months.remove(k) }
        incoming.forEach { (k, v) -> if (k !in dirty) months[k] = v }
        val raw = data.optJSONObject("vault")
        val changed = raw?.optString("ct") != vaultRaw?.optString("ct")
        vaultRaw = raw
        loaded = true
        if (raw == null) vault = null else if (changed || vault == null) tryOpenVault()
    }

    private fun tryOpenVault() {
        val raw = vaultRaw ?: return
        val pass = vaultPass.ifEmpty { return }
        scope.launch {
            val v = withContext(Dispatchers.Default) { runCatching { VaultCrypto.open(raw, pass) }.getOrNull() }
            if (raw === vaultRaw) vault = v
        }
    }

    suspend fun refresh() {
        try {
            val data = withContext(Dispatchers.IO) { Gh.read(token.ifBlank { null }).first }
            withContext(Dispatchers.IO) { runCatching { cacheFile.writeText(data.toString()) } }
            if (dirty.isEmpty()) apply(data)
            status = if (months.isEmpty()) "Още няма въведени месеци" else "Актуално"
        } catch (e: Exception) {
            status = "Няма връзка. Показвам последно заредените данни."
        }
    }

    /* ---------- bills ---------- */
    fun setMonth(key: String, m: Month, delayMs: Long = 1500) {
        months[key] = m.copy(updated = Instant.now().toString())
        dirty += key
        status = "Записва се…"
        jobs[key]?.cancel()
        val job = scope.launch {
            delay(delayMs)
            val snap = months[key] ?: return@launch
            try {
                writeLock.withLock {
                    val data = withContext(Dispatchers.IO) {
                        Gh.write(token, "${monthLabel(key)}: обновяване") { it.getJSONObject("months").put(key, monthToJson(snap)) }
                    }
                    withContext(Dispatchers.IO) { runCatching { cacheFile.writeText(data.toString()) } }
                }
                status = "Записано"
            } catch (e: AuthError) {
                status = "Ключът не важи. Постави нов в Настройки."
            } catch (e: Exception) {
                status = "Не се записа. Провери връзката."
            }
        }
        jobs[key] = job
        job.invokeOnCompletion { if (jobs[key] === job) { dirty -= key; jobs.remove(key) } }
    }

    /* ---------- owner key ---------- */
    suspend fun checkToken(t: String): Boolean = withContext(Dispatchers.IO) { runCatching { Gh.canWrite(t) }.getOrDefault(false) }
    fun saveToken(t: String) { token = t; prefs.edit().putString("token", t).apply() }
    fun forgetToken() { token = ""; prefs.edit().remove("token").apply() }

    /* ---------- vault ---------- */
    suspend fun unlock(pass: String, remember: Boolean): Boolean {
        val raw = vaultRaw ?: return false
        val v = withContext(Dispatchers.Default) { runCatching { VaultCrypto.open(raw, pass) }.getOrNull() } ?: run { VaultCrypto.forget(); return false }
        vault = v; vaultPass = pass
        if (remember) prefs.edit().putString("vp", pass).apply()
        return true
    }

    fun lock() { vault = null; vaultPass = ""; VaultCrypto.forget(); prefs.edit().remove("vp").apply() }

    suspend fun createVault(pass: String): String? {
        return try {
            val fresh = Vault()
            val sealed = withContext(Dispatchers.Default) { VaultCrypto.seal(fresh, pass) }
            writeLock.withLock { withContext(Dispatchers.IO) { Gh.write(token, "Входът: обновяване") { it.put("vault", sealed) } } }
            vaultRaw = sealed; vault = fresh; vaultPass = pass
            prefs.edit().putString("vp", pass).apply()
            null
        } catch (e: AuthError) { "Ключът от GitHub не важи. Постави нов в Настройки." } catch (e: Exception) { "Не се записа. Провери връзката." }
    }

    fun saveVault(v: Vault, message: String = "Записано") {
        vault = v
        val raw = vaultRaw ?: return
        val pass = vaultPass
        scope.launch {
            try {
                val sealed = withContext(Dispatchers.Default) { VaultCrypto.seal(v, pass, raw.getString("salt"), raw.optInt("iter", VaultCrypto.ITER)) }
                writeLock.withLock { withContext(Dispatchers.IO) { Gh.write(token, "Входът: обновяване") { it.put("vault", sealed) } } }
                vaultRaw = sealed
                say(message)
            } catch (e: AuthError) { say("Ключът не важи. Постави нов в Настройки.") } catch (e: Exception) { say("Не се записа. Провери връзката.") }
        }
    }

    fun dueSoon(): Int = vault?.reminders?.count { !it.done && (daysUntil(it.date) ?: 99) <= 7 } ?: 0

    /* ---------- updates ---------- */
    suspend fun checkUpdate(): Gh.Release? {
        val r = withContext(Dispatchers.IO) { runCatching { Gh.latestRelease() }.getOrNull() }
        updateChecked = true
        update = r?.takeIf { it.code > BuildConfig.VERSION_CODE }
        return update
    }
}

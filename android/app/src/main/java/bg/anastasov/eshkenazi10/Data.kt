package bg.anastasov.eshkenazi10

import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.floor
import kotlin.math.roundToInt

const val APTS = 7
val MONTHS = listOf("Януари", "Февруари", "Март", "Април", "Май", "Юни", "Юли", "Август", "Септември", "Октомври", "Ноември", "Декември")
private val MONTHS_GEN = listOf("януари", "февруари", "март", "април", "май", "юни", "юли", "август", "септември", "октомври", "ноември", "декември")

/* ---------- bills ---------- */
data class Bill(
    val id: String,
    val name: String,
    val fixed: Boolean,
    val hasQty: Boolean = false,
    val qty: String = "1",
    val price: String = ""
)

data class Month(val items: List<Bill>, val paid: Map<Int, String> = emptyMap(), val updated: String? = null)

val BASE = listOf(
    Bill("clean", "Почистване", fixed = true, hasQty = true, qty = "2", price = "30"),
    Bill("lift", "Асансьор", fixed = true, price = "60"),
    Bill("power", "Ток (общи части)", fixed = true),
    Bill("liftpower", "Ток асансьор", fixed = true),
    Bill("other", "Други", fixed = false)
)
private val KEEP = setOf("clean", "lift")

fun num(s: String?): Double = s?.replace(" ", "")?.replace(" ", "")?.replace(",", ".")?.toDoubleOrNull() ?: 0.0
fun Bill.total(): Double = (if (hasQty) num(qty) else 1.0) * num(price)
fun Month.total(): Double = items.sumOf { it.total() }
fun Month.paidCount(): Int = paid.count { it.value.isNotEmpty() }

private val nf = NumberFormat.getNumberInstance(Locale("bg", "BG")).apply { minimumFractionDigits = 2; maximumFractionDigits = 2 }
fun eur(d: Double): String = nf.format(d) + " €"
fun qtyText(s: String): String { val d = num(s); return if (d == floor(d)) d.toLong().toString() else d.toString().replace('.', ',') }

fun monthKey(d: LocalDate = LocalDate.now()): String = "%04d-%02d".format(d.year, d.monthValue)
fun monthLabel(key: String): String { val (y, m) = key.split("-").map { it.toInt() }; return "${MONTHS[m - 1]} $y" }
fun shiftMonth(key: String, by: Int): String { val (y, m) = key.split("-").map { it.toInt() }; return monthKey(LocalDate.of(y, m, 1).plusMonths(by.toLong())) }

fun defaultsFor(key: String, months: Map<String, Month>): Month {
    val prev = months.keys.filter { it < key }.maxOrNull()?.let { months[it] }
    val items = BASE.map { b ->
        val p = prev?.items?.firstOrNull { it.id == b.id }
        if (p != null && b.id in KEEP) b.copy(qty = p.qty, price = p.price) else b
    }
    return Month(items)
}

private fun anyStr(v: Any?): String = when {
    v == null || v == JSONObject.NULL -> ""
    v is Number -> { val d = v.toDouble(); if (d == floor(d)) d.toLong().toString() else d.toString() }
    else -> v.toString()
}

fun monthFromJson(o: JSONObject): Month {
    val arr = o.optJSONArray("items") ?: JSONArray()
    val items = (0 until arr.length()).map { i ->
        val b = arr.getJSONObject(i)
        Bill(
            id = b.optString("id", "x$i"),
            name = b.optString("name", ""),
            fixed = b.optBoolean("fixed", false),
            hasQty = b.optBoolean("hasQty", false),
            qty = anyStr(b.opt("qty")).ifEmpty { "1" },
            price = anyStr(b.opt("price"))
        )
    }
    val paid = mutableMapOf<Int, String>()
    o.optJSONObject("paid")?.let { p -> p.keys().forEach { k -> val v = anyStr(p.opt(k)); val n = k.toIntOrNull(); if (n != null && v.isNotEmpty() && v != "false") paid[n] = v } }
    return Month(items, paid, o.optString("updated").takeIf { it.isNotEmpty() })
}

fun monthToJson(m: Month): JSONObject = JSONObject().apply {
    put("items", JSONArray().apply {
        m.items.forEach { b ->
            put(JSONObject().apply {
                put("id", b.id); put("name", b.name); put("fixed", b.fixed)
                if (b.hasQty) put("hasQty", true)
                put("qty", b.qty); put("price", b.price)
            })
        }
    })
    put("paid", JSONObject().apply { m.paid.forEach { (k, v) -> put(k.toString(), v) } })
    m.updated?.let { put("updated", it) }
}

/* ---------- vault ---------- */
data class Contact(val id: String, val cat: String = "lift", val name: String = "", val phone: String = "", val note: String = "")
data class Doc(val id: String, val kind: String = "party", val title: String = "", val value: String = "", val note: String = "")
data class Reminder(
    val id: String, val title: String = "", val date: String = "", val repeat: Int = 0, val note: String = "",
    val done: Boolean = false, val doneAt: String? = null, val last: String? = null
)
data class Vault(val contacts: List<Contact> = emptyList(), val docs: List<Doc> = emptyList(), val reminders: List<Reminder> = emptyList())

fun vaultFromJson(o: JSONObject): Vault {
    fun arr(name: String) = o.optJSONArray(name) ?: JSONArray()
    val c = arr("contacts"); val d = arr("docs"); val r = arr("reminders")
    return Vault(
        contacts = (0 until c.length()).map { i -> c.getJSONObject(i).let { Contact(it.optString("id", "c$i"), it.optString("cat", "other"), it.optString("name"), it.optString("phone"), it.optString("note")) } },
        docs = (0 until d.length()).map { i -> d.getJSONObject(i).let { Doc(it.optString("id", "d$i"), it.optString("kind", "other"), it.optString("title"), it.optString("value"), it.optString("note")) } },
        reminders = (0 until r.length()).map { i ->
            r.getJSONObject(i).let {
                Reminder(
                    it.optString("id", "r$i"), it.optString("title"), it.optString("date"), it.optInt("repeat", 0), it.optString("note"),
                    it.optBoolean("done", false), it.optString("doneAt").takeIf { s -> s.isNotEmpty() }, it.optString("last").takeIf { s -> s.isNotEmpty() }
                )
            }
        }
    )
}

fun vaultToJson(v: Vault): JSONObject = JSONObject().apply {
    put("contacts", JSONArray().apply { v.contacts.forEach { put(JSONObject().put("id", it.id).put("cat", it.cat).put("name", it.name).put("phone", it.phone).put("note", it.note)) } })
    put("docs", JSONArray().apply { v.docs.forEach { put(JSONObject().put("id", it.id).put("kind", it.kind).put("title", it.title).put("value", it.value).put("note", it.note)) } })
    put("reminders", JSONArray().apply {
        v.reminders.forEach {
            val o = JSONObject().put("id", it.id).put("title", it.title).put("date", it.date).put("repeat", it.repeat).put("note", it.note)
            if (it.done) o.put("done", true)
            it.doneAt?.let { s -> o.put("doneAt", s) }
            it.last?.let { s -> o.put("last", s) }
            put(o)
        }
    })
}

fun newId(): String = java.lang.Long.toString(System.currentTimeMillis(), 36) + (1000..9999).random().toString(36)

/* ---------- dates ---------- */
fun today(): String = LocalDate.now().toString()
fun daysUntil(date: String): Long? = runCatching { ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(date)) }.getOrNull()
fun dni(n: Long): String = if (n == 1L) "1 ден" else "$n дни"
fun longDate(date: String): String = runCatching { val d = LocalDate.parse(date); "${d.dayOfMonth} ${MONTHS_GEN[d.monthValue - 1]} ${d.year} г." }.getOrDefault(date)
fun shortDate(date: String): String = runCatching { LocalDate.parse(date.take(10)).format(DateTimeFormatter.ofPattern("dd.MM.yyyy")) }.getOrDefault(date)
fun addMonths(date: String, m: Int): String = runCatching { LocalDate.parse(date).plusMonths(m.toLong()).toString() }.getOrDefault(date)

enum class Due { LATE, SOON, LATER }
fun dueInfo(date: String): Pair<Due, String> {
    val d = daysUntil(date) ?: return Due.LATER to "Без дата"
    return when {
        d < 0 -> Due.LATE to "Просрочено с ${dni(-d)}"
        d == 0L -> Due.LATE to "Днес"
        d == 1L -> Due.SOON to "Утре"
        d <= 7 -> Due.SOON to "След ${dni(d)}"
        d <= 45 -> Due.LATER to "След ${dni(d)}"
        else -> { val m = (d / 30.4).roundToInt(); Due.LATER to (if (m == 1) "След 1 месец" else "След $m месеца") }
    }
}

val REPEATS = listOf(0 to "Еднократно", 1 to "Всеки месец", 3 to "На 3 месеца", 6 to "На 6 месеца", 12 to "Всяка година")
fun repeatName(m: Int): String = REPEATS.firstOrNull { it.first == m }?.second ?: "Еднократно"

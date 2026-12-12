package bg.anastasov.eshkenazi10

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** Daily check at about 9:00, also when the app is closed; rescheduled after a restart. */
object Reminders {
    private const val CHANNEL = "reminders"

    fun setup(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Напомняния за входа", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Профилактики, почистване и други задачи на входа"
        })
        schedule(ctx)
    }

    fun schedule(ctx: Context) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(ctx, 7, Intent(ctx, ReminderReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        var next = LocalDate.now().atTime(9, 0)
        if (next.isBefore(LocalDateTime.now())) next = next.plusDays(1)
        val at = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        am.setInexactRepeating(AlarmManager.RTC_WAKEUP, at, AlarmManager.INTERVAL_DAY, pi)
    }

    fun check(ctx: Context) {
        val prefs = ctx.getSharedPreferences("e10", Context.MODE_PRIVATE)
        val pass = prefs.getString("vp", "") ?: ""
        if (pass.isEmpty()) return
        val raw = runCatching { JSONObject(File(ctx.filesDir, "data.json").readText()).optJSONObject("vault") }.getOrNull() ?: return
        val vault = runCatching { VaultCrypto.open(raw, pass) }.getOrNull() ?: return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val open = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java).putExtra("openVault", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val todayKey = today()
        vault.reminders.filter { !it.done && it.date.isNotEmpty() }.forEach { r ->
            val d = daysUntil(r.date) ?: return@forEach
            val due = d == 7L || d == 3L || d == 1L || d == 0L || (d < 0 && (-d) % 3 == 0L)
            if (!due) return@forEach
            val mark = "n-${r.id}-$todayKey"
            if (prefs.getBoolean(mark, false)) return@forEach
            val text = when {
                d < 0 -> "Просрочено с ${dni(-d)} · ${longDate(r.date)}"
                d == 0L -> "Днес"
                d == 1L -> "Утре · ${longDate(r.date)}"
                else -> "След ${dni(d)} · ${longDate(r.date)}"
            }
            val n = Notification.Builder(ctx, CHANNEL)
                .setSmallIcon(R.drawable.ic_notif)
                .setColor(0xFF0F6B5E.toInt())
                .setContentTitle(r.title)
                .setContentText(text)
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
            runCatching { nm.notify(r.id.hashCode(), n) }
            prefs.edit().putBoolean(mark, true).apply()
        }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        Thread {
            try {
                runCatching {
                    val data = Gh.read(null).first
                    File(context.filesDir, "data.json").writeText(data.toString())
                }
                Reminders.check(context)
            } finally {
                pending.finish()
            }
        }.start()
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) Reminders.schedule(context)
    }
}

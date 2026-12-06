package at.b05.nocta

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationCompat
import at.b05.nocta.data.Prefs
import at.b05.nocta.data.Schedule
import java.time.LocalDateTime

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        Scheduler.reschedule(c)
        ScreenService.sync(c)
        when (i.action) {
            Scheduler.ACTION_START -> Launcher.showClock(c)
            Intent.ACTION_BOOT_COMPLETED -> {
                val s = Prefs.load(c)
                if (s.scheduleEnabled && Schedule.isActive(s, LocalDateTime.now())) Launcher.showClock(c)
            }
        }
    }
}

/** Weckt das Display und bringt die Uhr nach vorne. */
object Launcher {
    const val NOTIF_ID = 42
    private const val CHANNEL = "start"

    fun showClock(c: Context, wake: Boolean = true) {
        if (wake) {
            val pm = c.getSystemService(PowerManager::class.java)
            @Suppress("DEPRECATION")
            val wl = pm.newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
                "nocta:start"
            )
            wl.acquire(10_000)
        }

        val intent = Intent(c, ClockActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)

        // Direkt starten (klappt sicher mit "Über anderen Apps einblenden")
        runCatching { c.startActivity(intent) }

        // Rückfall: Vollbild-Benachrichtigung startet die Uhr bei ausgeschaltetem Display
        if (!Settings.canDrawOverlays(c)) {
            val nm = c.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "Uhr-Start", NotificationManager.IMPORTANCE_HIGH).apply {
                    setSound(null, null)
                    enableVibration(false)
                }
            )
            val pi = PendingIntent.getActivity(
                c, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val n = NotificationCompat.Builder(c, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle("Nocta")
                .setContentText("Uhr wird angezeigt")
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setFullScreenIntent(pi, true)
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build()
            runCatching { nm.notify(NOTIF_ID, n) }
        }
    }
}

package at.b05.nocta

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import at.b05.nocta.data.Prefs
import at.b05.nocta.data.Schedule
import java.time.LocalDateTime

/**
 * Läuft im Hintergrund und erkennt, wenn der Bildschirm eingeschaltet wird.
 * Außerhalb eines Zeitfensters wird die Uhr dann für die eingestellte Dauer angezeigt.
 */
class ScreenService : Service() {

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            if (i.action != Intent.ACTION_SCREEN_ON) return
            val s = Prefs.load(c)
            // Ohne Zeitplan gibt es nichts zu übersteuern
            if (!s.screenOnOverride || !s.scheduleEnabled) {
                stopSelf()
                return
            }
            if (s.scheduleEnabled && !Schedule.isActive(s, LocalDateTime.now())) {
                Prefs.setOverrideUntil(c, System.currentTimeMillis() + s.overrideMinutes * 60_000L)
            }
            Launcher.showClock(c, wake = false)
        }
    }

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Bildschirm-Erkennung", NotificationManager.IMPORTANCE_MIN).apply {
                setShowBadge(false)
            }
        )
        val n: Notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle("Nocta")
            .setContentText("Zeigt die Uhr beim Einschalten des Bildschirms")
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setOngoing(true)
            .build()
        ServiceCompat.startForeground(
            this, NOTIF_ID, n,
            if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        )
        ContextCompat.registerReceiver(
            this, receiver, IntentFilter(Intent.ACTION_SCREEN_ON), ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val s = Prefs.load(this)
        if (!s.screenOnOverride || !s.scheduleEnabled) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(receiver) }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL = "service"
        private const val NOTIF_ID = 7

        /** Startet oder stoppt den Dienst passend zu den Einstellungen. */
        fun sync(c: Context) {
            val s = Prefs.load(c)
            val i = Intent(c, ScreenService::class.java)
            if (s.screenOnOverride && s.scheduleEnabled) {
                runCatching { ContextCompat.startForegroundService(c, i) }
            } else {
                c.stopService(i)
                Prefs.setOverrideUntil(c, 0L)
            }
        }
    }
}

package at.b05.nocta

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import at.b05.nocta.data.Prefs
import at.b05.nocta.data.Schedule
import java.time.LocalDateTime
import java.time.ZoneId

/** Setzt den Wecker für den nächsten Start eines Zeitfensters. */
object Scheduler {
    const val ACTION_START = "at.b05.nocta.START"
    private const val REQ_START = 1
    private const val REQ_TEST = 2

    private fun startIntent(c: Context, req: Int): PendingIntent =
        PendingIntent.getBroadcast(
            c, req,
            Intent(c, AlarmReceiver::class.java).setAction(ACTION_START),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun showIntent(c: Context): PendingIntent =
        PendingIntent.getActivity(
            c, 3,
            Intent(c, SettingsActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    fun canExact(c: Context): Boolean {
        val am = c.getSystemService(AlarmManager::class.java)
        return Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
    }

    private fun set(c: Context, at: Long, pi: PendingIntent) {
        val am = c.getSystemService(AlarmManager::class.java)
        if (canExact(c)) {
            am.setAlarmClock(AlarmManager.AlarmClockInfo(at, showIntent(c)), pi)
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    fun reschedule(c: Context) {
        val s = Prefs.load(c)
        val am = c.getSystemService(AlarmManager::class.java)
        val pi = startIntent(c, REQ_START)
        am.cancel(pi)
        if (!s.scheduleEnabled) return
        val next = Schedule.nextStart(s, LocalDateTime.now().plusSeconds(5)) ?: return
        set(c, next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), pi)
    }

    /** Test: Uhr in [seconds] Sekunden starten (Display vorher ausschalten). */
    fun testIn(c: Context, seconds: Int) {
        set(c, System.currentTimeMillis() + seconds * 1000L, startIntent(c, REQ_TEST))
    }
}

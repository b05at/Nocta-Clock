package at.b05.nocta

import android.app.NotificationManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import at.b05.nocta.data.NoctaSettings
import at.b05.nocta.data.Prefs
import at.b05.nocta.data.Schedule
import at.b05.nocta.ui.ClockScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDateTime

class ClockActivity : ComponentActivity() {

    private var settings by mutableStateOf(NoctaSettings())
    private var dim by mutableStateOf(false)
    private var lastActive = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        settings = Prefs.load(this)

        setContent {
            ClockScreen(settings, dim) {
                startActivity(Intent(this, SettingsActivity::class.java))
            }
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    tick()
                    delay(if (System.currentTimeMillis() < Prefs.dimTestUntil(this@ClockActivity) + 2_000) 2_000 else 15_000)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        getSystemService(NotificationManager::class.java).cancel(Launcher.NOTIF_ID)
        settings = Prefs.load(this)
        Scheduler.reschedule(this)
        ScreenService.sync(this)
        startOverrideIfNeeded()
        hideBars()
        lastActive = isActiveNow()
        tick()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            settings = Prefs.load(this)
            hideBars()
        }
    }

    private fun inWindow(): Boolean =
        settings.scheduleEnabled && Schedule.isActive(settings, LocalDateTime.now())

    /** Aktiv = im Zeitfenster oder durch Einschalten des Bildschirms vorübergehend übersteuert. */
    private fun isActiveNow(): Boolean =
        inWindow() || (settings.scheduleEnabled && System.currentTimeMillis() < Prefs.overrideUntil(this))

    /** Außerhalb des Zeitplans geöffnet -> für die eingestellte Dauer anzeigen. */
    private fun startOverrideIfNeeded() {
        val s = settings
        if (!s.scheduleEnabled || !s.screenOnOverride || inWindow()) return
        val until = System.currentTimeMillis() + s.overrideMinutes * 60_000L
        if (Prefs.overrideUntil(this) < until) Prefs.setOverrideUntil(this, until)
    }

    /** Berührung während der Übersteuerung verlängert die Anzeige. */
    override fun onUserInteraction() {
        super.onUserInteraction()
        if (!inWindow() && System.currentTimeMillis() < Prefs.overrideUntil(this)) startOverrideIfNeeded()
    }

    private fun tick() {
        val s = settings
        val now = LocalDateTime.now()
        val active = isActiveNow()

        // Zeitfenster gerade zu Ende -> Display aus
        if (s.scheduleEnabled && lastActive && !active) {
            lastActive = false
            endWindow()
            return
        }
        lastActive = active

        if (active || !s.scheduleEnabled) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }

        val m = now.hour * 60 + now.minute
        dim = (s.dimEnabled && Schedule.inRange(m, s.dimStart, s.dimEnd)) ||
            System.currentTimeMillis() < Prefs.dimTestUntil(this)
        // Hintergrundbeleuchtung so weit wie möglich herunter; die Ziffern werden zusätzlich abgedunkelt
        val want = if (dim) (s.dimLevel * 0.5f).coerceIn(0.01f, 1f)
        else WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        val lp = window.attributes
        if (lp.screenBrightness != want) {
            lp.screenBrightness = want
            window.attributes = lp
        }
    }

    private fun endWindow() {
        Prefs.setOverrideUntil(this, 0L)
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (settings.screenOffAtEnd) {
            val dpm = getSystemService(DevicePolicyManager::class.java)
            if (dpm.isAdminActive(ComponentName(this, AdminReceiver::class.java))) {
                runCatching { dpm.lockNow() }
            }
        }
        finish()
    }

    private fun hideBars() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }
}

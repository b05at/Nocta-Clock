package at.b05.nocta

import android.app.TimePickerDialog
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import at.b05.nocta.data.ColorMode
import at.b05.nocta.data.Face
import at.b05.nocta.data.NoctaSettings
import at.b05.nocta.data.Palette
import at.b05.nocta.data.Prefs
import at.b05.nocta.data.Rotation
import at.b05.nocta.data.Schedule
import at.b05.nocta.data.TimeWindow
import at.b05.nocta.ui.NoctaTheme
import at.b05.nocta.update.UpdateInfo
import at.b05.nocta.update.Updater
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

class SettingsActivity : ComponentActivity() {
    private var resumeTick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            NoctaTheme {
                SettingsScreen(resumeTick) { finish() }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumeTick++
    }
}

private val DAY_NAMES = listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So")
private val NEXT_FMT = DateTimeFormatter.ofPattern("EEEE, d. MMMM 'um' HH:mm", Locale.GERMAN)

private fun pickTime(ctx: Context, minutes: Int, onPicked: (Int) -> Unit) {
    TimePickerDialog(ctx, { _, h, m -> onPicked(h * 60 + m) }, minutes / 60, minutes % 60, true).show()
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun SettingsScreen(resumeTick: Int, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var s by remember { mutableStateOf(Prefs.load(ctx)) }
    androidx.compose.runtime.LaunchedEffect(resumeTick) { s = Prefs.load(ctx) }
    fun update(n: NoctaSettings) {
        s = n
        Prefs.save(ctx, n)
        Scheduler.reschedule(ctx)
        ScreenService.sync(ctx)
    }

    val dpm = remember { ctx.getSystemService(DevicePolicyManager::class.java) }
    val admin = remember { ComponentName(ctx, AdminReceiver::class.java) }
    val adminActive = remember(resumeTick) { dpm.isAdminActive(admin) }
    val overlayOk = remember(resumeTick) { Settings.canDrawOverlays(ctx) }
    val exactOk = remember(resumeTick) { Scheduler.canExact(ctx) }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        LazyColumn(
            contentPadding = PaddingValues(24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Nocta", style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.weight(1f))
                    Button(onClick = onClose) { Text("Zur Uhr") }
                }
            }

            // --- Zifferblatt ---
            item { SectionTitle("Zifferblatt") }
            item { Chips(Face.entries, s.face, { it.label }) { update(s.copy(face = it)) } }
            item {
                OutlinedButton(onClick = { ctx.startActivity(Intent(ctx, EditorActivity::class.java)) }) {
                    Text("Zifferblatt anpassen …")
                }
            }
            item { SectionTitle("Farbe") }
            item { Text("Einfarbig", style = MaterialTheme.typography.bodyLarge) }
            item { PaletteChips(Palette.entries.filter { !it.isGradient }, s.palette) { update(s.copy(palette = it)) } }
            item { Text("Farbverläufe", style = MaterialTheme.typography.bodyLarge) }
            item { PaletteChips(Palette.entries.filter { it.isGradient }, s.palette) { update(s.copy(palette = it)) } }
            item { Text("Farbe automatisch wechseln", style = MaterialTheme.typography.bodyLarge) }
            item { Chips(ColorMode.entries, s.colorMode, { it.label }) { update(s.copy(colorMode = it)) } }
            item { SwitchRow("24-Stunden-Format", s.use24h) { update(s.copy(use24h = it)) } }
            item { SwitchRow("Sekunden anzeigen", s.showSeconds) { update(s.copy(showSeconds = it)) } }
            item { SwitchRow("Datum anzeigen", s.showDate) { update(s.copy(showDate = it)) } }
            item { Text("Zifferblatt automatisch wechseln", style = MaterialTheme.typography.bodyLarge) }
            item { Chips(Rotation.entries, s.rotation, { it.label }) { update(s.copy(rotation = it)) } }
            if (s.rotation != Rotation.OFF) {
                item { Text("Im Wechsel enthalten (antippen zum Ausnehmen)", style = MaterialTheme.typography.bodyMedium) }
                item {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Face.entries.forEach { f ->
                            FilterChip(
                                selected = f !in s.rotationExcluded,
                                onClick = {
                                    val ex = if (f in s.rotationExcluded) s.rotationExcluded - f else s.rotationExcluded + f
                                    update(s.copy(rotationExcluded = ex))
                                },
                                label = { Text(f.label) },
                            )
                        }
                    }
                }
                if (s.rotationExcluded.size >= Face.entries.size) {
                    item {
                        Text(
                            "Alle Stile ausgenommen – es bleibt „${s.face.label}“.",
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                }
            }

            // --- Burn-in ---
            item { SectionTitle("Burn-in-Schutz") }
            item { SwitchRow("Pixel-Verschiebung (jede Minute)", s.pixelShift) { update(s.copy(pixelShift = it)) } }
            item { Text("Uhr über den Bildschirm wandern lassen", style = MaterialTheme.typography.bodyLarge) }
            item {
                Chips(listOf(0, 5, 10, 15, 30), s.driftMinutes, { if (it == 0) "Aus" else "alle $it min" }) {
                    update(s.copy(driftMinutes = it))
                }
            }

            // --- Zeitplan ---
            item { SectionTitle("Zeitplan") }
            item { SwitchRow("Display nach Zeitplan einschalten", s.scheduleEnabled) { update(s.copy(scheduleEnabled = it)) } }
            if (s.scheduleEnabled) {
                items(s.windows.size) { i ->
                    WindowCard(
                        w = s.windows[i],
                        onChange = { nw -> update(s.copy(windows = s.windows.toMutableList().also { it[i] = nw })) },
                        onRemove = { update(s.copy(windows = s.windows.filterIndexed { idx, _ -> idx != i })) },
                    )
                }
                item {
                    OutlinedButton(onClick = {
                        update(s.copy(windows = s.windows + TimeWindow(0x7F, 7 * 60, 9 * 60)))
                    }) { Text("Zeitfenster hinzufügen") }
                }
                item {
                    val next = remember(s, resumeTick) { Schedule.nextStart(s, LocalDateTime.now()) }
                    Text(
                        if (next == null) "Kein Start geplant" else "Nächster Start: " + next.format(NEXT_FMT),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                item {
                    SwitchRow("Display am Ende ausschalten", s.screenOffAtEnd) { update(s.copy(screenOffAtEnd = it)) }
                }
                item {
                    SwitchRow("Beim Einschalten des Bildschirms Uhr zeigen (übersteuert den Zeitplan)", s.screenOnOverride) {
                        update(s.copy(screenOnOverride = it))
                    }
                }
                if (s.screenOnOverride) {
                    item { Text("Danach eingeschaltet lassen für", style = MaterialTheme.typography.bodyLarge) }
                    item {
                        Chips(
                            listOf(5, 15, 30, 60, 120, 240, 360, 480),
                            s.overrideMinutes,
                            { if (it < 60) "$it min" else "${it / 60} Std" },
                        ) {
                            update(s.copy(overrideMinutes = it))
                        }
                    }
                    item {
                        Text(
                            "Berühren verlängert die Anzeige. Danach geht das Display wieder aus. " +
                                "Dafür muss „Über anderen Apps einblenden“ erlaubt sein.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                item {
                    StatusRow(
                        "Geräteadministrator (zum sofortigen Ausschalten)", adminActive, "Aktivieren"
                    ) {
                        ctx.startActivity(
                            Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                                .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, admin)
                                .putExtra(
                                    DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                                    "Nocta schaltet damit am Ende des Zeitfensters das Display aus."
                                )
                        )
                    }
                }
                item {
                    StatusRow("Über anderen Apps einblenden (zuverlässiger Start)", overlayOk, "Erlauben") {
                        ctx.startActivity(
                            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}"))
                        )
                    }
                }
                if (Build.VERSION.SDK_INT >= 31) {
                    item {
                        StatusRow("Genaue Wecker", exactOk, "Erlauben") {
                            ctx.startActivity(
                                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${ctx.packageName}"))
                            )
                        }
                    }
                }
                item {
                    OutlinedButton(onClick = {
                        Scheduler.testIn(ctx, 60)
                        Toast.makeText(ctx, "Display jetzt ausschalten – die Uhr startet in 1 Minute", Toast.LENGTH_LONG).show()
                    }) { Text("Test: Uhr in 1 Minute starten") }
                }
            }

            // --- Dimmen ---
            item { SectionTitle("Nachts dimmen") }
            item { SwitchRow("Helligkeit nachts reduzieren", s.dimEnabled) { update(s.copy(dimEnabled = it)) } }
            if (s.dimEnabled) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { pickTime(ctx, s.dimStart) { update(s.copy(dimStart = it)) } }) {
                            Text("Ab ${Schedule.fmt(s.dimStart)}")
                        }
                        TextButton(onClick = { pickTime(ctx, s.dimEnd) { update(s.copy(dimEnd = it)) } }) {
                            Text("Bis ${Schedule.fmt(s.dimEnd)}")
                        }
                    }
                }
                item {
                    OutlinedButton(onClick = {
                        Prefs.setDimTestUntil(ctx, System.currentTimeMillis() + 20_000)
                        onClose()
                    }) { Text("Dimmung 20 Sekunden testen") }
                }
                item {
                    Column {
                        Text("Helligkeit: ${(s.dimLevel * 100).toInt()} %")
                        Slider(
                            value = s.dimLevel,
                            onValueChange = { s = s.copy(dimLevel = it) },
                            onValueChangeFinished = { update(s) },
                            valueRange = 0.01f..1f,
                        )
                    }
                }
            }

            // --- Updates ---
            item { SectionTitle("Updates") }
            item { UpdateSection() }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun PaletteChips(options: List<Palette>, selected: Palette, onSelect: (Palette) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { p ->
            FilterChip(
                selected = p == selected,
                onClick = { onSelect(p) },
                label = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(14.dp).background(
                                Brush.linearGradient(listOf(Color(p.argb), Color(p.argb2))),
                                CircleShape,
                            )
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(p.label)
                    }
                },
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 16.dp),
    )
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun StatusRow(label: String, ok: Boolean, action: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            Text(
                if (ok) "Aktiv" else "Nicht aktiv",
                color = if (ok) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary,
            )
        }
        if (!ok) Button(onClick = onClick) { Text(action) }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun <T> Chips(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { o ->
            FilterChip(selected = o == selected, onClick = { onSelect(o) }, label = { Text(label(o)) })
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun WindowCard(w: TimeWindow, onChange: (TimeWindow) -> Unit, onRemove: () -> Unit) {
    val ctx = LocalContext.current
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DAY_NAMES.forEachIndexed { i, n ->
                    FilterChip(
                        selected = w.has(i),
                        onClick = { onChange(w.copy(days = w.days xor (1 shl i))) },
                        label = { Text(n) },
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { pickTime(ctx, w.start) { onChange(w.copy(start = it)) } }) {
                    Text("Ein: ${Schedule.fmt(w.start)}")
                }
                TextButton(onClick = { pickTime(ctx, w.end) { onChange(w.copy(end = it)) } }) {
                    Text("Aus: ${Schedule.fmt(w.end)}")
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onRemove) { Text("Entfernen") }
            }
        }
    }
}

@Composable
private fun UpdateSection() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val updater = remember { Updater(ctx) }
    var msg by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<UpdateInfo?>(null) }
    var progress by remember { mutableStateOf<Float?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Installiert: ${BuildConfig.VERSION_NAME}")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                msg = "Suche …"
                scope.launch {
                    try {
                        val found = updater.check()
                        info = found
                        msg = if (found == null) "Nocta ist aktuell." else "Version ${found.version} verfügbar."
                    } catch (e: Exception) {
                        msg = "Fehler: ${e.message}"
                    }
                }
            }) { Text("Nach Updates suchen") }

            val i = info
            if (i != null) {
                Button(enabled = progress == null, onClick = {
                    if (!updater.canInstall()) {
                        updater.openInstallPermissionSettings()
                    } else {
                        scope.launch {
                            try {
                                progress = 0f
                                val f = updater.download(i) { p -> progress = p }
                                progress = null
                                updater.install(f)
                            } catch (e: Exception) {
                                progress = null
                                msg = "Download fehlgeschlagen: ${e.message}"
                            }
                        }
                    }
                }) { Text("Installieren") }
            }
        }
        progress?.let { p -> LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth()) }
        msg?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

package at.b05.nocta

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import at.b05.nocta.data.AlignChoice
import at.b05.nocta.data.ColonMode
import at.b05.nocta.data.Face
import at.b05.nocta.data.FaceTweak
import at.b05.nocta.data.FontChoice
import at.b05.nocta.data.NoctaSettings
import at.b05.nocta.data.Prefs
import at.b05.nocta.data.Rotation
import at.b05.nocta.data.Tri
import at.b05.nocta.ui.ClockScreen
import at.b05.nocta.ui.effectiveFace
import at.b05.nocta.ui.NoctaTheme
import at.b05.nocta.ui.styleFor
import kotlin.math.roundToInt

/** Kleiner Editor: Feineinstellungen pro Zifferblatt mit Live-Vorschau. */
class EditorActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { NoctaTheme { EditorScreen { finish() } } }
    }
}

private val WEIGHTS = listOf(
    0 to "Stil", 100 to "Dünn", 200 to "Extraleicht", 300 to "Leicht",
    400 to "Normal", 500 to "Mittel", 700 to "Fett", 900 to "Schwarz",
)

@Composable
private fun EditorScreen(onClose: () -> Unit) {
    val ctx = LocalContext.current
    var s by remember { mutableStateOf(Prefs.load(ctx)) }
    val face = s.face
    val t = s.tweaks[face] ?: FaceTweak()

    fun save(n: NoctaSettings) {
        s = n
        Prefs.save(ctx, n)
    }
    fun setT(nt: FaceTweak) {
        val m = s.tweaks.toMutableMap()
        if (nt == FaceTweak()) m.remove(face) else m[face] = nt
        save(s.copy(tweaks = m))
    }

    fun selectFace(f: Face) = save(s.copy(face = f))

    // Vorschau ohne Wandern/Verschieben, damit Änderungen sofort sichtbar sind
    val preview = s.copy(rotation = Rotation.OFF, driftMinutes = 0, pixelShift = false)

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(16.dp)) {
            val wide = maxWidth > maxHeight
            if (wide) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(Modifier.weight(1.1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Preview(preview)
                        RotationHint(s) { save(s.copy(rotation = Rotation.OFF)) }
                        Actions(onReset = { setT(FaceTweak()) }, onClose = onClose)
                    }
                    Controls(Modifier.weight(1f).fillMaxHeight(), face, ::selectFace, t, ::setT)
                }
            } else {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Preview(preview)
                    RotationHint(s) { save(s.copy(rotation = Rotation.OFF)) }
                    Actions(onReset = { setT(FaceTweak()) }, onClose = onClose)
                    Controls(Modifier.weight(1f).fillMaxWidth(), face, ::selectFace, t, ::setT)
                }
            }
        }
    }
}

/** Hinweis, wenn der automatische Stilwechsel einen anderen Stil auf der Uhr zeigt. */
@Composable
private fun RotationHint(s: NoctaSettings, onDisable: () -> Unit) {
    if (s.rotation == Rotation.OFF) return
    val shown = effectiveFace(s, java.time.LocalDateTime.now())
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            "Automatischer Stilwechsel ist an – die Uhr zeigt gerade „${shown.label}“. " +
                "Deine Anpassungen gelten trotzdem für jeden Stil, sobald er dran ist.",
            color = MaterialTheme.colorScheme.tertiary,
            style = MaterialTheme.typography.bodyMedium,
        )
        OutlinedButton(onClick = onDisable) { Text("Stilwechsel ausschalten") }
    }
}

@Composable
private fun Preview(s: NoctaSettings) {
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(2f)
            .clip(RoundedCornerShape(16.dp))
    ) {
        ClockScreen(s, dim = false) {}
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Actions(onReset: () -> Unit, onClose: () -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = onReset) { Text("Zurücksetzen") }
        Button(onClick = onClose) { Text("Fertig") }
    }
}

@Composable
private fun Controls(
    modifier: Modifier,
    face: Face,
    onFace: (Face) -> Unit,
    t: FaceTweak,
    setT: (FaceTweak) -> Unit,
) {
    val base = styleFor(face)
    LazyColumn(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item { Label("Zifferblatt (wird sofort verwendet)") }
        item { EChips(Face.entries, face, { it.label }, onFace) }

        item { SliderRow("Größe", t.sizePct, 60..140, " %") { setT(t.copy(sizePct = it)) } }

        item { Label("Schriftstärke") }
        item {
            EChips(WEIGHTS, WEIGHTS.first { it.first == t.weight }, { it.second }) { setT(t.copy(weight = it.first)) }
        }
        item { Label("Schriftart") }
        item { EChips(FontChoice.entries, t.font, { it.label }) { setT(t.copy(font = it)) } }

        item { SliderRow("Zeichenabstand", t.spacing, -8..12, "") { setT(t.copy(spacing = it)) } }

        item { Label("Doppelpunkt") }
        item { EChips(ColonMode.entries, t.colon, { it.label }) { setT(t.copy(colon = it)) } }

        item {
            val v = if (t.minutePct > 0) t.minutePct else (base.minuteAlpha * 100).roundToInt()
            SliderRow("Helligkeit der Minuten", v, 20..100, " %") { setT(t.copy(minutePct = it)) }
        }

        item { Label("Führende Null bei Stunden") }
        item { EChips(Tri.entries, t.leadingZero, { it.label }) { setT(t.copy(leadingZero = it)) } }
        item { Label("Nur Kontur") }
        item { EChips(Tri.entries, t.outline, { it.label }) { setT(t.copy(outline = it)) } }

        item { Label("Ausrichtung von Uhrzeit und Datum") }
        item { EChips(AlignChoice.entries, t.align, { it.label }) { setT(t.copy(align = it)) } }
        item { SliderRow("Datumsgröße", t.datePct, 50..160, " %") { setT(t.copy(datePct = it)) } }
        item { Label("Datum in Großbuchstaben") }
        item { EChips(Tri.entries, t.dateUpper, { it.label }) { setT(t.copy(dateUpper = it)) } }
    }
}

@Composable
private fun Label(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 8.dp),
    )
}

@Composable
private fun SliderRow(label: String, value: Int, range: IntRange, suffix: String, onChange: (Int) -> Unit) {
    Column {
        Text("$label: $value$suffix", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.roundToInt()) },
            valueRange = range.first.toFloat()..range.last.toFloat(),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun <T> EChips(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { o ->
            FilterChip(selected = o == selected, onClick = { onSelect(o) }, label = { Text(label(o)) })
        }
    }
}

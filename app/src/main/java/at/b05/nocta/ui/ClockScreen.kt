package at.b05.nocta.ui

import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import at.b05.nocta.data.Face
import at.b05.nocta.data.NoctaSettings
import at.b05.nocta.data.Rotation
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private val DATE_FMT = DateTimeFormatter.ofPattern("EEEE, d. MMMM", Locale.GERMAN)
private val FMT_24 = DateTimeFormatter.ofPattern("HH:mm")
private val FMT_12 = DateTimeFormatter.ofPattern("h:mm")
private val FMT_SEC = DateTimeFormatter.ofPattern("ss")

/** Zifferblatt unter Berücksichtigung des automatischen Stilwechsels. */
fun effectiveFace(s: NoctaSettings, now: LocalDateTime): Face {
    val faces = Face.entries
    val day = now.toLocalDate().toEpochDay()
    return when (s.rotation) {
        Rotation.OFF -> s.face
        Rotation.HOURLY -> faces[((day * 24 + now.hour) % faces.size).toInt()]
        Rotation.DAILY -> faces[(day % faces.size).toInt()]
    }
}

@Composable
fun ClockScreen(s: NoctaSettings, dim: Boolean, onLongPress: () -> Unit) {
    val now by produceState(LocalDateTime.now()) {
        while (true) {
            value = LocalDateTime.now()
            delay(1000L - System.currentTimeMillis() % 1000L)
        }
    }
    val longPress by rememberUpdatedState(onLongPress)
    val face = effectiveFace(s, now)
    val base = Color(s.palette.argb)
    val color = if (dim) base.copy(alpha = 0.55f) else base

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) { detectTapGestures(onLongPress = { longPress() }) }
    ) {
        // Bezugsgröße: Höhe, bei schmalen Bildschirmen halbe Breite
        val unit = minOf(maxHeight, maxWidth / 2)
        if (face == Face.ECHO) EchoBackground(base, dim, now)
        Drifting(s, now, constraints.maxWidth, constraints.maxHeight) {
            when (face) {
                Face.ECHO -> DigitalFace(now, s, color, unit, FontWeight.Light, 0.40f, Alignment.Start)
                Face.DIGITAL -> DigitalFace(now, s, color, unit, FontWeight.Bold, 0.42f, Alignment.CenterHorizontally)
                Face.THIN -> DigitalFace(now, s, color, unit, FontWeight.Thin, 0.44f, Alignment.CenterHorizontally)
                Face.NIGHT -> DigitalFace(
                    now, s, color.copy(alpha = color.alpha * 0.5f), unit,
                    FontWeight.Light, 0.34f, Alignment.CenterHorizontally
                )
                Face.ANALOG -> AnalogFace(now, s, color, unit)
            }
        }
    }
}

/**
 * Burn-in-Schutz: Inhalt wandert alle [NoctaSettings.driftMinutes] Minuten langsam an eine
 * neue Stelle und wird zusätzlich jede Minute um ein paar Pixel verschoben.
 */
@Composable
private fun Drifting(
    s: NoctaSettings,
    now: LocalDateTime,
    maxW: Int,
    maxH: Int,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val epochMin = now.atZone(ZoneId.systemDefault()).toEpochSecond() / 60
    val slot = if (s.driftMinutes > 0) epochMin / s.driftMinutes else -1L
    val target = remember(slot) {
        if (slot < 0) Offset(0.5f, 0.5f)
        else Random(slot * 2654435761L + 97L).let { Offset(it.nextFloat(), it.nextFloat()) }
    }
    val fx by animateFloatAsState(target.x, tween(20_000, easing = LinearOutSlowInEasing), label = "fx")
    val fy by animateFloatAsState(target.y, tween(20_000, easing = LinearOutSlowInEasing), label = "fy")

    val margin = with(density) { 16.dp.roundToPx() }
    val shiftPx = with(density) { 4.dp.toPx() }
    val angle = (epochMin % 8) * PI / 4
    val sx = if (s.pixelShift) (cos(angle) * shiftPx).roundToInt() else 0
    val sy = if (s.pixelShift) (sin(angle) * shiftPx).roundToInt() else 0
    var size by remember { mutableStateOf(IntSize.Zero) }

    Box(
        Modifier
            .onSizeChanged { size = it }
            .offset {
                val freeW = (maxW - size.width - 2 * margin).coerceAtLeast(0)
                val freeH = (maxH - size.height - 2 * margin).coerceAtLeast(0)
                val x = (margin + freeW * fx).roundToInt() + sx
                val y = (margin + freeH * fy).roundToInt() + sy
                IntOffset(
                    x.coerceIn(0, max(0, maxW - size.width)),
                    y.coerceIn(0, max(0, maxH - size.height)),
                )
            }
    ) { content() }
}

@Composable
private fun DigitalFace(
    now: LocalDateTime,
    s: NoctaSettings,
    color: Color,
    unit: Dp,
    weight: FontWeight,
    scale: Float,
    align: Alignment.Horizontal,
) {
    val d = LocalDensity.current
    val big = with(d) { (unit * scale).toSp() }
    val small = with(d) { (unit * scale * 0.32f).toSp() }
    val dateSize = with(d) { (unit * 0.075f).toSp() }
    val time = now.format(if (s.use24h) FMT_24 else FMT_12)

    Column(horizontalAlignment = align) {
        Row {
            Text(
                time,
                color = color,
                fontSize = big,
                fontWeight = weight,
                style = TextStyle(fontFeatureSettings = "tnum"),
                lineHeight = big,
                modifier = Modifier.alignByBaseline(),
            )
            if (s.showSeconds) {
                Text(
                    ":" + now.format(FMT_SEC),
                    color = color.copy(alpha = color.alpha * 0.7f),
                    fontSize = small,
                    fontWeight = weight,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    modifier = Modifier.alignByBaseline(),
                )
            }
            if (!s.use24h) {
                Text(
                    if (now.hour < 12) " AM" else " PM",
                    color = color.copy(alpha = color.alpha * 0.7f),
                    fontSize = small * 0.7f,
                    fontWeight = FontWeight.Normal,
                    modifier = Modifier.alignByBaseline(),
                )
            }
        }
        if (s.showDate) {
            Text(
                now.format(DATE_FMT),
                color = color.copy(alpha = color.alpha * 0.75f),
                fontSize = dateSize,
                fontWeight = FontWeight.Normal,
            )
        }
    }
}

@Composable
private fun AnalogFace(now: LocalDateTime, s: NoctaSettings, color: Color, unit: Dp) {
    val d = LocalDensity.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.size(unit * 0.78f)) {
            val r = size.minDimension / 2f
            for (i in 0 until 60) {
                val major = i % 5 == 0
                val deg = i * 6f
                drawLine(
                    color.copy(alpha = color.alpha * if (major) 0.9f else 0.3f),
                    center + polar(r * if (major) 0.84f else 0.92f, deg),
                    center + polar(r * 0.98f, deg),
                    strokeWidth = r * if (major) 0.03f else 0.012f,
                    cap = StrokeCap.Round,
                )
            }
            val sec = now.second
            val min = now.minute + sec / 60f
            val hr = (now.hour % 12) + min / 60f
            hand(color, hr * 30f, r * 0.5f, r * 0.06f)
            hand(color, min * 6f, r * 0.76f, r * 0.04f)
            if (s.showSeconds) hand(color.copy(alpha = color.alpha * 0.6f), sec * 6f, r * 0.86f, r * 0.012f)
            drawCircle(color, r * 0.05f, center)
        }
        if (s.showDate) {
            Spacer(Modifier.height(unit * 0.03f))
            Text(
                now.format(DATE_FMT),
                color = color.copy(alpha = color.alpha * 0.75f),
                fontSize = with(d) { (unit * 0.065f).toSp() },
            )
        }
    }
}

private fun polar(len: Float, deg: Float): Offset {
    val rad = Math.toRadians(deg - 90.0)
    return Offset((cos(rad) * len).toFloat(), (sin(rad) * len).toFloat())
}

private fun DrawScope.hand(c: Color, deg: Float, len: Float, w: Float) =
    drawLine(c, center, center + polar(len, deg), strokeWidth = w, cap = StrokeCap.Round)

/** Echo-Show-ähnlicher, sehr langsam wandernder Farbverlauf (wird jede Sekunde leicht verschoben). */
@Composable
private fun EchoBackground(c: Color, dim: Boolean, now: LocalDateTime) {
    val t = (now.toLocalTime().toSecondOfDay() % 600) / 600.0 * 2 * PI
    val a = if (dim) 0.14f else 0.30f
    Canvas(Modifier.fillMaxSize()) {
        val p1 = Offset(
            size.width * (0.5f + 0.38f * cos(t).toFloat()),
            size.height * (0.5f + 0.40f * sin(2 * t).toFloat()),
        )
        val p2 = Offset(size.width - p1.x, size.height - p1.y)
        val rad = size.maxDimension * 0.6f
        drawRect(Brush.radialGradient(listOf(c.copy(alpha = a), Color.Transparent), center = p1, radius = rad))
        drawRect(Brush.radialGradient(listOf(c.copy(alpha = a * 0.6f), Color.Transparent), center = p2, radius = rad))
    }
}

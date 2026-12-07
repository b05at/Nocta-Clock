package at.b05.nocta.ui

import android.graphics.Typeface
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.em
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import at.b05.nocta.data.AlignChoice
import at.b05.nocta.data.ColonMode
import at.b05.nocta.data.ColorMode
import at.b05.nocta.data.FaceTweak
import at.b05.nocta.data.FontChoice
import at.b05.nocta.data.Tri
import at.b05.nocta.data.Palette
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
import androidx.compose.foundation.layout.fillMaxWidth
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
    // nur Stile, die nicht vom Wechsel ausgenommen sind; sind alle ausgenommen, bleibt der gewählte Stil
    val faces = Face.entries.filter { it !in s.rotationExcluded }
    if (faces.isEmpty()) return s.face
    val day = now.toLocalDate().toEpochDay()
    return when (s.rotation) {
        Rotation.OFF -> s.face
        Rotation.HOURLY -> faces[((day * 24 + now.hour) % faces.size).toInt()]
        Rotation.DAILY -> faces[(day % faces.size).toInt()]
    }
}

/** Aktuelle Farben (Start/Ende des Verlaufs) unter Berücksichtigung des Farbmodus. */
fun effectiveColors(s: NoctaSettings, now: LocalDateTime): Pair<Color, Color> {
    val all = Palette.entries
    fun pair(p: Palette) = Color(p.argb) to Color(p.argb2)
    return when (s.colorMode) {
        ColorMode.FIXED -> pair(s.palette)
        ColorMode.DAILY -> pair(all[((now.toLocalDate().toEpochDay() + s.palette.ordinal) % all.size).toInt()])
        ColorMode.FLOW -> {
            // alle 20 Minuten die nächste Farbe, dazwischen weich überblenden
            val period = 20 * 60
            val sec = now.toLocalTime().toSecondOfDay()
            val idx = sec / period + s.palette.ordinal
            val f = (sec % period) / period.toFloat()
            val (a1, a2) = pair(all[idx % all.size])
            val (b1, b2) = pair(all[(idx + 1) % all.size])
            lerp(a1, b1, f) to lerp(a2, b2, f)
        }
    }
}

/** Tönt den Inhalt mit einem diagonalen Verlauf (bei gleichen Farben einfarbig); Transparenz bleibt erhalten. */
private fun Modifier.tint(c1: Color, c2: Color): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithCache {
        val brush = if (c1 == c2) SolidColor(c1)
        else Brush.linearGradient(listOf(c1, c2), start = Offset.Zero, end = Offset(size.width, size.height))
        onDrawWithContent {
            drawContent()
            drawRect(brush, blendMode = BlendMode.SrcIn)
        }
    }

@Composable
fun ClockScreen(s: NoctaSettings, dim: Boolean, onLongPress: () -> Unit) {
    val dimAlpha = 0.12f + 0.88f * s.dimLevel.coerceIn(0f, 1f)
    val now by produceState(LocalDateTime.now()) {
        while (true) {
            value = LocalDateTime.now()
            delay(1000L - System.currentTimeMillis() % 1000L)
        }
    }
    val longPress by rememberUpdatedState(onLongPress)
    val face = effectiveFace(s, now)
    val (c1, c2) = effectiveColors(s, now)
    // Gezeichnet wird in Weiß; die Farbe (auch Verläufe) kommt per Tönung darüber.
    val color = if (dim) Color.White.copy(alpha = dimAlpha) else Color.White

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) { detectTapGestures(onLongPress = { longPress() }) }
    ) {
        // Bezugsgröße: Höhe, bei schmalen Bildschirmen halbe Breite
        val unit = minOf(maxHeight, maxWidth / 2)
        if (face == Face.ECHO) EchoBackground(c1, c2, dim, now)
        Drifting(s, now, constraints.maxWidth, constraints.maxHeight) {
            Box(Modifier.tint(c1, c2)) {
                DigitalFace(now, s, color, unit, styleFor(face).tweaked(s.tweaks[face]))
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

/** Beschreibung eines digitalen Stils. */
internal data class DigitalStyle(
    val weight: FontWeight,
    val scale: Float,
    val align: Alignment.Horizontal = Alignment.CenterHorizontally,
    val family: FontFamily = FontFamily.SansSerif,
    val minuteWeight: FontWeight? = null,
    val minuteAlpha: Float = 1f,
    val colonAlpha: Float = 1f,
    val outline: Boolean = false,
    val stacked: Boolean = false,
    val divider: Boolean = false,
    val letterSpacing: Float = 0f,
    val alpha: Float = 1f,
    val dateScale: Float = 0.075f,
    val dateUpper: Boolean = false,
    val blinkColon: Boolean = false,
    val leadingZero: Boolean? = null,   // null = automatisch (24 h mit, 12 h ohne)
)

private val CONDENSED_FAMILY = FontFamily(Typeface.create("sans-serif-condensed", Typeface.NORMAL))

internal fun styleFor(f: Face): DigitalStyle = when (f) {
    Face.ECHO -> DigitalStyle(FontWeight.Light, 0.40f, Alignment.Start)
    Face.DIGITAL -> DigitalStyle(FontWeight.Bold, 0.42f)
    Face.THIN -> DigitalStyle(FontWeight.Thin, 0.46f, letterSpacing = -0.02f)
    Face.CONTRAST -> DigitalStyle(
        FontWeight.Bold, 0.44f,
        minuteWeight = FontWeight.Light, minuteAlpha = 0.6f, colonAlpha = 0.35f,
    )
    Face.STACKED -> DigitalStyle(FontWeight.Medium, 0.38f, stacked = true, letterSpacing = -0.03f, dateScale = 0.06f)
    Face.OUTLINE -> DigitalStyle(FontWeight.Bold, 0.46f, outline = true)
    Face.CONDENSED -> DigitalStyle(FontWeight.Normal, 0.54f, family = CONDENSED_FAMILY)
    Face.MONO -> DigitalStyle(FontWeight.Light, 0.36f, family = FontFamily.Monospace, dateUpper = true, dateScale = 0.055f)
    Face.ELEGANT -> DigitalStyle(FontWeight.Light, 0.40f, family = FontFamily.Serif)
    Face.LINE -> DigitalStyle(
        FontWeight.ExtraLight, 0.40f, divider = true,
        letterSpacing = 0.02f, dateUpper = true, dateScale = 0.055f,
    )
    Face.NIGHT -> DigitalStyle(FontWeight.Light, 0.34f, alpha = 0.5f)
}

/** Wendet die Editor-Anpassungen auf einen Stil an. */
internal fun DigitalStyle.tweaked(t: FaceTweak?): DigitalStyle {
    if (t == null) return this
    return copy(
        scale = scale * t.sizePct / 100f,
        weight = if (t.weight > 0) FontWeight(t.weight) else weight,
        family = when (t.font) {
            FontChoice.STYLE -> family
            FontChoice.SANS -> FontFamily.SansSerif
            FontChoice.CONDENSED -> CONDENSED_FAMILY
            FontChoice.SERIF -> FontFamily.Serif
            FontChoice.MONO -> FontFamily.Monospace
        },
        letterSpacing = letterSpacing + t.spacing / 100f,
        align = when (t.align) {
            AlignChoice.STYLE -> align
            AlignChoice.LEFT -> Alignment.Start
            AlignChoice.CENTER -> Alignment.CenterHorizontally
            AlignChoice.RIGHT -> Alignment.End
        },
        colonAlpha = when (t.colon) {
            ColonMode.STYLE -> colonAlpha
            ColonMode.DIM -> 0.35f
            ColonMode.NORMAL, ColonMode.BLINK -> 1f
        },
        blinkColon = t.colon == ColonMode.BLINK,
        minuteAlpha = if (t.minutePct > 0) t.minutePct / 100f else minuteAlpha,
        dateScale = dateScale * t.datePct / 100f,
        dateUpper = t.dateUpper.or(dateUpper),
        outline = t.outline.or(outline),
        leadingZero = when (t.leadingZero) { Tri.STYLE -> leadingZero; Tri.ON -> true; Tri.OFF -> false },
    )
}

@Composable
private fun DigitalFace(
    now: LocalDateTime,
    s: NoctaSettings,
    baseColor: Color,
    unit: Dp,
    st: DigitalStyle,
) {
    val d = LocalDensity.current
    val c = baseColor.copy(alpha = baseColor.alpha * st.alpha)
    val big = with(d) { (unit * st.scale).toSp() }
    val small = with(d) { (unit * st.scale * 0.32f).toSp() }
    val dateSize = with(d) { (unit * st.dateScale).toSp() }
    val strokePx = with(d) { big.toPx() } * 0.025f

    val h = if (s.use24h) now.hour else (now.hour + 11) % 12 + 1
    val hourStr = if (st.stacked || (st.leadingZero ?: s.use24h)) "%02d".format(h) else h.toString()
    val colonA = if (st.blinkColon && now.second % 2 == 1) 0.12f else st.colonAlpha
    val minStr = "%02d".format(now.minute)

    val timeStyle = TextStyle(
        color = c,
        fontSize = big,
        fontWeight = st.weight,
        fontFamily = st.family,
        letterSpacing = st.letterSpacing.em,
        lineHeight = big,
        fontFeatureSettings = "tnum",
        drawStyle = if (st.outline) Stroke(width = strokePx) else Fill,
    )
    val minuteSpan = SpanStyle(
        fontWeight = st.minuteWeight ?: st.weight,
        color = c.copy(alpha = c.alpha * st.minuteAlpha),
    )
    val sideStyle = TextStyle(
        color = c.copy(alpha = c.alpha * 0.7f),
        fontSize = small,
        fontWeight = st.minuteWeight ?: st.weight,
        fontFamily = st.family,
        fontFeatureSettings = "tnum",
    )

    @Composable
    fun RowScope.Extras() {
        if (s.showSeconds) Text(":" + now.format(FMT_SEC), style = sideStyle, modifier = Modifier.alignByBaseline())
        if (!s.use24h) {
            Text(
                if (now.hour < 12) " AM" else " PM",
                style = sideStyle.copy(fontSize = small * 0.7f, fontWeight = FontWeight.Normal),
                modifier = Modifier.alignByBaseline(),
            )
        }
    }

    val colModifier = if (st.divider) Modifier.width(IntrinsicSize.Max) else Modifier
    Column(colModifier, horizontalAlignment = st.align) {
        if (st.stacked) {
            Text(hourStr, style = timeStyle)
            Row {
                Text(
                    buildAnnotatedString { withStyle(minuteSpan) { append(minStr) } },
                    style = timeStyle,
                    modifier = Modifier.alignByBaseline(),
                )
                Extras()
            }
        } else {
            Row {
                Text(
                    buildAnnotatedString {
                        append(hourStr)
                        withStyle(SpanStyle(color = c.copy(alpha = c.alpha * colonA))) { append(":") }
                        withStyle(minuteSpan) { append(minStr) }
                    },
                    style = timeStyle,
                    modifier = Modifier.alignByBaseline(),
                )
                Extras()
            }
        }
        if (st.divider) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = unit * 0.025f)
                    .height(2.dp)
                    .background(c.copy(alpha = c.alpha * 0.45f))
            )
        }
        if (s.showDate) {
            val date = now.format(DATE_FMT).let { if (st.dateUpper) it.uppercase(Locale.GERMAN) else it }
            Text(
                date,
                style = TextStyle(
                    color = c.copy(alpha = c.alpha * 0.75f),
                    fontSize = dateSize,
                    fontWeight = FontWeight.Normal,
                    fontFamily = st.family,
                    letterSpacing = if (st.dateUpper) 0.12.em else 0.em,
                ),
            )
        }
    }
}

/** Echo-Show-ähnlicher, sehr langsam wandernder Farbverlauf (wird jede Sekunde leicht verschoben). */
@Composable
private fun EchoBackground(c1: Color, c2: Color, dim: Boolean, now: LocalDateTime) {
    val t = (now.toLocalTime().toSecondOfDay() % 600) / 600.0 * 2 * PI
    val a = if (dim) 0.04f else 0.12f
    Canvas(Modifier.fillMaxSize()) {
        val p1 = Offset(
            size.width * (0.5f + 0.38f * cos(t).toFloat()),
            size.height * (0.5f + 0.40f * sin(2 * t).toFloat()),
        )
        val p2 = Offset(size.width - p1.x, size.height - p1.y)
        val rad = size.maxDimension * 0.45f
        drawRect(Brush.radialGradient(listOf(c1.copy(alpha = a), Color.Transparent), center = p1, radius = rad))
        drawRect(Brush.radialGradient(listOf(c2.copy(alpha = a * 0.6f), Color.Transparent), center = p2, radius = rad))
    }
}

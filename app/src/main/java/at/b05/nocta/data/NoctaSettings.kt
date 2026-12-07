package at.b05.nocta.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

enum class Face(val label: String) {
    ECHO("Echo"),
    DIGITAL("Klar"),
    THIN("Dünn"),
    CONTRAST("Kontrast"),
    STACKED("Gestapelt"),
    OUTLINE("Kontur"),
    CONDENSED("Schmal"),
    MONO("Mono"),
    ELEGANT("Elegant"),
    LINE("Linie"),
    NIGHT("Nacht"),
}

/** Farben bewusst ohne Rot-/Grüntöne. argb2 != argb ergibt einen Farbverlauf. */
enum class Palette(val label: String, val argb: Long, val argb2: Long = argb) {
    // Einfarbig
    ICE("Eisblau", 0xFF8EC5FF),
    WHITE("Weiß", 0xFFE9EEF4),
    PEARL("Perlmutt", 0xFFF3EDE2),
    SKY("Himmelblau", 0xFF5AB0FF),
    COBALT("Kobalt", 0xFF5C86FF),
    TEAL("Türkis", 0xFF4FD1C5),
    AMBER("Bernstein", 0xFFFFB547),
    GOLD("Gold", 0xFFE8C872),
    SAND("Sand", 0xFFD9C3A0),
    LAVENDER("Lavendel", 0xFFB9A6FF),
    VIOLET("Violett", 0xFF9B7BFF),
    LILAC("Flieder", 0xFFD6B4FF),
    // Verläufe
    AURORA("Polarlicht", 0xFF4FD1C5, 0xFF9B7BFF),
    OCEAN("Ozean", 0xFF5AB0FF, 0xFF4FD1C5),
    DUSK("Dämmerung", 0xFFFFB547, 0xFFB9A6FF),
    MOON("Mondlicht", 0xFFF3EDE2, 0xFF8EC5FF),
    GLACIER("Gletscher", 0xFFE9EEF4, 0xFF5C86FF),
    HONEY("Honig", 0xFFFFE29A, 0xFFFFB547),
    NEBULA("Nebel", 0xFF8EC5FF, 0xFFD6B4FF);

    val isGradient: Boolean get() = argb != argb2
}

enum class ColorMode(val label: String) {
    FIXED("Fest"),
    FLOW("Fließend wechseln"),
    DAILY("Täglich andere Farbe"),
}

enum class Rotation(val label: String) {
    OFF("Aus"),
    HOURLY("Stündlich"),
    DAILY("Täglich"),
}

enum class Tri(val label: String) {
    STYLE("Stil"), ON("Ja"), OFF("Nein");

    fun or(def: Boolean): Boolean = when (this) { STYLE -> def; ON -> true; OFF -> false }
}

enum class FontChoice(val label: String) {
    STYLE("Stil"), SANS("Sans"), CONDENSED("Schmal"), SERIF("Serif"), MONO("Mono"),
}

enum class AlignChoice(val label: String) {
    STYLE("Stil"), LEFT("Links"), CENTER("Mitte"), RIGHT("Rechts"),
}

enum class ColonMode(val label: String) {
    STYLE("Stil"), NORMAL("Normal"), DIM("Gedimmt"), BLINK("Blinkend"),
}

/** Feineinstellungen für ein Zifferblatt (Editor). Standardwerte = unverändert. */
data class FaceTweak(
    val sizePct: Int = 100,
    val weight: Int = 0,              // 0 = Stil, sonst 100…900
    val font: FontChoice = FontChoice.STYLE,
    val spacing: Int = 0,             // Zeichenabstand in 1/100 em (zusätzlich)
    val align: AlignChoice = AlignChoice.STYLE,
    val colon: ColonMode = ColonMode.STYLE,
    val minutePct: Int = 0,           // 0 = Stil, sonst Helligkeit der Minuten in %
    val datePct: Int = 100,
    val dateUpper: Tri = Tri.STYLE,
    val outline: Tri = Tri.STYLE,
    val leadingZero: Tri = Tri.STYLE,
)

/**
 * Zeitfenster, in dem die Uhr angezeigt wird.
 * days: Bit 0 = Montag … Bit 6 = Sonntag. start/end in Minuten ab Mitternacht.
 * end <= start bedeutet: über Mitternacht (endet am Folgetag).
 */
data class TimeWindow(val days: Int, val start: Int, val end: Int) {
    fun has(day: Int): Boolean = ((days shr day) and 1) == 1
}

data class NoctaSettings(
    val face: Face = Face.ECHO,
    val palette: Palette = Palette.ICE,
    val use24h: Boolean = true,
    val showSeconds: Boolean = false,
    val showDate: Boolean = true,
    val rotation: Rotation = Rotation.OFF,
    val rotationExcluded: Set<Face> = emptySet(),
    val colorMode: ColorMode = ColorMode.FIXED,
    val tweaks: Map<Face, FaceTweak> = emptyMap(),
    // Burn-in-Schutz
    val pixelShift: Boolean = true,
    val driftMinutes: Int = 10,
    // Zeitplan
    val scheduleEnabled: Boolean = true,
    val windows: List<TimeWindow> = listOf(TimeWindow(0x7F, 6 * 60, 22 * 60)),
    val screenOffAtEnd: Boolean = true,
    // Bildschirm manuell eingeschaltet -> Uhr außerhalb des Zeitplans zeigen
    val screenOnOverride: Boolean = true,
    val overrideMinutes: Int = 360,
    // Nachts dimmen
    val dimEnabled: Boolean = true,
    val dimStart: Int = 21 * 60,
    val dimEnd: Int = 7 * 60,
    val dimLevel: Float = 0.15f,
)

object Prefs {
    private fun sp(c: Context) = c.getSharedPreferences("nocta", Context.MODE_PRIVATE)

    private inline fun <reified T : Enum<T>> enumOr(name: String?, def: T): T =
        if (name == null) def else runCatching { enumValueOf<T>(name) }.getOrDefault(def)

    fun load(c: Context): NoctaSettings {
        val p = sp(c)
        val d = NoctaSettings()
        val windows = p.getString("windows", null)?.let { raw ->
            runCatching {
                val arr = JSONArray(raw)
                (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    TimeWindow(o.getInt("days"), o.getInt("start"), o.getInt("end"))
                }
            }.getOrNull()
        } ?: d.windows
        return NoctaSettings(
            face = enumOr(p.getString("face", null), d.face),
            palette = enumOr(p.getString("palette", null), d.palette),
            use24h = p.getBoolean("use24h", d.use24h),
            showSeconds = p.getBoolean("showSeconds", d.showSeconds),
            showDate = p.getBoolean("showDate", d.showDate),
            rotation = enumOr(p.getString("rotation", null), d.rotation),
            rotationExcluded = p.getString("rotationExcluded", "")!!.split(',')
                .mapNotNull { n -> runCatching { enumValueOf<Face>(n) }.getOrNull() }.toSet(),
            colorMode = enumOr(p.getString("colorMode", null), d.colorMode),
            tweaks = p.getString("tweaks", null)?.let { parseTweaks(it) } ?: emptyMap(),
            pixelShift = p.getBoolean("pixelShift", d.pixelShift),
            driftMinutes = p.getInt("driftMinutes", d.driftMinutes),
            scheduleEnabled = p.getBoolean("scheduleEnabled", d.scheduleEnabled),
            windows = windows,
            screenOffAtEnd = p.getBoolean("screenOffAtEnd", d.screenOffAtEnd),
            screenOnOverride = p.getBoolean("screenOnOverride", d.screenOnOverride),
            overrideMinutes = p.getInt("overrideMinutes", d.overrideMinutes),
            dimEnabled = p.getBoolean("dimEnabled", d.dimEnabled),
            dimStart = p.getInt("dimStart", d.dimStart),
            dimEnd = p.getInt("dimEnd", d.dimEnd),
            dimLevel = p.getFloat("dimLevel", d.dimLevel),
        )
    }

    private fun parseTweaks(raw: String): Map<Face, FaceTweak> = runCatching {
        val root = JSONObject(raw)
        val out = mutableMapOf<Face, FaceTweak>()
        val d = FaceTweak()
        for (key in root.keys()) {
            val face = runCatching { enumValueOf<Face>(key) }.getOrNull() ?: continue
            val o = root.getJSONObject(key)
            out[face] = FaceTweak(
                sizePct = o.optInt("size", d.sizePct),
                weight = o.optInt("weight", d.weight),
                font = enumOr(o.optString("font", ""), d.font),
                spacing = o.optInt("spacing", d.spacing),
                align = enumOr(o.optString("align", ""), d.align),
                colon = enumOr(o.optString("colon", ""), d.colon),
                minutePct = o.optInt("minute", d.minutePct),
                datePct = o.optInt("date", d.datePct),
                dateUpper = enumOr(o.optString("dateUpper", ""), d.dateUpper),
                outline = enumOr(o.optString("outline", ""), d.outline),
                leadingZero = enumOr(o.optString("zero", ""), d.leadingZero),
            )
        }
        out
    }.getOrDefault(emptyMap())

    private fun tweaksJson(map: Map<Face, FaceTweak>): String {
        val root = JSONObject()
        map.forEach { (f, t) ->
            root.put(
                f.name, JSONObject()
                    .put("size", t.sizePct).put("weight", t.weight).put("font", t.font.name)
                    .put("spacing", t.spacing).put("align", t.align.name).put("colon", t.colon.name)
                    .put("minute", t.minutePct).put("date", t.datePct).put("dateUpper", t.dateUpper.name)
                    .put("outline", t.outline.name).put("zero", t.leadingZero.name)
            )
        }
        return root.toString()
    }

    /** Zeitpunkt (ms), bis zu dem die Uhr außerhalb des Zeitplans angezeigt bleibt. */
    fun overrideUntil(c: Context): Long = sp(c).getLong("overrideUntil", 0L)

    fun setOverrideUntil(c: Context, until: Long) {
        sp(c).edit().putLong("overrideUntil", until).apply()
    }

    /** Zeitpunkt (ms), bis zu dem die Nacht-Dimmung zum Testen erzwungen wird. */
    fun dimTestUntil(c: Context): Long = sp(c).getLong("dimTestUntil", 0L)

    fun setDimTestUntil(c: Context, until: Long) {
        sp(c).edit().putLong("dimTestUntil", until).apply()
    }

    fun save(c: Context, s: NoctaSettings) {
        val arr = JSONArray()
        s.windows.forEach { w ->
            arr.put(JSONObject().put("days", w.days).put("start", w.start).put("end", w.end))
        }
        sp(c).edit()
            .putString("face", s.face.name)
            .putString("palette", s.palette.name)
            .putBoolean("use24h", s.use24h)
            .putBoolean("showSeconds", s.showSeconds)
            .putBoolean("showDate", s.showDate)
            .putString("rotation", s.rotation.name)
            .putString("rotationExcluded", s.rotationExcluded.joinToString(",") { it.name })
            .putString("colorMode", s.colorMode.name)
            .putString("tweaks", tweaksJson(s.tweaks))
            .putBoolean("pixelShift", s.pixelShift)
            .putInt("driftMinutes", s.driftMinutes)
            .putBoolean("scheduleEnabled", s.scheduleEnabled)
            .putString("windows", arr.toString())
            .putBoolean("screenOffAtEnd", s.screenOffAtEnd)
            .putBoolean("screenOnOverride", s.screenOnOverride)
            .putInt("overrideMinutes", s.overrideMinutes)
            .putBoolean("dimEnabled", s.dimEnabled)
            .putInt("dimStart", s.dimStart)
            .putInt("dimEnd", s.dimEnd)
            .putFloat("dimLevel", s.dimLevel)
            .apply()
    }
}

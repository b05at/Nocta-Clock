package at.b05.nocta.data

import java.time.LocalDate
import java.time.LocalDateTime

object Schedule {
    /** Montag = 0 … Sonntag = 6 */
    fun dayIndex(d: LocalDate): Int = d.dayOfWeek.value - 1

    /** Liegt Minute m im Bereich [start, end)? Bereich darf über Mitternacht gehen. */
    fun inRange(m: Int, start: Int, end: Int): Boolean =
        if (start == end) false
        else if (start < end) m in start until end
        else m >= start || m < end

    fun isActive(s: NoctaSettings, now: LocalDateTime): Boolean {
        val m = now.hour * 60 + now.minute
        val today = dayIndex(now.toLocalDate())
        val yesterday = (today + 6) % 7
        return s.windows.any { w ->
            when {
                w.start == w.end -> false
                w.start < w.end -> w.has(today) && m >= w.start && m < w.end
                else -> (w.has(today) && m >= w.start) || (w.has(yesterday) && m < w.end)
            }
        }
    }

    /** Nächster Startzeitpunkt eines Zeitfensters nach [now]. */
    fun nextStart(s: NoctaSettings, now: LocalDateTime): LocalDateTime? {
        var best: LocalDateTime? = null
        for (offset in 0..7) {
            val date = now.toLocalDate().plusDays(offset.toLong())
            val d = dayIndex(date)
            for (w in s.windows) {
                if (w.start == w.end || !w.has(d)) continue
                val t = date.atTime(w.start / 60, w.start % 60)
                if (t.isAfter(now) && (best == null || t.isBefore(best))) best = t
            }
        }
        return best
    }

    fun fmt(minutes: Int): String = "%02d:%02d".format(minutes / 60, minutes % 60)
}

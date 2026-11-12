package ro.tnote.app.domain.alarm

import java.time.LocalDate
import java.time.ZonedDateTime

/** Calcul pur al urmatoarei declansari (testabil fara Android). daysMask: bit0=Luni .. bit6=Duminica. */
object AlarmTime {
    fun next(hour: Int, minute: Int, daysMask: Int, dateEpochDay: Long?, now: ZonedDateTime): ZonedDateTime? {
        fun at(d: LocalDate) = d.atTime(hour, minute).atZone(now.zone)
        if (daysMask == 0) {
            if (dateEpochDay != null) {
                val t = at(LocalDate.ofEpochDay(dateEpochDay))
                return if (t.isAfter(now)) t else null
            }
            val today = at(now.toLocalDate())
            return if (today.isAfter(now)) today else at(now.toLocalDate().plusDays(1))
        }
        for (i in 0..7) {
            val d = now.toLocalDate().plusDays(i.toLong())
            if (daysMask and (1 shl (d.dayOfWeek.value - 1)) != 0) {
                val t = at(d)
                if (t.isAfter(now)) return t
            }
        }
        return null
    }
}

/** Tipare de vibratie: 0 = fara. */
object VibrationPatterns {
    val patterns: List<LongArray?> = listOf(
        null,
        longArrayOf(0, 500, 500),
        longArrayOf(0, 1200, 600),
        longArrayOf(0, 150, 150, 150, 150, 150, 900),
        longArrayOf(0, 200, 100, 200, 100, 200, 400, 600, 400, 600, 400, 600, 400, 200, 100, 200, 100, 200, 1200),
    )
}

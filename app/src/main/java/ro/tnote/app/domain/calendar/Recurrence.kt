package ro.tnote.app.domain.calendar

import ro.tnote.app.data.db.CalendarTaskEntity
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

object Rec {
    const val NONE = 0
    const val DAILY = 1
    const val WEEKLY = 2
    const val MONTHLY = 3
    const val YEARLY = 4
    const val EVERY_N_DAYS = 5
}

/** Reguli de recurenta (pure, testabile). Data de start = task.dateEpochDay. */
object Recurrence {
    fun occursOn(t: CalendarTaskEntity, date: LocalDate): Boolean {
        val start = LocalDate.ofEpochDay(t.dateEpochDay)
        if (date.isBefore(start)) return false
        t.recurUntilEpochDay?.let { if (date.toEpochDay() > it) return false }
        return when (t.recurType) {
            Rec.NONE -> date == start
            Rec.DAILY -> true
            Rec.EVERY_N_DAYS -> ChronoUnit.DAYS.between(start, date) % t.recurInterval.coerceAtLeast(1) == 0L
            Rec.WEEKLY -> {
                val mask = if (t.recurDaysMask == 0) 1 shl (start.dayOfWeek.value - 1) else t.recurDaysMask
                mask and (1 shl (date.dayOfWeek.value - 1)) != 0
            }
            Rec.MONTHLY -> date.dayOfMonth == minOf(start.dayOfMonth, date.lengthOfMonth())
            Rec.YEARLY -> date.month == start.month && date.dayOfMonth == minOf(start.dayOfMonth, date.lengthOfMonth())
            else -> false
        }
    }

    /** Prima aparitie >= from (cel mult ~4 ani inainte), sau null. */
    fun nextDate(t: CalendarTaskEntity, from: LocalDate, horizonDays: Int = 1500): LocalDate? {
        var d = maxOf(from, LocalDate.ofEpochDay(t.dateEpochDay))
        repeat(horizonDays) {
            if (occursOn(t, d)) return d
            t.recurUntilEpochDay?.let { if (d.toEpochDay() > it) return null }
            if (t.recurType == Rec.NONE) return null
            d = d.plusDays(1)
        }
        return null
    }
}

data class Triggers(val notifyAt: ZonedDateTime?, val alarmAt: ZonedDateTime?)

object CalendarSchedule {
    const val ALL_DAY_DEFAULT_MINUTE = 9 * 60

    /** excluded = zile (epochDay) bifate sau sarite. Intoarce urmatoarele declansari de notificare/alarma > now. */
    fun nextTriggers(t: CalendarTaskEntity, excluded: Set<Long>, now: ZonedDateTime): Triggers {
        fun at(d: LocalDate, minute: Int) = d.atStartOfDay(now.zone).plusMinutes(minute.toLong())
        val taskMinute = if (t.allDay) ALL_DAY_DEFAULT_MINUTE else (t.startMinute ?: ALL_DAY_DEFAULT_MINUTE)

        fun find(enabled: Boolean, pick: (LocalDate) -> ZonedDateTime): ZonedDateTime? {
            if (!enabled) return null
            var d = Recurrence.nextDate(t, now.toLocalDate())
            var guard = 0
            while (d != null && guard++ < 400) {
                if (d.toEpochDay() !in excluded) {
                    val trig = pick(d)
                    if (trig.isAfter(now.plusSeconds(1))) return trig
                }
                d = Recurrence.nextDate(t, d.plusDays(1))
            }
            return null
        }
        val notify = find(t.notifyEnabled) { d -> at(d, t.notifyAtMinuteOfDay ?: taskMinute) }
        val alarm = find(t.alarmEnabled) { d -> at(d, taskMinute).minusMinutes(t.alarmOffsetMinutes.toLong()) }
        return Triggers(notify, alarm)
    }
}

enum class Holiday { NEW_YEAR, BAPTISM, JOHN, UNIRII, GOOD_FRIDAY, EASTER, EASTER_MON, LABOUR, PENTECOST, PENTECOST_MON, CHILDREN, ASSUMPTION, ANDREW, NATIONAL, CHRISTMAS }

/** Sarbatori legale Romania, calculate offline. */
object RoHolidays {
    fun orthodoxEaster(year: Int): LocalDate {
        val a = year % 4
        val b = year % 7
        val c = year % 19
        val d = (19 * c + 15) % 30
        val e = (2 * a + 4 * b - d + 34) % 7
        val month = (d + e + 114) / 31
        val day = (d + e + 114) % 31 + 1
        val julian = LocalDate.of(year, month, day)
        return julian.plusDays(13) // 1900-2099
    }

    fun forYear(y: Int): Map<LocalDate, Holiday> {
        val e = orthodoxEaster(y)
        return mapOf(
            LocalDate.of(y, 1, 1) to Holiday.NEW_YEAR, LocalDate.of(y, 1, 2) to Holiday.NEW_YEAR,
            LocalDate.of(y, 1, 6) to Holiday.BAPTISM, LocalDate.of(y, 1, 7) to Holiday.JOHN,
            LocalDate.of(y, 1, 24) to Holiday.UNIRII,
            e.minusDays(2) to Holiday.GOOD_FRIDAY, e to Holiday.EASTER, e.plusDays(1) to Holiday.EASTER_MON,
            LocalDate.of(y, 5, 1) to Holiday.LABOUR,
            e.plusDays(49) to Holiday.PENTECOST, e.plusDays(50) to Holiday.PENTECOST_MON,
            LocalDate.of(y, 6, 1) to Holiday.CHILDREN,
            LocalDate.of(y, 8, 15) to Holiday.ASSUMPTION,
            LocalDate.of(y, 11, 30) to Holiday.ANDREW, LocalDate.of(y, 12, 1) to Holiday.NATIONAL,
            LocalDate.of(y, 12, 25) to Holiday.CHRISTMAS, LocalDate.of(y, 12, 26) to Holiday.CHRISTMAS,
        )
    }
}

data class DayItem(val task: CalendarTaskEntity, val date: LocalDate, val done: Boolean)

object DayQuery {
    /** done/skipped pe (taskId, epochDay). */
    fun itemsOn(
        tasks: List<CalendarTaskEntity>, done: Set<Pair<Long, Long>>, skipped: Set<Pair<Long, Long>>, date: LocalDate,
    ): List<DayItem> = tasks
        .filter { Recurrence.occursOn(it, date) && (it.id to date.toEpochDay()) !in skipped }
        .map { DayItem(it, date, (it.id to date.toEpochDay()) in done) }
        .sortedWith(compareBy({ !it.task.allDay }, { it.task.startMinute ?: 0 }, { it.task.title.lowercase() }))
}

object Ics {
    private fun esc(s: String) = s.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,").replace("\n", "\\n")

    private val DAYS = listOf("MO", "TU", "WE", "TH", "FR", "SA", "SU")

    fun forTasks(items: List<DayItem>): String {
        val sb = StringBuilder("BEGIN:VCALENDAR\r\nVERSION:2.0\r\nPRODID:-//TNote//RO\r\n")
        for ((i, it) in items.withIndex()) {
            val t = it.task
            val d = it.date
            fun ymd(x: LocalDate) = "%04d%02d%02d".format(x.year, x.monthValue, x.dayOfMonth)
            fun hm(m: Int) = "%02d%02d00".format(m / 60, m % 60)
            sb.append("BEGIN:VEVENT\r\nUID:tnote-${t.id}-${d.toEpochDay()}-$i@tnote\r\n")
            if (t.allDay || t.startMinute == null) {
                sb.append("DTSTART;VALUE=DATE:${ymd(d)}\r\nDTEND;VALUE=DATE:${ymd(d.plusDays(1))}\r\n")
            } else {
                sb.append("DTSTART:${ymd(d)}T${hm(t.startMinute)}\r\n")
                sb.append("DTEND:${ymd(d)}T${hm(t.endMinute ?: (t.startMinute + 60).coerceAtMost(1439))}\r\n")
            }
            sb.append("SUMMARY:${esc(t.title)}\r\n")
            if (t.description.isNotBlank()) sb.append("DESCRIPTION:${esc(t.description)}\r\n")
            val rule = when (t.recurType) {
                Rec.DAILY -> "FREQ=DAILY"
                Rec.EVERY_N_DAYS -> "FREQ=DAILY;INTERVAL=${t.recurInterval.coerceAtLeast(1)}"
                Rec.WEEKLY -> "FREQ=WEEKLY" + if (t.recurDaysMask != 0) ";BYDAY=" + DAYS.filterIndexed { k, _ -> t.recurDaysMask and (1 shl k) != 0 }.joinToString(",") else ""
                Rec.MONTHLY -> "FREQ=MONTHLY"
                Rec.YEARLY -> "FREQ=YEARLY"
                else -> null
            }
            if (rule != null) {
                val until = t.recurUntilEpochDay?.let { u -> ";UNTIL=${ymd(LocalDate.ofEpochDay(u))}" } ?: ""
                sb.append("RRULE:$rule$until\r\n")
            }
            sb.append("END:VEVENT\r\n")
        }
        sb.append("END:VCALENDAR\r\n")
        return sb.toString()
    }
}

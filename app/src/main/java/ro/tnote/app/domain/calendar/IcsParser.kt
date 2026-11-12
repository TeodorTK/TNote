package ro.tnote.app.domain.calendar

import ro.tnote.app.data.db.CalendarTaskEntity
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

/** Import .ics (VEVENT): titlu, descriere, data/ora, toata ziua, durata si RRULE de baza. */
object IcsParser {
    private fun unfold(text: String): List<String> {
        val out = ArrayList<String>()
        for (raw in text.replace("\r\n", "\n").replace('\r', '\n').split('\n')) {
            if ((raw.startsWith(" ") || raw.startsWith("\t")) && out.isNotEmpty()) out[out.lastIndex] = out.last() + raw.substring(1)
            else out += raw
        }
        return out
    }

    private fun unescape(s: String) = s.replace("\\n", "\n").replace("\\N", "\n").replace("\\,", ",").replace("\\;", ";").replace("\\\\", "\\")

    private class Prop(val name: String, val params: Map<String, String>, val value: String)

    private fun prop(line: String): Prop? {
        val colon = line.indexOf(':')
        if (colon < 0) return null
        val head = line.substring(0, colon).split(';')
        val params = head.drop(1).mapNotNull { p -> p.split('=', limit = 2).takeIf { it.size == 2 }?.let { it[0].uppercase() to it[1] } }.toMap()
        return Prop(head[0].uppercase(), params, line.substring(colon + 1))
    }

    private data class When(val date: LocalDate, val minute: Int?)

    private fun parseWhen(p: Prop, zone: ZoneId): When? = runCatching {
        val v = p.value.trim()
        if (p.params["VALUE"] == "DATE" || v.length == 8) {
            When(LocalDate.of(v.substring(0, 4).toInt(), v.substring(4, 6).toInt(), v.substring(6, 8).toInt()), null)
        } else {
            val ldt = LocalDateTime.of(
                v.substring(0, 4).toInt(), v.substring(4, 6).toInt(), v.substring(6, 8).toInt(),
                v.substring(9, 11).toInt(), v.substring(11, 13).toInt(),
            )
            val local = if (v.endsWith("Z")) ldt.atOffset(ZoneOffset.UTC).atZoneSameInstant(zone).toLocalDateTime() else ldt
            When(local.toLocalDate(), local.hour * 60 + local.minute)
        }
    }.getOrNull()

    fun parse(text: String, notifyDefault: Boolean = true, zone: ZoneId = ZoneId.systemDefault()): List<CalendarTaskEntity> {
        val result = ArrayList<CalendarTaskEntity>()
        var cur: MutableList<Prop>? = null
        for (line in unfold(text)) {
            when {
                line.equals("BEGIN:VEVENT", true) -> cur = ArrayList()
                line.equals("END:VEVENT", true) -> { cur?.let { build(it, notifyDefault, zone)?.let(result::add) }; cur = null }
                cur != null -> prop(line)?.let { cur.add(it) }
            }
        }
        return result
    }

    private fun build(props: List<Prop>, notify: Boolean, zone: ZoneId): CalendarTaskEntity? {
        fun get(n: String) = props.firstOrNull { it.name == n }
        val start = get("DTSTART")?.let { parseWhen(it, zone) } ?: return null
        val end = get("DTEND")?.let { parseWhen(it, zone) }
        val allDay = start.minute == null
        var endMinute: Int? = null
        var until: Long? = null
        if (!allDay && end?.minute != null && end.date == start.date && end.minute > start.minute!!) endMinute = end.minute
        // eveniment de toata ziua pe mai multe zile => zilnic pana in ziua dinaintea DTEND
        var recType = Rec.NONE
        var interval = 1
        var mask = 0
        if (allDay && end != null && end.date.isAfter(start.date.plusDays(1))) {
            recType = Rec.DAILY; until = end.date.minusDays(1).toEpochDay()
        }
        get("RRULE")?.let { r ->
            val kv = r.value.split(';').mapNotNull { p -> p.split('=', limit = 2).takeIf { it.size == 2 }?.let { it[0].uppercase() to it[1] } }.toMap()
            interval = kv["INTERVAL"]?.toIntOrNull()?.coerceAtLeast(1) ?: 1
            when (kv["FREQ"]?.uppercase()) {
                "DAILY" -> if (interval > 1) recType = Rec.EVERY_N_DAYS else recType = Rec.DAILY
                "WEEKLY" -> {
                    recType = Rec.WEEKLY
                    val days = listOf("MO", "TU", "WE", "TH", "FR", "SA", "SU")
                    kv["BYDAY"]?.split(',')?.forEach { d -> days.indexOf(d.takeLast(2).uppercase()).takeIf { it >= 0 }?.let { mask = mask or (1 shl it) } }
                }
                "MONTHLY" -> recType = Rec.MONTHLY
                "YEARLY" -> recType = Rec.YEARLY
            }
            kv["UNTIL"]?.let { u -> parseWhen(Prop("UNTIL", emptyMap(), u), zone)?.let { until = it.date.toEpochDay() } }
        }
        val title = get("SUMMARY")?.value?.let(::unescape)?.trim().orEmpty().ifEmpty { "(no title)" }
        val task = CalendarTaskEntity(
            title = title, description = get("DESCRIPTION")?.value?.let(::unescape)?.trim().orEmpty(),
            dateEpochDay = start.date.toEpochDay(), allDay = allDay, startMinute = start.minute, endMinute = endMinute,
            notifyEnabled = notify, recurType = recType, recurInterval = interval, recurDaysMask = mask,
            recurUntilEpochDay = until, createdAt = 0, updatedAt = 0,
        )
        // COUNT => data ultimei aparitii
        val count = get("RRULE")?.value?.split(';')?.firstOrNull { it.uppercase().startsWith("COUNT=") }?.substringAfter('=')?.toIntOrNull()
        if (count != null && recType != Rec.NONE && until == null) {
            var d = start.date
            var n = 0
            var last = d
            var guard = 0
            while (n < count && guard++ < 5000) {
                val next = Recurrence.nextDate(task, d) ?: break
                last = next; n++; d = next.plusDays(1)
            }
            return task.copy(recurUntilEpochDay = last.toEpochDay())
        }
        return task
    }
}

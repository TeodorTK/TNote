package ro.tnote.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ro.tnote.app.data.db.CalendarTaskEntity
import ro.tnote.app.domain.calendar.CalendarSchedule
import ro.tnote.app.domain.calendar.Ics
import ro.tnote.app.domain.calendar.DayItem
import ro.tnote.app.domain.calendar.Rec
import ro.tnote.app.domain.calendar.Recurrence
import ro.tnote.app.domain.calendar.RoHolidays
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class CalendarTest {
    private val zone = ZoneId.of("Europe/Bucharest")
    private fun d(s: String) = LocalDate.parse(s)
    private fun t(date: String, type: Int = 0, interval: Int = 1, mask: Int = 0, until: String? = null, start: Int? = 600) =
        CalendarTaskEntity(
            title = "x", dateEpochDay = d(date).toEpochDay(), startMinute = start,
            recurType = type, recurInterval = interval, recurDaysMask = mask,
            recurUntilEpochDay = until?.let { d(it).toEpochDay() }, createdAt = 0, updatedAt = 0,
        )

    @Test fun none() {
        val x = t("2026-11-12")
        assertTrue(Recurrence.occursOn(x, d("2026-11-12")))
        assertFalse(Recurrence.occursOn(x, d("2026-11-13")))
    }

    @Test fun everyNDaysAndUntil() {
        val x = t("2026-11-01", Rec.EVERY_N_DAYS, interval = 3, until = "2026-11-10")
        assertTrue(Recurrence.occursOn(x, d("2026-11-04")))
        assertFalse(Recurrence.occursOn(x, d("2026-11-05")))
        assertFalse(Recurrence.occursOn(x, d("2026-11-13")))
        assertNull(Recurrence.nextDate(x, d("2026-11-11")))
    }

    @Test fun weeklyMonthlyYearly() {
        val w = t("2026-11-02", Rec.WEEKLY, mask = 1 or 4) // luni si miercuri
        assertTrue(Recurrence.occursOn(w, d("2026-11-11")))
        assertFalse(Recurrence.occursOn(w, d("2026-11-12")))
        val m = t("2026-01-31", Rec.MONTHLY)
        assertTrue(Recurrence.occursOn(m, d("2026-02-28"))) // clamp
        assertTrue(Recurrence.occursOn(m, d("2026-03-31")))
        val y = t("2024-02-29", Rec.YEARLY)
        assertTrue(Recurrence.occursOn(y, d("2025-02-28")))
        assertTrue(Recurrence.occursOn(y, d("2028-02-29")))
    }

    @Test fun triggersSkipPastAndDone() {
        val now = LocalDateTime.parse("2026-11-12T10:30").atZone(zone)
        // zilnic la 10:00 cu notificare la ora taskului: azi a trecut -> maine
        val daily = t("2026-11-01", Rec.DAILY).copy(notifyEnabled = true)
        assertEquals(LocalDateTime.parse("2026-11-13T10:00").atZone(zone), CalendarSchedule.nextTriggers(daily, emptySet(), now).notifyAt)
        // maine bifat -> poimaine
        val ex = setOf(d("2026-11-13").toEpochDay())
        assertEquals(LocalDateTime.parse("2026-11-14T10:00").atZone(zone), CalendarSchedule.nextTriggers(daily, ex, now).notifyAt)
        // notificare la 08:00 in ziua taskului (task maine 10:00)
        val custom = t("2026-11-13").copy(notifyAtMinuteOfDay = 480)
        assertEquals(LocalDateTime.parse("2026-11-13T08:00").atZone(zone), CalendarSchedule.nextTriggers(custom, emptySet(), now).notifyAt)
        // alarma cu 1 zi inainte
        val al = t("2026-11-14").copy(alarmEnabled = true, alarmOffsetMinutes = 1440, notifyEnabled = false)
        val tr = CalendarSchedule.nextTriggers(al, emptySet(), now)
        assertEquals(LocalDateTime.parse("2026-11-13T10:00").atZone(zone), tr.alarmAt)
        assertNull(tr.notifyAt)
    }

    @Test fun orthodoxEaster() {
        assertEquals(d("2026-04-12"), RoHolidays.orthodoxEaster(2026))
        assertEquals(d("2025-04-20"), RoHolidays.orthodoxEaster(2025))
        assertEquals(d("2024-05-05"), RoHolidays.orthodoxEaster(2024))
    }

    @Test fun icsHasRrule() {
        val x = t("2026-11-02", Rec.WEEKLY, mask = 1 or 4, until = "2026-12-31")
        val s = Ics.forTasks(listOf(DayItem(x, d("2026-11-02"), false)))
        assertTrue(s.contains("RRULE:FREQ=WEEKLY;BYDAY=MO,WE;UNTIL=20261231"))
        assertNotNull(s)
    }
}

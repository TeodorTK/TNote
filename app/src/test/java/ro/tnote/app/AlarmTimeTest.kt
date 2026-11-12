package ro.tnote.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ro.tnote.app.domain.alarm.AlarmTime
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class AlarmTimeTest {
    private val zone = ZoneId.of("Europe/Bucharest")
    private fun now(s: String) = LocalDateTime.parse(s).atZone(zone) // 2026-11-12 = joi

    @Test fun oneShotNoDateTodayOrTomorrow() {
        assertEquals(now("2026-11-12T18:00"), AlarmTime.next(18, 0, 0, null, now("2026-11-12T10:00")))
        assertEquals(now("2026-11-13T08:00"), AlarmTime.next(8, 0, 0, null, now("2026-11-12T10:00")))
    }

    @Test fun oneShotWithPastDateIsNull() {
        val d = LocalDate.of(2026, 11, 1).toEpochDay()
        assertNull(AlarmTime.next(8, 0, 0, d, now("2026-11-12T10:00")))
        val f = LocalDate.of(2026, 11, 20).toEpochDay()
        assertEquals(now("2026-11-20T08:30"), AlarmTime.next(8, 30, 0, f, now("2026-11-12T10:00")))
    }

    @Test fun weekdays() {
        val monWed = 1 or 4
        // joi 12 nov -> urmatoarea luni 16
        assertEquals(now("2026-11-16T07:00"), AlarmTime.next(7, 0, monWed, null, now("2026-11-12T10:00")))
        // joi, doar joi, ora trecuta -> joia viitoare
        val thu = 1 shl 3
        assertEquals(now("2026-11-19T07:00"), AlarmTime.next(7, 0, thu, null, now("2026-11-12T10:00")))
        assertEquals(now("2026-11-12T23:00"), AlarmTime.next(23, 0, thu, null, now("2026-11-12T10:00")))
    }
}

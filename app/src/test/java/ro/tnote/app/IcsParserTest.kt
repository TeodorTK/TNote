package ro.tnote.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ro.tnote.app.domain.calendar.IcsParser
import ro.tnote.app.domain.calendar.Rec
import java.time.LocalDate
import java.time.ZoneId

class IcsParserTest {
    private val zone = ZoneId.of("Europe/Bucharest")
    private fun d(s: String) = LocalDate.parse(s).toEpochDay()

    @Test fun simpleTimedEventWithEscapesAndFolding() {
        val ics = "BEGIN:VCALENDAR\r\nBEGIN:VEVENT\r\nSUMMARY:Intalnire\\, cu Ana\r\nDESCRIPTION:linia1\\nlinia2 \r\n  continuare\r\nDTSTART:20261112T093000\r\nDTEND:20261112T103000\r\nEND:VEVENT\r\nEND:VCALENDAR\r\n"
        val t = IcsParser.parse(ics, zone = zone).single()
        assertEquals("Intalnire, cu Ana", t.title)
        assertTrue(t.description.startsWith("linia1\nlinia2"))
        assertEquals(d("2026-11-12"), t.dateEpochDay)
        assertEquals(9 * 60 + 30, t.startMinute)
        assertEquals(10 * 60 + 30, t.endMinute)
        assertEquals(false, t.allDay)
    }

    @Test fun utcIsConvertedToLocal() {
        val ics = "BEGIN:VEVENT\nSUMMARY:x\nDTSTART:20261112T070000Z\nEND:VEVENT"
        val t = IcsParser.parse(ics, zone = zone).single()
        assertEquals(9 * 60, t.startMinute) // UTC+2 iarna
    }

    @Test fun allDayMultiDayBecomesDailyUntil() {
        val ics = "BEGIN:VEVENT\nSUMMARY:Concediu\nDTSTART;VALUE=DATE:20261201\nDTEND;VALUE=DATE:20261204\nEND:VEVENT"
        val t = IcsParser.parse(ics, zone = zone).single()
        assertEquals(true, t.allDay)
        assertEquals(Rec.DAILY, t.recurType)
        assertEquals(d("2026-12-03"), t.recurUntilEpochDay)
    }

    @Test fun weeklyByDayUntil() {
        val ics = "BEGIN:VEVENT\nSUMMARY:Sala\nDTSTART:20261102T180000\nRRULE:FREQ=WEEKLY;BYDAY=MO,WE;UNTIL=20261231T000000Z\nEND:VEVENT"
        val t = IcsParser.parse(ics, zone = zone).single()
        assertEquals(Rec.WEEKLY, t.recurType)
        assertEquals(1 or 4, t.recurDaysMask)
        assertEquals(d("2026-12-31"), t.recurUntilEpochDay)
    }

    @Test fun countBecomesUntil() {
        val ics = "BEGIN:VEVENT\nSUMMARY:x\nDTSTART:20261101T100000\nRRULE:FREQ=DAILY;COUNT=3\nEND:VEVENT"
        val t = IcsParser.parse(ics, zone = zone).single()
        assertEquals(d("2026-11-03"), t.recurUntilEpochDay)
    }

    @Test fun skipsEventsWithoutStart() {
        assertEquals(0, IcsParser.parse("BEGIN:VEVENT\nSUMMARY:x\nEND:VEVENT").size)
    }
}

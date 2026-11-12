package ro.tnote.app

import org.junit.Assert.assertEquals
import org.junit.Test
import ro.tnote.app.domain.blocks.Fmt
import ro.tnote.app.domain.blocks.Span
import ro.tnote.app.domain.blocks.Spans

class SpansTest {
    @Test fun insertInheritsStyle() {
        val r = Spans.applyEdit("abc", "abXc", listOf(Span(0, 3, Fmt.BOLD)))
        assertEquals(listOf(Span(0, 4, Fmt.BOLD)), r)
    }

    @Test fun deleteShrinks() {
        val r = Spans.applyEdit("abcd", "ad", listOf(Span(1, 3, Fmt.BOLD)))
        assertEquals(emptyList<Span>(), r)
    }

    @Test fun toggleOnAndOff() {
        val on = Spans.toggleFlag(5, emptyList(), 1, 3, Fmt.ITALIC)
        assertEquals(listOf(Span(1, 3, Fmt.ITALIC)), on)
        assertEquals(emptyList<Span>(), Spans.toggleFlag(5, on, 1, 3, Fmt.ITALIC))
    }

    @Test fun splitKeepsSpans() {
        val parts = Spans.splitLines("ab\ncd", listOf(Span(0, 5, Fmt.BOLD)))
        assertEquals("ab", parts[0].first)
        assertEquals(listOf(Span(0, 2, Fmt.BOLD)), parts[0].second)
        assertEquals(listOf(Span(0, 2, Fmt.BOLD)), parts[1].second)
    }
}

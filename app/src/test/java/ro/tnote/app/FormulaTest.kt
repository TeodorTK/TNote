package ro.tnote.app

import org.junit.Assert.assertEquals
import org.junit.Test
import ro.tnote.app.domain.formula.SheetEvaluator

class FormulaTest {
    private fun ev(vararg rows: List<String>) = SheetEvaluator(rows.toList())

    @Test fun arithmetic() {
        val e = ev(listOf("=1+2*3", "=(1+2)*3", "=2^3", "=-4+10", "=10/4"))
        assertEquals("7", e.display(0, 0))
        assertEquals("9", e.display(0, 1))
        assertEquals("8", e.display(0, 2))
        assertEquals("6", e.display(0, 3))
        assertEquals("2.5", e.display(0, 4))
    }

    @Test fun refsAndFunctions() {
        val e = ev(listOf("1", "=A1+2"), listOf("4", "=SUM(A1:A2)"), listOf("", "=AVG(A1:A2)"), listOf("", "=MAX(A1,A2,9)"), listOf("", "=MIN(A1:B1)"))
        assertEquals("3", e.display(0, 1))
        assertEquals("5", e.display(1, 1))
        assertEquals("2.5", e.display(2, 1))
        assertEquals("9", e.display(3, 1))
        assertEquals("1", e.display(4, 1))
    }

    @Test fun errors() {
        val e = ev(listOf("=1/0", "=A2", "=B2", "=FOO(1)", "=1+"), listOf("=B1", "=A2"))
        assertEquals("#DIV/0", e.display(0, 0))
        assertEquals("#CYCLE", e.display(1, 0))
        assertEquals("#NAME", e.display(0, 3))
        assertEquals("#ERR", e.display(0, 4))
    }

    @Test fun textPassesThrough() {
        assertEquals("salut", ev(listOf("salut")).display(0, 0))
        assertEquals("A", SheetEvaluator.columnLabel(0))
        assertEquals("AA", SheetEvaluator.columnLabel(26))
    }
}

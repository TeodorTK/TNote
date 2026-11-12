package ro.tnote.app.domain.blocks

data class CharStyle(val flags: Int = 0, val color: Int = 0, val bg: Int = 0)

/** Operatii pure pe span-uri (testabile fara Android). */
object Spans {
    private val NONE = CharStyle()

    fun expand(len: Int, spans: List<Span>): Array<CharStyle> {
        val a = Array(len) { NONE }
        for (s in spans) {
            for (i in s.start.coerceAtLeast(0) until s.end.coerceAtMost(len)) {
                val c = a[i]
                a[i] = CharStyle(
                    c.flags or s.flags,
                    if (s.color != 0) s.color else c.color,
                    if (s.bg != 0) s.bg else c.bg,
                )
            }
        }
        return a
    }

    fun compress(a: List<CharStyle>): List<Span> {
        val out = ArrayList<Span>()
        var i = 0
        while (i < a.size) {
            val st = a[i]
            var j = i + 1
            while (j < a.size && a[j] == st) j++
            if (st != NONE) out += Span(i, j, st.flags, st.color, st.bg)
            i = j
        }
        return out
    }

    /** Recalculeaza span-urile dupa o editare (diff prefix/sufix). Textul inserat mosteneste stilul caracterului dinainte. */
    fun applyEdit(old: String, new: String, spans: List<Span>): List<Span> {
        if (old == new) return spans
        val minLen = minOf(old.length, new.length)
        var p = 0
        while (p < minLen && old[p] == new[p]) p++
        var s = 0
        while (s < minLen - p && old[old.length - 1 - s] == new[new.length - 1 - s]) s++
        val oldStyles = expand(old.length, spans)
        val inherit = if (p > 0) oldStyles[p - 1] else NONE
        val res = ArrayList<CharStyle>(new.length)
        for (i in 0 until p) res += oldStyles[i]
        repeat(new.length - p - s) { res += inherit }
        for (i in old.length - s until old.length) res += oldStyles[i]
        return compress(res)
    }

    private fun transform(len: Int, spans: List<Span>, start: Int, end: Int, f: (CharStyle) -> CharStyle): List<Span> {
        val a = expand(len, spans)
        for (i in start.coerceAtLeast(0) until end.coerceAtMost(len)) a[i] = f(a[i])
        return compress(a.asList())
    }

    fun toggleFlag(len: Int, spans: List<Span>, start: Int, end: Int, flag: Int): List<Span> {
        val a = expand(len, spans)
        val range = start.coerceAtLeast(0) until end.coerceAtMost(len)
        if (range.isEmpty()) return spans
        val allSet = range.all { a[it].flags and flag != 0 }
        return transform(len, spans, start, end) {
            it.copy(flags = if (allSet) it.flags and flag.inv() else it.flags or flag)
        }
    }

    fun setColor(len: Int, spans: List<Span>, start: Int, end: Int, color: Int) =
        transform(len, spans, start, end) { it.copy(color = color) }

    fun setBg(len: Int, spans: List<Span>, start: Int, end: Int, bg: Int) =
        transform(len, spans, start, end) { it.copy(bg = bg) }

    /** Imparte textul la '\n', pastrand span-urile fiecarei linii. */
    fun splitLines(text: String, spans: List<Span>): List<Pair<String, List<Span>>> {
        val styles = expand(text.length, spans)
        val out = ArrayList<Pair<String, List<Span>>>()
        var from = 0
        while (true) {
            val nl = text.indexOf('\n', from)
            val end = if (nl < 0) text.length else nl
            out += text.substring(from, end) to compress(styles.asList().subList(from, end))
            if (nl < 0) break
            from = nl + 1
        }
        return out
    }

    fun concat(aLen: Int, a: List<Span>, b: List<Span>): List<Span> =
        a + b.map { it.copy(start = it.start + aLen, end = it.end + aLen) }
}

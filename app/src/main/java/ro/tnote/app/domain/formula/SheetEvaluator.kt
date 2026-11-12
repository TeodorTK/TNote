package ro.tnote.app.domain.formula

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Evalueaza celule de tip foaie de calcul. O celula care incepe cu '=' e formula:
 * numere, + - * / ^, paranteze, referinte A1, SUM/AVG/MIN/MAX/COUNT cu argumente sau intervale (A1:B3).
 */
class SheetEvaluator(private val cells: List<List<String>>) {
    private class FormulaError(val code: String) : Exception(code, null, false, false)

    private val cache = HashMap<Int, Double>()

    fun display(r: Int, c: Int): String {
        val raw = raw(r, c)
        if (!raw.startsWith("=")) return raw
        return try {
            format(value(r, c, emptySet()))
        } catch (e: FormulaError) {
            e.code
        } catch (e: StackOverflowError) {
            "#ERR"
        }
    }

    private fun raw(r: Int, c: Int) = cells.getOrNull(r)?.getOrNull(c) ?: ""

    private fun key(r: Int, c: Int) = r * 1000 + c

    private fun value(r: Int, c: Int, stack: Set<Int>): Double = numeric(r, c, stack) ?: 0.0

    private fun numeric(r: Int, c: Int, stack: Set<Int>): Double? {
        if (r !in 0..999 || c !in 0..999) throw FormulaError("#REF")
        val k = key(r, c)
        val text = raw(r, c).trim()
        if (!text.startsWith("=")) return text.replace(',', '.').toDoubleOrNull()
        if (k in stack) throw FormulaError("#CYCLE")
        cache[k]?.let { return it }
        val v = Parser(text.substring(1), stack + k).parseAll()
        cache[k] = v
        return v
    }

    private inner class Parser(private val s: String, private val stack: Set<Int>) {
        private var pos = 0

        fun parseAll(): Double {
            val v = expr()
            skip()
            if (pos != s.length) throw FormulaError("#ERR")
            if (v.isNaN() || v.isInfinite()) throw FormulaError("#NUM")
            return v
        }

        private fun skip() { while (pos < s.length && s[pos].isWhitespace()) pos++ }
        private fun peek(): Char { skip(); return if (pos < s.length) s[pos] else '\u0000' }

        private fun expr(): Double {
            var v = term()
            while (true) {
                when (peek()) {
                    '+' -> { pos++; v += term() }
                    '-' -> { pos++; v -= term() }
                    else -> return v
                }
            }
        }

        private fun term(): Double {
            var v = factor()
            while (true) {
                when (peek()) {
                    '*' -> { pos++; v *= factor() }
                    '/' -> {
                        pos++
                        val d = factor()
                        if (d == 0.0) throw FormulaError("#DIV/0")
                        v /= d
                    }
                    else -> return v
                }
            }
        }

        private fun factor(): Double {
            if (peek() == '-') { pos++; return -factor() }
            if (peek() == '+') { pos++; return factor() }
            val base = atom()
            if (peek() == '^') { pos++; return Math.pow(base, factor()) }
            return base
        }

        private fun atom(): Double {
            val ch = peek()
            when {
                ch == '(' -> {
                    pos++
                    val v = expr()
                    if (peek() != ')') throw FormulaError("#ERR")
                    pos++
                    return v
                }
                ch.isDigit() || ch == '.' -> return number()
                ch.isLetter() -> {
                    val start = pos
                    while (pos < s.length && s[pos].isLetter()) pos++
                    val letters = s.substring(start, pos)
                    if (peek() == '(') {
                        pos++
                        val args = args()
                        return function(letters.uppercase(), args)
                    }
                    pos = start
                    val ref = ref()
                    return numeric(ref.first, ref.second, stack) ?: 0.0
                }
                else -> throw FormulaError("#ERR")
            }
        }

        private fun number(): Double {
            val start = pos
            while (pos < s.length && (s[pos].isDigit() || s[pos] == '.')) pos++
            return s.substring(start, pos).toDoubleOrNull() ?: throw FormulaError("#ERR")
        }

        private fun ref(): Pair<Int, Int> {
            skip()
            val ls = pos
            while (pos < s.length && s[pos].isLetter()) pos++
            val ds = pos
            while (pos < s.length && s[pos].isDigit()) pos++
            if (ls == ds || ds == pos) throw FormulaError("#ERR")
            var col = 0
            for (ch in s.substring(ls, ds).uppercase()) col = col * 26 + (ch - 'A' + 1)
            val row = s.substring(ds, pos).toIntOrNull() ?: throw FormulaError("#ERR")
            if (row < 1) throw FormulaError("#REF")
            return (row - 1) to (col - 1)
        }

        /** Argumente: expresii sau intervale. Returneaza valorile numerice. */
        private fun args(): List<Double> {
            val out = ArrayList<Double>()
            if (peek() == ')') { pos++; return out }
            while (true) {
                val save = pos
                var handled = false
                if (peek().isLetter()) {
                    val start = pos
                    while (pos < s.length && s[pos].isLetter()) pos++
                    val isCall = pos < s.length && s[pos] == '('
                    pos = start
                    if (!isCall) {
                        val a = ref()
                        if (peek() == ':') {
                            pos++
                            val b = ref()
                            for (r in minOf(a.first, b.first)..maxOf(a.first, b.first))
                                for (c in minOf(a.second, b.second)..maxOf(a.second, b.second))
                                    numeric(r, c, stack)?.let { out += it }
                            handled = true
                        } else {
                            pos = save
                        }
                    }
                }
                if (!handled) out += expr()
                when (peek()) {
                    ',', ';' -> pos++
                    ')' -> { pos++; return out }
                    else -> throw FormulaError("#ERR")
                }
            }
        }

        private fun function(name: String, a: List<Double>): Double = when (name) {
            "SUM" -> a.sum()
            "AVG", "AVERAGE" -> if (a.isEmpty()) throw FormulaError("#DIV/0") else a.sum() / a.size
            "MIN" -> a.minOrNull() ?: 0.0
            "MAX" -> a.maxOrNull() ?: 0.0
            "COUNT" -> a.size.toDouble()
            else -> throw FormulaError("#NAME")
        }
    }

    companion object {
        fun format(v: Double): String {
            if (v == Math.floor(v) && Math.abs(v) < 1e15) return v.toLong().toString()
            return BigDecimal(v).setScale(6, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
        }

        fun columnLabel(index: Int): String {
            var n = index + 1
            val sb = StringBuilder()
            while (n > 0) {
                val rem = (n - 1) % 26
                sb.insert(0, 'A' + rem)
                n = (n - 1) / 26
            }
            return sb.toString()
        }
    }
}

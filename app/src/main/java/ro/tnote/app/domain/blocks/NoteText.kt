package ro.tnote.app.domain.blocks

import ro.tnote.app.domain.formula.SheetEvaluator
import java.text.Normalizer

object NoteText {
    private val DIACRITICS = Regex("\\p{Mn}+")

    fun strip(s: String): String = Normalizer.normalize(s, Normalizer.Form.NFD).replace(DIACRITICS, "").lowercase()

    /** Text pentru cautare: original + varianta fara diacritice (FTS gaseste "sedinta" pentru "ședință"). */
    fun searchText(title: String, blocks: List<Block>): String {
        val sb = StringBuilder(title).append('\n')
        for (b in blocks) {
            when (b.type) {
                BlockType.TABLE -> b.cells.forEach { row -> row.forEach { sb.append(it).append(' ') } }
                BlockType.FILE, BlockType.IMAGE -> sb.append(b.name)
                else -> sb.append(b.text)
            }
            sb.append('\n')
        }
        val original = sb.toString()
        val stripped = strip(original)
        return if (stripped == original.lowercase()) original else original + "\n" + stripped
    }

    fun preview(blocks: List<Block>, max: Int = 220): String {
        val sb = StringBuilder()
        for (b in blocks) {
            val line = when (b.type) {
                BlockType.TABLE -> "▦ ${b.cells.firstOrNull()?.joinToString(" | ").orEmpty()}"
                BlockType.IMAGE -> "🖼"
                BlockType.FILE -> "📎 ${b.name}"
                BlockType.BULLET -> "• ${b.text}"
                BlockType.CHECK -> (if (b.checked) "☑ " else "☐ ") + b.text
                else -> b.text
            }
            if (line.isBlank()) continue
            if (sb.isNotEmpty()) sb.append('\n')
            sb.append(line)
            if (sb.length >= max) break
        }
        return sb.take(max).toString()
    }

    fun isEmpty(title: String, blocks: List<Block>) =
        title.isBlank() && blocks.all { it.type.isText && it.text.isBlank() }

    fun toPlain(title: String, blocks: List<Block>): String {
        val nums = blocks.numbering()
        val sb = StringBuilder()
        if (title.isNotBlank()) sb.append(title).append("\n\n")
        blocks.forEachIndexed { i, b ->
            val pad = "  ".repeat(b.indent)
            when (b.type) {
                BlockType.BULLET -> sb.append(pad).append("• ").append(b.text)
                BlockType.NUMBERED -> sb.append(pad).append(nums[i]).append(". ").append(b.text)
                BlockType.CHECK -> sb.append(pad).append(if (b.checked) "[x] " else "[ ] ").append(b.text)
                BlockType.IMAGE -> sb.append("[imagine]")
                BlockType.FILE -> sb.append("[fisier: ").append(b.name).append(']')
                BlockType.DIVIDER -> sb.append("---")
                BlockType.TABLE -> {
                    val ev = SheetEvaluator(b.cells)
                    b.cells.forEachIndexed { r, row ->
                        if (r > 0) sb.append('\n')
                        sb.append(row.indices.joinToString("\t") { c -> ev.display(r, c) })
                    }
                }
                else -> sb.append(pad).append(b.text)
            }
            sb.append('\n')
        }
        return sb.toString().trimEnd()
    }

    private fun mdInline(b: Block): String {
        if (b.text.isEmpty()) return ""
        val st = Spans.expand(b.text.length, b.spans)
        val sb = StringBuilder()
        var i = 0
        while (i < b.text.length) {
            var j = i + 1
            while (j < b.text.length && st[j].flags == st[i].flags) j++
            val seg = b.text.substring(i, j)
            val f = st[i].flags
            var out = seg
            if (seg.isNotBlank()) {
                if (f and Fmt.STRIKE != 0) out = "~~$out~~"
                if (f and Fmt.ITALIC != 0) out = "*$out*"
                if (f and Fmt.BOLD != 0) out = "**$out**"
                if (f and Fmt.UNDERLINE != 0) out = "<u>$out</u>"
            }
            sb.append(out)
            i = j
        }
        return sb.toString()
    }

    fun toMarkdown(title: String, blocks: List<Block>, attachmentPrefix: String? = null): String {
        val nums = blocks.numbering()
        val sb = StringBuilder()
        if (title.isNotBlank()) sb.append("# ").append(title).append("\n\n")
        blocks.forEachIndexed { i, b ->
            val pad = "  ".repeat(b.indent)
            when (b.type) {
                BlockType.H1 -> sb.append("## ").append(mdInline(b))
                BlockType.H2 -> sb.append("### ").append(mdInline(b))
                BlockType.H3 -> sb.append("#### ").append(mdInline(b))
                BlockType.BULLET -> sb.append(pad).append("- ").append(mdInline(b))
                BlockType.NUMBERED -> sb.append(pad).append(nums[i]).append(". ").append(mdInline(b))
                BlockType.CHECK -> sb.append(pad).append(if (b.checked) "- [x] " else "- [ ] ").append(mdInline(b))
                BlockType.IMAGE -> sb.append(if (attachmentPrefix != null) "![${b.name}]($attachmentPrefix/${b.uri})" else "*(imagine)*")
                BlockType.FILE -> sb.append(if (attachmentPrefix != null) "[${b.name}]($attachmentPrefix/${b.uri})" else "*(fisier: ${b.name})*")
                BlockType.DIVIDER -> sb.append("---")
                BlockType.TABLE -> {
                    val ev = SheetEvaluator(b.cells)
                    val cols = b.cells.maxOfOrNull { it.size } ?: 0
                    b.cells.forEachIndexed { r, _ ->
                        sb.append("| ").append((0 until cols).joinToString(" | ") { c -> ev.display(r, c).replace("|", "\\|") }).append(" |\n")
                        if (r == 0) sb.append("|").append(" --- |".repeat(cols)).append('\n')
                    }
                }
                else -> sb.append(mdInline(b))
            }
            sb.append("\n\n")
        }
        return sb.toString().trim() + "\n"
    }
}

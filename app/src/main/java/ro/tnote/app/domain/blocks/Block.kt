package ro.tnote.app.domain.blocks

import java.util.UUID

enum class BlockType {
    PARAGRAPH, H1, H2, H3, BULLET, NUMBERED, CHECK, IMAGE, FILE, DIVIDER, TABLE;

    val isText get() = this == PARAGRAPH || this == H1 || this == H2 || this == H3 ||
        this == BULLET || this == NUMBERED || this == CHECK
    val isList get() = this == BULLET || this == NUMBERED || this == CHECK
}

object Fmt {
    const val BOLD = 1
    const val ITALIC = 2
    const val UNDERLINE = 4
    const val STRIKE = 8
}

/** Format inline pe [start,end). color/bg = ARGB, 0 = fara. */
data class Span(val start: Int, val end: Int, val flags: Int = 0, val color: Int = 0, val bg: Int = 0)

data class Block(
    val id: String = UUID.randomUUID().toString(),
    val type: BlockType = BlockType.PARAGRAPH,
    val text: String = "",
    val spans: List<Span> = emptyList(),
    val indent: Int = 0,
    val checked: Boolean = false,
    /** Numele fisierului atasat in filesDir/attachments (IMAGE/FILE). */
    val uri: String = "",
    val name: String = "",
    val mime: String = "",
    val cells: List<List<String>> = emptyList(),
) {
    companion object {
        fun table(rows: Int = 3, cols: Int = 3) =
            Block(type = BlockType.TABLE, cells = List(rows) { List(cols) { "" } })
    }
}

fun List<Block>.numbering(): IntArray {
    val out = IntArray(size)
    val counters = IntArray(8)
    forEachIndexed { i, b ->
        if (b.type == BlockType.NUMBERED) {
            counters[b.indent]++
            for (k in b.indent + 1 until counters.size) counters[k] = 0
            out[i] = counters[b.indent]
        } else {
            // orice alt bloc intrerupe numerotarea la nivelul lui si mai adanc
            val from = if (b.type.isText && b.indent > 0 && b.type != BlockType.NUMBERED) b.indent + 1 else 0
            for (k in from until counters.size) counters[k] = 0
        }
    }
    return out
}

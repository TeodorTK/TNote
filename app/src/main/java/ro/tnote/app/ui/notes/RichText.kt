package ro.tnote.app.ui.notes

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import ro.tnote.app.domain.blocks.Fmt
import ro.tnote.app.domain.blocks.Span

val EditorPalette = listOf(
    0xFFFF8A80.toInt(), 0xFFFFB74D.toInt(), 0xFFFFF176.toInt(), 0xFF81C784.toInt(),
    0xFF4FD1C5.toInt(), 0xFF64B5F6.toInt(), 0xFFB39DDB.toInt(), 0xFFF48FB1.toInt(), 0xFFFFFFFF.toInt(),
)

class SpanTransformation(private val spans: List<Span>, private val whole: SpanStyle?) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val len = text.length
        val b = AnnotatedString.Builder(text)
        whole?.let { if (len > 0) b.addStyle(it, 0, len) }
        for (s in spans) {
            val st = s.start.coerceIn(0, len)
            val en = s.end.coerceIn(0, len)
            if (en <= st) continue
            val deco = buildList {
                if (s.flags and Fmt.UNDERLINE != 0) add(TextDecoration.Underline)
                if (s.flags and Fmt.STRIKE != 0) add(TextDecoration.LineThrough)
            }
            b.addStyle(
                SpanStyle(
                    fontWeight = if (s.flags and Fmt.BOLD != 0) FontWeight.Bold else null,
                    fontStyle = if (s.flags and Fmt.ITALIC != 0) FontStyle.Italic else null,
                    textDecoration = if (deco.isEmpty()) null else TextDecoration.combine(deco),
                    color = if (s.color != 0) Color(s.color) else Color.Unspecified,
                    background = if (s.bg != 0) Color(s.bg).copy(alpha = 0.38f) else Color.Unspecified,
                ),
                st, en,
            )
        }
        return TransformedText(b.toAnnotatedString(), OffsetMapping.Identity)
    }
}

package ro.tnote.app.data.backup

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import ro.tnote.app.domain.blocks.Block
import ro.tnote.app.domain.blocks.BlockType
import ro.tnote.app.domain.blocks.numbering
import ro.tnote.app.domain.formula.SheetEvaluator
import java.io.File
import java.io.OutputStream

/** PDF A4 simplu: titlu, text, liste, tabele (ca text) si imagini. Formatarea inline nu este pastrata. */
object PdfExporter {
    private const val W = 595
    private const val H = 842
    private const val M = 40

    fun write(title: String, blocks: List<Block>, attachmentsDir: File, out: OutputStream) {
        val doc = PdfDocument()
        var pageNo = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, pageNo).create())
        var y = M.toFloat()

        fun newPage() {
            doc.finishPage(page)
            pageNo++
            page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, pageNo).create())
            y = M.toFloat()
        }

        fun text(t: String, size: Float, bold: Boolean, indent: Int) {
            if (t.isEmpty()) { y += size; return }
            val paint = TextPaint().apply {
                textSize = size; color = Color.BLACK; isAntiAlias = true
                typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            }
            val width = W - 2 * M - indent
            val layout = StaticLayout.Builder.obtain(t, 0, t.length, paint, width)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL).build()
            var line = 0
            while (line < layout.lineCount) {
                val avail = H - M - y
                var end = line
                while (end < layout.lineCount && layout.getLineBottom(end) - layout.getLineTop(line) <= avail) end++
                if (end == line) { newPage(); continue }
                val top = layout.getLineTop(line).toFloat()
                val bottom = layout.getLineBottom(end - 1).toFloat()
                val c: Canvas = page.canvas
                c.save()
                c.translate((M + indent).toFloat(), y - top)
                c.clipRect(0f, top, width.toFloat(), bottom)
                layout.draw(c)
                c.restore()
                y += bottom - top
                line = end
                if (line < layout.lineCount) newPage()
            }
            y += size * 0.45f
        }

        fun image(f: File) {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.path, bounds)
            if (bounds.outWidth <= 0) return
            val target = W - 2 * M
            val sample = (bounds.outWidth / (target * 2)).coerceAtLeast(1)
            val bmp: Bitmap = BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return
            var w = target.toFloat()
            var h = bmp.height * w / bmp.width
            val maxH = (H - 2 * M).toFloat()
            if (h > maxH) { w = w * maxH / h; h = maxH }
            if (y + h > H - M) newPage()
            page.canvas.drawBitmap(bmp, null, android.graphics.RectF(M.toFloat(), y, M + w, y + h), null)
            y += h + 8
            bmp.recycle()
        }

        if (title.isNotBlank()) text(title, 24f, true, 0)
        val nums = blocks.numbering()
        blocks.forEachIndexed { i, b ->
            val ind = b.indent * 18
            when (b.type) {
                BlockType.H1 -> text(b.text, 20f, true, ind)
                BlockType.H2 -> text(b.text, 17f, true, ind)
                BlockType.H3 -> text(b.text, 14.5f, true, ind)
                BlockType.BULLET -> text("•  " + b.text, 12f, false, ind)
                BlockType.NUMBERED -> text("${nums[i]}.  " + b.text, 12f, false, ind)
                BlockType.CHECK -> text((if (b.checked) "[x]  " else "[ ]  ") + b.text, 12f, false, ind)
                BlockType.IMAGE -> image(File(attachmentsDir, b.uri))
                BlockType.FILE -> text("📎 " + b.name, 12f, false, ind)
                BlockType.DIVIDER -> text("────────────────────────", 12f, false, 0)
                BlockType.TABLE -> {
                    val ev = SheetEvaluator(b.cells)
                    b.cells.forEachIndexed { r, row -> text(row.indices.joinToString("   |   ") { c -> ev.display(r, c) }, 11f, false, 0) }
                }
                else -> text(b.text, 12f, false, ind)
            }
        }
        doc.finishPage(page)
        doc.writeTo(out)
        doc.close()
    }
}

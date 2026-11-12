package ro.tnote.app.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.itemsIndexed
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import kotlinx.coroutines.flow.first
import ro.tnote.app.R
import ro.tnote.app.alarm.DeepLink
import ro.tnote.app.alarm.Notifications
import ro.tnote.app.domain.blocks.BlockCodec
import ro.tnote.app.domain.blocks.BlockType
import ro.tnote.app.domain.blocks.numbering
import ro.tnote.app.domain.formula.SheetEvaluator

private data class Line(val text: String, val size: Int, val bold: Boolean, val dim: Boolean, val indent: Int)

class NoteWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val e = entry(context)
        val theme = WTheme.from(e.settings().settings.first())
        val prefs = widgetPrefs(context, id)
        val noteId = prefs[WKeys.NoteId]
        val note = noteId?.let { e.notes().get(it) }?.takeIf { it.deletedAt == null }
        val hidden = (prefs[WKeys.Hidden] ?: false) || note?.locked == true
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val pickIntent = Intent(context, NoteWidgetConfigActivity::class.java)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            .setData(android.net.Uri.parse("tnote://widget/note/$appWidgetId"))

        val lines: List<Line> = if (note == null || hidden) emptyList() else {
            val blocks = BlockCodec.decode(note.blocksJson)
            val nums = blocks.numbering()
            blocks.flatMapIndexed { i, b ->
                val t = b.text
                when (b.type) {
                    BlockType.H1 -> listOf(Line(t, 18, true, false, 0))
                    BlockType.H2 -> listOf(Line(t, 16, true, false, 0))
                    BlockType.H3 -> listOf(Line(t, 15, true, false, 0))
                    BlockType.BULLET -> listOf(Line("•  $t", 14, false, false, b.indent))
                    BlockType.NUMBERED -> listOf(Line("${nums[i]}.  $t", 14, false, false, b.indent))
                    BlockType.CHECK -> listOf(Line((if (b.checked) "☑  " else "☐  ") + t, 14, false, b.checked, b.indent))
                    BlockType.IMAGE -> listOf(Line("🖼  ${b.name}", 13, false, true, 0))
                    BlockType.FILE -> listOf(Line("📎  ${b.name}", 13, false, true, 0))
                    BlockType.DIVIDER -> listOf(Line("────────", 12, false, true, 0))
                    BlockType.TABLE -> {
                        val ev = SheetEvaluator(b.cells)
                        b.cells.mapIndexed { r, row -> Line(row.indices.joinToString("  |  ") { c -> ev.display(r, c) }, 13, false, false, 0) }
                    }
                    else -> listOf(Line(t, 14, false, false, b.indent))
                }
            }.ifEmpty { listOf(Line("", 14, false, true, 0)) }
        }

        provideContent {
            Box(GlanceModifier.fillMaxSize().background(theme.bgP).cornerRadius(20.dp)) {
                Column(GlanceModifier.fillMaxSize()) {
                    when {
                        noteId == null || note == null -> {
                            Box(
                                GlanceModifier.fillMaxSize().clickable(actionStartActivity(pickIntent)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    context.getString(if (noteId == null) R.string.widget_pick_note else R.string.widget_note_missing),
                                    style = TextStyle(color = theme.mutedP, fontSize = 14.sp),
                                    modifier = GlanceModifier.padding(12.dp),
                                )
                            }
                        }
                        else -> {
                            val open = actionStartActivity(Notifications.deepLinkIntent(context, DeepLink.TYPE_NOTE, note.id))
                            WHeader(if (hidden) context.getString(R.string.tab_notes) else note.title.ifBlank { context.getString(R.string.empty_note) }, hidden, theme, open)
                            if (hidden) HiddenBlock(theme) else LazyColumn(GlanceModifier.fillMaxSize().padding(horizontal = 12.dp)) {
                                itemsIndexed(lines) { _, l ->
                                    Text(
                                        l.text,
                                        modifier = GlanceModifier.padding(start = (l.indent * 14).dp, bottom = 3.dp).clickable(open),
                                        style = TextStyle(
                                            color = if (l.dim) theme.mutedP else theme.textP, fontSize = l.size.sp,
                                            fontWeight = if (l.bold) FontWeight.Bold else FontWeight.Normal,
                                            textDecoration = if (l.dim && l.text.startsWith("☑")) TextDecoration.LineThrough else null,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

class NoteWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NoteWidget()
}

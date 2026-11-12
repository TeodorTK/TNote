package ro.tnote.app.ui.notes

import android.content.Context
import ro.tnote.app.R
import ro.tnote.app.domain.blocks.Block
import ro.tnote.app.domain.blocks.BlockType
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

enum class NoteTemplate(val label: Int) {
    BLANK(R.string.tpl_blank), MEETING(R.string.tpl_meeting), SHOPPING(R.string.tpl_shopping), JOURNAL(R.string.tpl_journal),
}

object Templates {
    fun build(ctx: Context, t: NoteTemplate): Pair<String, List<Block>>? {
        fun h(r: Int) = Block(type = BlockType.H2, text = ctx.getString(r))
        fun bullet() = Block(type = BlockType.BULLET)
        fun check() = Block(type = BlockType.CHECK)
        return when (t) {
            NoteTemplate.BLANK -> null
            NoteTemplate.MEETING -> ctx.getString(R.string.tpl_meeting) + " – " + LocalDate.now().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)) to listOf(
                h(R.string.tpl_participants), bullet(), h(R.string.tpl_agenda), Block(type = BlockType.NUMBERED),
                h(R.string.tpl_notes), Block(), h(R.string.tpl_actions), check(),
            )
            NoteTemplate.SHOPPING -> ctx.getString(R.string.tpl_shopping) to listOf(check(), check(), check())
            NoteTemplate.JOURNAL -> LocalDate.now().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)) to listOf(
                h(R.string.tpl_feel), Block(), h(R.string.tpl_highlights), bullet(), h(R.string.tpl_grateful), bullet(),
            )
        }
    }
}

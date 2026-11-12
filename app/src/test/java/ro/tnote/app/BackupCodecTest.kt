package ro.tnote.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import ro.tnote.app.data.backup.BackupCodec
import ro.tnote.app.data.backup.BackupData
import ro.tnote.app.data.db.CalendarTaskEntity
import ro.tnote.app.data.db.CategoryEntity
import ro.tnote.app.data.db.NoteEntity
import ro.tnote.app.data.db.TaskOccurrenceEntity
import ro.tnote.app.data.db.TodoItemEntity
import ro.tnote.app.data.db.TodoListEntity
import ro.tnote.app.domain.blocks.Block
import ro.tnote.app.domain.blocks.BlockCodec
import ro.tnote.app.domain.blocks.BlockType
import ro.tnote.app.domain.blocks.Fmt
import ro.tnote.app.domain.blocks.Span

class BackupCodecTest {
    @Test fun roundTripEverything() {
        val data = BackupData(
            categories = listOf(CategoryEntity(3, "Muncă", 0xFF112233.toInt(), 2)),
            notes = listOf(
                NoteEntity(7, "Titlu ș", "[{\"t\":\"PARAGRAPH\"}]", "plain", "prev", 3, true, 5, -2, false, false, 10, 20, null, 99),
                NoteEntity(8, "", "[]", "", "", null, false, 0, 0, true, false, 11, 21, 55, null),
            ),
            todoLists = listOf(TodoListEntity(1, "Cumpărături", 4, 1, 2, null, 77, true, 7, 30, 5, 123, "content://r", 2, 60, false)),
            todoItems = listOf(TodoItemEntity(1, 1, null, "lapte", true, 1), TodoItemEntity(2, 1, 1, "bio", false, 2)),
            tasks = listOf(
                CalendarTaskEntity(
                    4, "Sală", "desc", 20000, false, 600, 660, 3, false, true, 480, true, 1440, 2, 1, 5, 20100, 1, 2,
                ),
            ),
            occurrences = listOf(TaskOccurrenceEntity(4, 20007, done = true, skipped = false)),
            settings = mapOf("theme" to "AMOLED"),
        )
        assertEquals(data, BackupCodec.decode(BackupCodec.encode(data)))
    }

    @Test fun rejectsUnknownFormat() {
        assertThrows(IllegalArgumentException::class.java) { BackupCodec.decode("{\"format\":99}") }
    }

    @Test fun blockCodecRoundTrip() {
        val blocks = listOf(
            Block(id = "a", type = BlockType.H1, text = "Salut", spans = listOf(Span(0, 3, Fmt.BOLD, 5, 6))),
            Block(id = "b", type = BlockType.TABLE, cells = listOf(listOf("1", "=A1+1"))),
            Block(id = "c", type = BlockType.CHECK, text = "x", checked = true, indent = 2),
        )
        assertEquals(blocks, BlockCodec.decode(BlockCodec.encode(blocks)))
    }
}

package ro.tnote.app.data.backup

import ro.tnote.app.data.db.CalendarTaskEntity
import ro.tnote.app.data.db.CategoryEntity
import ro.tnote.app.data.db.NoteEntity
import ro.tnote.app.data.db.TaskOccurrenceEntity
import ro.tnote.app.data.db.TodoItemEntity
import ro.tnote.app.data.db.TodoListEntity

data class BackupData(
    val categories: List<CategoryEntity> = emptyList(),
    val notes: List<NoteEntity> = emptyList(),
    val todoLists: List<TodoListEntity> = emptyList(),
    val todoItems: List<TodoItemEntity> = emptyList(),
    val tasks: List<CalendarTaskEntity> = emptyList(),
    val occurrences: List<TaskOccurrenceEntity> = emptyList(),
    val settings: Map<String, String> = emptyMap(),
)

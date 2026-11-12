package ro.tnote.app.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        CategoryEntity::class, NoteEntity::class, NoteFts::class,
        TodoListEntity::class, TodoItemEntity::class,
        CalendarTaskEntity::class, TaskOccurrenceEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class TNoteDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun noteDao(): NoteDao
    abstract fun todoDao(): TodoDao
    abstract fun calendarDao(): CalendarDao
}

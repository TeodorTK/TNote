package ro.tnote.app.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Query("SELECT * FROM category ORDER BY sortOrder, id")
    fun observeAll(): Flow<List<CategoryEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(c: CategoryEntity): Long
    @Delete suspend fun delete(c: CategoryEntity)
}

@Dao
interface NoteDao {
    @Query("SELECT * FROM note WHERE deletedAt IS NULL AND archived = 0 ORDER BY pinned DESC, updatedAt DESC")
    fun observeActive(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM note WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC")
    fun observeTrash(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM note WHERE id = :id")
    suspend fun get(id: Long): NoteEntity?

    @Query("SELECT COUNT(*) FROM note WHERE pinned = 1 AND deletedAt IS NULL")
    suspend fun pinnedCount(): Int

    @Query("SELECT note.* FROM note JOIN note_fts ON note.rowid = note_fts.rowid WHERE note_fts MATCH :query AND note.deletedAt IS NULL")
    fun search(query: String): Flow<List<NoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(n: NoteEntity): Long
    @Update suspend fun update(n: NoteEntity)

    @Query("UPDATE note SET deletedAt = :now, pinned = 0, reminderAt = NULL WHERE id = :id")
    suspend fun moveToTrash(id: Long, now: Long)

    @Query("UPDATE note SET deletedAt = NULL WHERE id = :id")
    suspend fun restore(id: Long)

    @Query("DELETE FROM note WHERE id = :id")
    suspend fun deleteForever(id: Long)

    @Query("DELETE FROM note WHERE deletedAt IS NOT NULL AND deletedAt < :before")
    suspend fun purgeTrashBefore(before: Long): Int
}

@Dao
interface TodoDao {
    @Query("SELECT * FROM todo_list WHERE deletedAt IS NULL ORDER BY sortOrder, id")
    fun observeLists(): Flow<List<TodoListEntity>>

    @Query("SELECT * FROM todo_item WHERE listId = :listId ORDER BY done, sortOrder, id")
    fun observeItems(listId: Long): Flow<List<TodoItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertList(l: TodoListEntity): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertItem(i: TodoItemEntity): Long

    @Query("UPDATE todo_item SET done = :done WHERE id = :id")
    suspend fun setDone(id: Long, done: Boolean)

    @Query("DELETE FROM todo_item WHERE listId = :listId AND done = 1")
    suspend fun clearDone(listId: Long)

    @Query("UPDATE todo_list SET deletedAt = :now WHERE id = :id")
    suspend fun moveListToTrash(id: Long, now: Long)
}

@Dao
interface CalendarDao {
    @Query("SELECT * FROM calendar_task ORDER BY dateEpochDay, startMinute")
    fun observeAll(): Flow<List<CalendarTaskEntity>>

    @Query("SELECT * FROM calendar_task WHERE id = :id")
    suspend fun get(id: Long): CalendarTaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(t: CalendarTaskEntity): Long
    @Query("DELETE FROM calendar_task WHERE id = :id") suspend fun delete(id: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertOccurrence(o: TaskOccurrenceEntity)
    @Query("SELECT * FROM task_occurrence") fun observeOccurrences(): Flow<List<TaskOccurrenceEntity>>
}

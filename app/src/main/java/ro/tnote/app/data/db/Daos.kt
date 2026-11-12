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
    @Query("SELECT * FROM category ORDER BY id")
    suspend fun all(): List<CategoryEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(c: CategoryEntity): Long
    @Query("DELETE FROM category WHERE id = :id") suspend fun deleteById(id: Long)
}

data class NoteListItem(
    val id: Long,
    val title: String,
    val preview: String,
    val pinned: Boolean,
    val pinOrder: Int,
    val manualOrder: Int,
    val createdAt: Long,
    val updatedAt: Long,
    val categoryId: Long?,
    val reminderAt: Long?,
    val deletedAt: Long?,
    val locked: Boolean,
)

private const val LIST_COLS =
    "note.id, note.title, note.preview, note.pinned, note.pinOrder, note.manualOrder, note.createdAt, " +
        "note.updatedAt, note.categoryId, note.reminderAt, note.deletedAt, note.locked"

@Dao
interface NoteDao {
    @Query("SELECT $LIST_COLS FROM note WHERE deletedAt IS NULL AND archived = 0")
    fun observeActive(): Flow<List<NoteListItem>>

    @Query("SELECT $LIST_COLS FROM note WHERE deletedAt IS NULL AND archived = 1 ORDER BY updatedAt DESC")
    fun observeArchived(): Flow<List<NoteListItem>>

    @Query("UPDATE note SET archived = :v, pinned = 0 WHERE id = :id")
    suspend fun setArchived(id: Long, v: Boolean)

    @Query("SELECT locked FROM note WHERE id = :id")
    suspend fun isLocked(id: Long): Boolean?

    @Query("UPDATE note SET locked = :v, plainText = :plain, preview = :preview WHERE id = :id")
    suspend fun setLockedWithText(id: Long, v: Boolean, plain: String, preview: String)

    @Query("SELECT $LIST_COLS FROM note WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC")
    fun observeTrash(): Flow<List<NoteListItem>>

    @Query("SELECT $LIST_COLS FROM note JOIN note_fts ON note.rowid = note_fts.rowid WHERE note_fts MATCH :query AND note.deletedAt IS NULL AND note.archived = 0")
    fun search(query: String): Flow<List<NoteListItem>>

    @Query("SELECT * FROM note WHERE id = :id")
    suspend fun get(id: Long): NoteEntity?

    @Query("SELECT * FROM note ORDER BY id")
    suspend fun allNotes(): List<NoteEntity>

    @Query("SELECT COUNT(*) FROM note")
    suspend fun count(): Int

    @Query("SELECT COUNT(*) FROM note WHERE pinned = 1 AND deletedAt IS NULL")
    suspend fun pinnedCount(): Int

    @Query("SELECT COALESCE(MIN(manualOrder), 0) FROM note")
    suspend fun minManualOrder(): Int

    // NU folosim REPLACE: ar ocoli trigger-ele FTS.
    @Insert suspend fun insert(n: NoteEntity): Long
    @Update suspend fun update(n: NoteEntity)

    /** Actualizeaza doar continutul: NU atinge pinned/reminderAt (modificate din alte locuri). */
    @Query("UPDATE note SET title = :title, blocksJson = :json, plainText = :plain, preview = :preview, updatedAt = :now WHERE id = :id")
    suspend fun updateContent(id: Long, title: String, json: String, plain: String, preview: String, now: Long)

    @Query("UPDATE note SET categoryId = :cat WHERE id = :id")
    suspend fun setCategory(id: Long, cat: Long?)

    @Query("UPDATE note SET categoryId = NULL WHERE categoryId = :cat")
    suspend fun detachCategory(cat: Long)

    @Query("UPDATE note SET reminderAt = :at WHERE id = :id")
    suspend fun setReminder(id: Long, at: Long?)

    @Query("SELECT id, reminderAt FROM note WHERE deletedAt IS NULL AND reminderAt > :now")
    suspend fun futureReminders(now: Long): List<ReminderRow>

    @Query("UPDATE note SET pinned = :pinned, pinOrder = :order WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean, order: Int)

    @Query("UPDATE note SET manualOrder = :order WHERE id = :id")
    suspend fun setManualOrder(id: Long, order: Int)

    @Query("UPDATE note SET deletedAt = :now, pinned = 0, reminderAt = NULL WHERE id = :id")
    suspend fun moveToTrash(id: Long, now: Long)

    @Query("UPDATE note SET deletedAt = NULL WHERE id = :id")
    suspend fun restore(id: Long)

    @Query("SELECT blocksJson FROM note WHERE id = :id")
    suspend fun blocksOf(id: Long): String?

    @Query("SELECT blocksJson FROM note WHERE deletedAt IS NOT NULL")
    suspend fun trashedBlocks(): List<String>

    @Query("DELETE FROM note WHERE id = :id")
    suspend fun deleteForever(id: Long)

    @Query("DELETE FROM note WHERE deletedAt IS NOT NULL")
    suspend fun emptyTrash()

    @Query("SELECT id, blocksJson FROM note WHERE deletedAt IS NOT NULL AND deletedAt < :before")
    suspend fun expiredTrash(before: Long): List<ExpiredNote>

    @Query("DELETE FROM note WHERE deletedAt IS NOT NULL AND deletedAt < :before")
    suspend fun purgeTrashBefore(before: Long): Int
}

data class ExpiredNote(val id: Long, val blocksJson: String)

data class ReminderRow(val id: Long, val reminderAt: Long)

data class TodoListSummary(
    val id: Long,
    val name: String,
    val reminderAt: Long?,
    val alarmEnabled: Boolean,
    val alarmHour: Int,
    val alarmMinute: Int,
    val alarmDaysMask: Int,
    val total: Int,
    val doneCount: Int,
)

@Dao
interface TodoDao {
    @Query(
        "SELECT l.id, l.name, l.reminderAt, l.alarmEnabled, l.alarmHour, l.alarmMinute, l.alarmDaysMask, " +
            "(SELECT COUNT(*) FROM todo_item i WHERE i.listId = l.id) AS total, " +
            "(SELECT COUNT(*) FROM todo_item i WHERE i.listId = l.id AND i.done = 1) AS doneCount " +
            "FROM todo_list l WHERE l.deletedAt IS NULL ORDER BY l.sortOrder, l.id",
    )
    fun observeSummaries(): Flow<List<TodoListSummary>>

    @Query("SELECT * FROM todo_list WHERE id = :id")
    fun observeList(id: Long): Flow<TodoListEntity?>

    @Query("SELECT * FROM todo_list WHERE id = :id")
    suspend fun getList(id: Long): TodoListEntity?

    @Query("SELECT * FROM todo_list WHERE deletedAt IS NULL")
    suspend fun allLists(): List<TodoListEntity>

    @Query("SELECT * FROM todo_list ORDER BY id")
    suspend fun allListsRaw(): List<TodoListEntity>

    @Query("SELECT * FROM todo_item ORDER BY id")
    suspend fun allItems(): List<TodoItemEntity>

    @Query("SELECT COUNT(*) FROM todo_list")
    suspend fun count(): Int

    @Query("SELECT * FROM todo_item WHERE listId = :listId ORDER BY sortOrder, id")
    fun observeItems(listId: Long): Flow<List<TodoItemEntity>>

    @Query("SELECT * FROM todo_item WHERE listId = :listId ORDER BY sortOrder, id")
    suspend fun getItems(listId: Long): List<TodoItemEntity>

    @Insert suspend fun insertList(l: TodoListEntity): Long
    @Update suspend fun updateList(l: TodoListEntity)
    @Insert suspend fun insertItem(i: TodoItemEntity): Long

    @Query("UPDATE todo_list SET name = :name, updatedAt = :now WHERE id = :id")
    suspend fun rename(id: Long, name: String, now: Long)

    @Query("UPDATE todo_list SET reminderAt = :at WHERE id = :id")
    suspend fun setReminder(id: Long, at: Long?)

    @Query("UPDATE todo_list SET alarmEnabled = 0 WHERE id = :id")
    suspend fun disableAlarm(id: Long)

    @Query("UPDATE todo_item SET done = :done WHERE id = :id OR parentId = :id")
    suspend fun setDoneWithChildren(id: Long, done: Boolean)

    @Query("UPDATE todo_item SET text = :text WHERE id = :id")
    suspend fun setText(id: Long, text: String)

    @Query("UPDATE todo_item SET sortOrder = :order WHERE id = :id")
    suspend fun setItemOrder(id: Long, order: Int)

    @Query("UPDATE todo_item SET parentId = :parentId, sortOrder = :order WHERE id = :id")
    suspend fun setParent(id: Long, parentId: Long?, order: Int)

    @Query("SELECT COALESCE(MAX(sortOrder), 0) FROM todo_item WHERE listId = :listId")
    suspend fun maxItemOrder(listId: Long): Int

    @Query("DELETE FROM todo_item WHERE id = :id OR parentId = :id")
    suspend fun deleteItem(id: Long)

    @Query("DELETE FROM todo_item WHERE listId = :listId AND (done = 1 OR parentId IN (SELECT id FROM todo_item WHERE listId = :listId AND done = 1))")
    suspend fun clearDone(listId: Long)

    @Query("DELETE FROM todo_item WHERE listId = :listId")
    suspend fun deleteItemsOfList(listId: Long)

    @Query("DELETE FROM todo_list WHERE id = :id")
    suspend fun deleteList(id: Long)

    @Query("UPDATE todo_item SET done = :done WHERE listId = :listId")
    suspend fun setAllDone(listId: Long, done: Boolean)
}

@Dao
interface CalendarDao {
    @Query("SELECT * FROM calendar_task")
    fun observeAll(): Flow<List<CalendarTaskEntity>>

    @Query("SELECT * FROM calendar_task")
    suspend fun allTasks(): List<CalendarTaskEntity>

    @Query("SELECT * FROM calendar_task WHERE id = :id")
    suspend fun get(id: Long): CalendarTaskEntity?

    @Insert suspend fun insert(t: CalendarTaskEntity): Long
    @Update suspend fun update(t: CalendarTaskEntity)

    @Query("UPDATE calendar_task SET categoryId = NULL WHERE categoryId = :cat") suspend fun detachCategory(cat: Long)
    @Query("DELETE FROM calendar_task WHERE id = :id") suspend fun delete(id: Long)
    @Query("DELETE FROM task_occurrence WHERE taskId = :id") suspend fun deleteOccurrences(id: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertOccurrence(o: TaskOccurrenceEntity)
    @Query("SELECT * FROM task_occurrence") suspend fun allOccurrences(): List<TaskOccurrenceEntity>
    @Query("SELECT COUNT(*) FROM calendar_task") suspend fun count(): Int
    @Query("SELECT * FROM task_occurrence") fun observeOccurrences(): Flow<List<TaskOccurrenceEntity>>
    @Query("SELECT * FROM task_occurrence WHERE taskId = :id") suspend fun occurrencesOf(id: Long): List<TaskOccurrenceEntity>
}

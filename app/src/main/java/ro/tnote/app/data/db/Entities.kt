package ro.tnote.app.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.FtsOptions
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "category")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorArgb: Int,
    val sortOrder: Int = 0,
)

/** Continutul notitei = lista de blocuri serializata JSON (blocksJson); plainText e pentru cautare. */
@Entity(tableName = "note", indices = [Index("deletedAt"), Index("pinned"), Index("categoryId")])
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String = "",
    val blocksJson: String = "[]",
    val plainText: String = "",
    val preview: String = "",
    val categoryId: Long? = null,
    val pinned: Boolean = false,
    val pinOrder: Int = 0,
    val manualOrder: Int = 0,
    val archived: Boolean = false,
    val locked: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val reminderAt: Long? = null,
)

@Fts4(contentEntity = NoteEntity::class, tokenizer = FtsOptions.TOKENIZER_UNICODE61)
@Entity(tableName = "note_fts")
data class NoteFts(
    val title: String,
    @ColumnInfo(name = "plainText") val plainText: String,
)

@Entity(tableName = "todo_list", indices = [Index("deletedAt")])
data class TodoListEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val sortOrder: Int = 0,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val reminderAt: Long? = null,
    // Alarma
    val alarmEnabled: Boolean = false,
    val alarmHour: Int = 8,
    val alarmMinute: Int = 0,
    val alarmDaysMask: Int = 0,          // bit0=Luni..bit6=Duminica; 0 = o singura data
    val alarmDateEpochDay: Long? = null, // folosit cand daysMask == 0
    val ringtoneUri: String? = null,
    val vibrationPattern: Int = 0,
    val volumePercent: Int = 80,
    val gradualVolume: Boolean = true,
)

@Entity(tableName = "todo_item", indices = [Index("listId")])
data class TodoItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val listId: Long,
    val parentId: Long? = null,
    val text: String,
    val done: Boolean = false,
    val sortOrder: Int = 0,
)

/** recurType: 0 niciuna, 1 zilnic, 2 saptamanal, 3 lunar, 4 anual, 5 la fiecare N zile. */
@Entity(tableName = "calendar_task", indices = [Index("dateEpochDay"), Index("categoryId")])
data class CalendarTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val dateEpochDay: Long,
    val allDay: Boolean = false,
    val startMinute: Int? = null,
    val endMinute: Int? = null,
    val categoryId: Long? = null,
    val done: Boolean = false,
    val notifyEnabled: Boolean = true,
    val notifyAtMinuteOfDay: Int? = null, // null = la ora taskului
    val alarmEnabled: Boolean = false,
    val alarmOffsetMinutes: Int = 0,      // 0, 5, 10, 15, 60, 120, 1440, 2880
    val recurType: Int = 0,
    val recurInterval: Int = 1,
    val recurDaysMask: Int = 0,
    val recurUntilEpochDay: Long? = null, // null = la nesfarsit
    val createdAt: Long,
    val updatedAt: Long,
)

/** Zile in care o aparitie recurenta a fost bifata/exceptata. */
@Entity(tableName = "task_occurrence", primaryKeys = ["taskId", "dateEpochDay"])
data class TaskOccurrenceEntity(
    val taskId: Long,
    val dateEpochDay: Long,
    val done: Boolean = false,
    val skipped: Boolean = false,
)

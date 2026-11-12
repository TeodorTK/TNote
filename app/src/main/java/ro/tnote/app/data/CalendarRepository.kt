package ro.tnote.app.data

import kotlinx.coroutines.flow.Flow
import ro.tnote.app.alarm.AlarmScheduler
import ro.tnote.app.data.db.CalendarDao
import ro.tnote.app.data.db.CalendarTaskEntity
import ro.tnote.app.data.db.CategoryDao
import ro.tnote.app.data.db.CategoryEntity
import ro.tnote.app.data.db.TaskOccurrenceEntity
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CalendarRepository @Inject constructor(
    private val dao: CalendarDao,
    private val categories: CategoryDao,
    private val scheduler: AlarmScheduler,
) {
    fun tasks(): Flow<List<CalendarTaskEntity>> = dao.observeAll()
    fun occurrences(): Flow<List<TaskOccurrenceEntity>> = dao.observeOccurrences()
    fun categories(): Flow<List<CategoryEntity>> = categories.observeAll()
    suspend fun task(id: Long) = dao.get(id)

    suspend fun save(t: CalendarTaskEntity): Long {
        val now = System.currentTimeMillis()
        val id = if (t.id == 0L) dao.insert(t.copy(createdAt = now, updatedAt = now))
        else { dao.update(t.copy(updatedAt = now)); t.id }
        scheduler.scheduleCalendarTask(id)
        return id
    }

    suspend fun delete(id: Long) {
        scheduler.cancelCalendarTask(id)
        dao.deleteOccurrences(id)
        dao.delete(id)
    }

    suspend fun setDone(taskId: Long, epochDay: Long, done: Boolean) {
        dao.upsertOccurrence(TaskOccurrenceEntity(taskId, epochDay, done = done))
        scheduler.scheduleCalendarTask(taskId)
    }

    /** Sterge doar aceasta aparitie dintr-o serie. */
    suspend fun skip(taskId: Long, epochDay: Long) {
        dao.upsertOccurrence(TaskOccurrenceEntity(taskId, epochDay, skipped = true))
        scheduler.scheduleCalendarTask(taskId)
    }

    suspend fun addCategory(name: String, color: Int): Long = categories.upsert(CategoryEntity(name = name.trim(), colorArgb = color))
}

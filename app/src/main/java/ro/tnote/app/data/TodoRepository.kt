package ro.tnote.app.data

import kotlinx.coroutines.flow.Flow
import ro.tnote.app.alarm.AlarmScheduler
import ro.tnote.app.data.db.TodoDao
import ro.tnote.app.data.db.TodoItemEntity
import ro.tnote.app.data.db.TodoListEntity
import ro.tnote.app.data.db.TodoListSummary
import ro.tnote.app.domain.alarm.AlarmTime
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TodoRepository @Inject constructor(
    private val dao: TodoDao,
    private val scheduler: AlarmScheduler,
) {
    fun summaries(): Flow<List<TodoListSummary>> = dao.observeSummaries()
    fun observeList(id: Long) = dao.observeList(id)
    fun observeItems(id: Long) = dao.observeItems(id)
    suspend fun getList(id: Long) = dao.getList(id)
    suspend fun getItems(id: Long) = dao.getItems(id)

    suspend fun createList(name: String): Long {
        val now = System.currentTimeMillis()
        return dao.insertList(
            TodoListEntity(name = name.trim(), sortOrder = -(now / 1000).toInt(), createdAt = now, updatedAt = now),
        )
    }

    suspend fun rename(id: Long, name: String) = dao.rename(id, name.trim(), System.currentTimeMillis())

    suspend fun deleteList(id: Long) {
        scheduler.cancelReminder(AlarmScheduler.Kind.TODO, id)
        scheduler.cancelAlarm(id)
        dao.deleteItemsOfList(id)
        dao.deleteList(id)
    }

    suspend fun addItem(listId: Long, text: String) {
        val order = dao.maxItemOrder(listId) + 1
        dao.insertItem(TodoItemEntity(listId = listId, text = text.trim(), sortOrder = order))
    }

    suspend fun setDone(id: Long, done: Boolean) = dao.setDoneWithChildren(id, done)
    suspend fun setText(id: Long, text: String) = dao.setText(id, text)
    suspend fun deleteItem(id: Long) = dao.deleteItem(id)
    suspend fun clearDone(listId: Long) = dao.clearDone(listId)

    /** Muta intre frati (aceeasi stare done si acelasi parinte). */
    suspend fun move(listId: Long, itemId: Long, delta: Int) {
        val items = dao.getItems(listId)
        val item = items.firstOrNull { it.id == itemId } ?: return
        val sibs = items.filter { it.parentId == item.parentId && it.done == item.done }.sortedBy { it.sortOrder }
        val i = sibs.indexOfFirst { it.id == itemId }
        val j = i + delta
        if (i < 0 || j !in sibs.indices) return
        val other = sibs[j]
        // schimba valorile; daca sunt egale, normalizeaza
        if (other.sortOrder == item.sortOrder) {
            val reordered = sibs.toMutableList().also { it.add(j, it.removeAt(i)) }
            reordered.forEachIndexed { k, it -> dao.setItemOrder(it.id, k + 1) }
        } else {
            dao.setItemOrder(item.id, other.sortOrder)
            dao.setItemOrder(other.id, item.sortOrder)
        }
    }

    /** Sub-task al elementului anterior de nivel superior. */
    suspend fun indent(listId: Long, itemId: Long) {
        val items = dao.getItems(listId)
        val item = items.firstOrNull { it.id == itemId } ?: return
        if (item.parentId != null || items.any { it.parentId == item.id }) return
        val prev = items.filter { it.parentId == null && it.done == item.done && it.sortOrder < item.sortOrder }
            .maxByOrNull { it.sortOrder } ?: return
        dao.setParent(item.id, prev.id, dao.maxItemOrder(listId) + 1)
    }

    suspend fun outdent(listId: Long, itemId: Long) {
        val item = dao.getItems(listId).firstOrNull { it.id == itemId } ?: return
        if (item.parentId != null) dao.setParent(item.id, null, dao.maxItemOrder(listId) + 1)
    }

    // ---------- memento / alarma ----------

    suspend fun setReminder(id: Long, at: Long?) {
        dao.setReminder(id, at)
        if (at == null) scheduler.cancelReminder(AlarmScheduler.Kind.TODO, id)
        else scheduler.scheduleReminder(AlarmScheduler.Kind.TODO, id, at)
    }

    suspend fun saveAlarm(list: TodoListEntity) {
        dao.updateList(list)
        scheduleAlarmOf(list)
    }

    suspend fun scheduleAlarmOf(list: TodoListEntity) {
        if (!list.alarmEnabled) { scheduler.cancelAlarm(list.id); return }
        val next = AlarmTime.next(list.alarmHour, list.alarmMinute, list.alarmDaysMask, list.alarmDateEpochDay, ZonedDateTime.now())
        if (next == null) {
            dao.disableAlarm(list.id)
            scheduler.cancelAlarm(list.id)
        } else {
            scheduler.scheduleAlarm(list.id, next.toInstant().toEpochMilli())
        }
    }

    /** Apelat cand suna alarma: programeaza urmatoarea aparitie sau dezactiveaza alarma unica. */
    suspend fun onAlarmFired(listId: Long) {
        val list = dao.getList(listId) ?: return
        if (list.alarmDaysMask != 0) scheduleAlarmOf(list) else dao.disableAlarm(listId)
    }

    fun export(list: TodoListEntity, items: List<TodoItemEntity>, markdown: Boolean): String {
        val sb = StringBuilder()
        if (markdown) sb.append("# ").append(list.name).append("\n\n") else sb.append(list.name).append("\n\n")
        fun line(i: TodoItemEntity, indent: String) {
            if (markdown) sb.append(indent).append(if (i.done) "- [x] " else "- [ ] ").append(i.text).append('\n')
            else sb.append(indent).append(if (i.done) "[x] " else "[ ] ").append(i.text).append('\n')
        }
        val top = items.filter { it.parentId == null }.sortedBy { it.sortOrder }
        for (t in top) {
            line(t, "")
            items.filter { it.parentId == t.id }.sortedBy { it.sortOrder }.forEach { line(it, "  ") }
        }
        return sb.toString().trimEnd() + "\n"
    }
}

package ro.tnote.app.data.backup

import org.json.JSONArray
import org.json.JSONObject
import ro.tnote.app.data.db.CalendarTaskEntity
import ro.tnote.app.data.db.CategoryEntity
import ro.tnote.app.data.db.NoteEntity
import ro.tnote.app.data.db.TaskOccurrenceEntity
import ro.tnote.app.data.db.TodoItemEntity
import ro.tnote.app.data.db.TodoListEntity

/** Format .tnote: data.json (acest codec) + attachments/. Versionat pentru compatibilitate. */
object BackupCodec {
    const val FORMAT_VERSION = 1

    private fun JSONObject.l(k: String): Long? = if (isNull(k)) null else getLong(k)
    private fun JSONObject.i(k: String): Int? = if (isNull(k)) null else getInt(k)
    private fun JSONObject.s(k: String): String? = if (isNull(k)) null else getString(k)
    private fun JSONObject.b(k: String, d: Boolean = false) = if (has(k) && !isNull(k)) getBoolean(k) else d
    private fun JSONObject.put2(k: String, v: Any?) = put(k, v ?: JSONObject.NULL)

    private fun <T> JSONObject.list(k: String, f: (JSONObject) -> T): List<T> {
        val a = optJSONArray(k) ?: return emptyList()
        return List(a.length()) { f(a.getJSONObject(it)) }
    }

    fun encode(d: BackupData): String {
        val root = JSONObject()
        root.put("format", FORMAT_VERSION)
        root.put("categories", JSONArray(d.categories.map {
            JSONObject().put("id", it.id).put("name", it.name).put("color", it.colorArgb).put("sort", it.sortOrder)
        }))
        root.put("notes", JSONArray(d.notes.map {
            JSONObject().put("id", it.id).put("title", it.title).put("blocks", it.blocksJson).put("plain", it.plainText)
                .put("preview", it.preview).put2("cat", it.categoryId).put("pinned", it.pinned).put("pinOrder", it.pinOrder)
                .put("manual", it.manualOrder).put("archived", it.archived).put("locked", it.locked)
                .put("created", it.createdAt).put("updated", it.updatedAt).put2("deleted", it.deletedAt).put2("reminder", it.reminderAt)
        }))
        root.put("todoLists", JSONArray(d.todoLists.map {
            JSONObject().put("id", it.id).put("name", it.name).put("sort", it.sortOrder).put("created", it.createdAt)
                .put("updated", it.updatedAt).put2("deleted", it.deletedAt).put2("reminder", it.reminderAt)
                .put("alarm", it.alarmEnabled).put("hour", it.alarmHour).put("minute", it.alarmMinute)
                .put("days", it.alarmDaysMask).put2("date", it.alarmDateEpochDay).put2("ringtone", it.ringtoneUri)
                .put("vibration", it.vibrationPattern).put("volume", it.volumePercent).put("gradual", it.gradualVolume)
        }))
        root.put("todoItems", JSONArray(d.todoItems.map {
            JSONObject().put("id", it.id).put("list", it.listId).put2("parent", it.parentId).put("text", it.text)
                .put("done", it.done).put("sort", it.sortOrder)
        }))
        root.put("tasks", JSONArray(d.tasks.map {
            JSONObject().put("id", it.id).put("title", it.title).put("desc", it.description).put("date", it.dateEpochDay)
                .put("allDay", it.allDay).put2("start", it.startMinute).put2("end", it.endMinute).put2("cat", it.categoryId)
                .put("done", it.done).put("notify", it.notifyEnabled).put2("notifyAt", it.notifyAtMinuteOfDay)
                .put("alarm", it.alarmEnabled).put("offset", it.alarmOffsetMinutes).put("rec", it.recurType)
                .put("interval", it.recurInterval).put("recDays", it.recurDaysMask).put2("until", it.recurUntilEpochDay)
                .put("created", it.createdAt).put("updated", it.updatedAt)
        }))
        root.put("occurrences", JSONArray(d.occurrences.map {
            JSONObject().put("task", it.taskId).put("date", it.dateEpochDay).put("done", it.done).put("skipped", it.skipped)
        }))
        val st = JSONObject(); d.settings.forEach { (k, v) -> st.put(k, v) }
        root.put("settings", st)
        return root.toString()
    }

    fun decode(json: String): BackupData {
        val r = JSONObject(json)
        require(r.optInt("format", 0) in 1..FORMAT_VERSION) { "Unsupported backup format" }
        return BackupData(
            categories = r.list("categories") { CategoryEntity(it.getLong("id"), it.getString("name"), it.getInt("color"), it.optInt("sort")) },
            notes = r.list("notes") {
                NoteEntity(
                    id = it.getLong("id"), title = it.getString("title"), blocksJson = it.getString("blocks"),
                    plainText = it.optString("plain"), preview = it.optString("preview"), categoryId = it.l("cat"),
                    pinned = it.b("pinned"), pinOrder = it.optInt("pinOrder"), manualOrder = it.optInt("manual"),
                    archived = it.b("archived"), locked = it.b("locked"),
                    createdAt = it.getLong("created"), updatedAt = it.getLong("updated"),
                    deletedAt = it.l("deleted"), reminderAt = it.l("reminder"),
                )
            },
            todoLists = r.list("todoLists") {
                TodoListEntity(
                    id = it.getLong("id"), name = it.getString("name"), sortOrder = it.optInt("sort"),
                    createdAt = it.getLong("created"), updatedAt = it.getLong("updated"),
                    deletedAt = it.l("deleted"), reminderAt = it.l("reminder"),
                    alarmEnabled = it.b("alarm"), alarmHour = it.optInt("hour", 8), alarmMinute = it.optInt("minute"),
                    alarmDaysMask = it.optInt("days"), alarmDateEpochDay = it.l("date"), ringtoneUri = it.s("ringtone"),
                    vibrationPattern = it.optInt("vibration", 1), volumePercent = it.optInt("volume", 80), gradualVolume = it.b("gradual", true),
                )
            },
            todoItems = r.list("todoItems") {
                TodoItemEntity(it.getLong("id"), it.getLong("list"), it.l("parent"), it.getString("text"), it.b("done"), it.optInt("sort"))
            },
            tasks = r.list("tasks") {
                CalendarTaskEntity(
                    id = it.getLong("id"), title = it.getString("title"), description = it.optString("desc"),
                    dateEpochDay = it.getLong("date"), allDay = it.b("allDay"), startMinute = it.i("start"), endMinute = it.i("end"),
                    categoryId = it.l("cat"), done = it.b("done"), notifyEnabled = it.b("notify", true), notifyAtMinuteOfDay = it.i("notifyAt"),
                    alarmEnabled = it.b("alarm"), alarmOffsetMinutes = it.optInt("offset"), recurType = it.optInt("rec"),
                    recurInterval = it.optInt("interval", 1), recurDaysMask = it.optInt("recDays"), recurUntilEpochDay = it.l("until"),
                    createdAt = it.getLong("created"), updatedAt = it.getLong("updated"),
                )
            },
            occurrences = r.list("occurrences") {
                TaskOccurrenceEntity(it.getLong("task"), it.getLong("date"), it.b("done"), it.b("skipped"))
            },
            settings = r.optJSONObject("settings")?.let { o -> o.keys().asSequence().associateWith { k -> o.getString(k) } } ?: emptyMap(),
        )
    }
}

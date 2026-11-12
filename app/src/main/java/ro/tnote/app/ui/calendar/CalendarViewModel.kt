package ro.tnote.app.ui.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ro.tnote.app.data.CalendarRepository
import ro.tnote.app.data.db.CalendarTaskEntity
import ro.tnote.app.data.db.CategoryEntity
import ro.tnote.app.data.prefs.SettingsRepository
import ro.tnote.app.domain.calendar.DayItem
import ro.tnote.app.domain.calendar.DayQuery
import ro.tnote.app.domain.calendar.Recurrence
import java.time.LocalDate
import javax.inject.Inject

/** Date calendar pentru UI: taskuri + bife/sarite pe (taskId, zi). */
data class CalendarData(
    val tasks: List<CalendarTaskEntity> = emptyList(),
    val done: Set<Pair<Long, Long>> = emptySet(),
    val skipped: Set<Pair<Long, Long>> = emptySet(),
) {
    fun on(date: LocalDate): List<DayItem> = DayQuery.itemsOn(tasks, done, skipped, date)
}

@HiltViewModel
class CalendarViewModel @Inject constructor(
    private val repo: CalendarRepository,
    private val settings: SettingsRepository,
) : ViewModel() {

    val selected = MutableStateFlow(LocalDate.now())

    /** Task in curs de editare (id == 0 => nou). */
    val editing = MutableStateFlow<CalendarTaskEntity?>(null)
    /** Aparitia (data) pentru care s-a deschis editorul, folosita la stergere. */
    val editingDate = MutableStateFlow<LocalDate?>(null)

    val data: StateFlow<CalendarData> = combine(repo.tasks(), repo.occurrences()) { tasks, occ ->
        CalendarData(
            tasks,
            occ.filter { it.done }.map { it.taskId to it.dateEpochDay }.toSet(),
            occ.filter { it.skipped }.map { it.taskId to it.dateEpochDay }.toSet(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CalendarData())

    val categories: StateFlow<List<CategoryEntity>> = repo.categories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notifyDefault: StateFlow<Boolean> = settings.settings.map { it.calendarNotifyDefault }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    fun select(d: LocalDate) { selected.value = d }

    fun newTask(date: LocalDate, hour: Int? = null) {
        val now = java.time.LocalTime.now()
        val start = hour?.let { it * 60 } ?: ((now.hour + 1).coerceAtMost(23) * 60)
        editing.value = CalendarTaskEntity(
            title = "", dateEpochDay = date.toEpochDay(), allDay = false,
            startMinute = start, endMinute = null,
            notifyEnabled = notifyDefault.value, createdAt = 0, updatedAt = 0,
        )
        editingDate.value = date
    }

    fun edit(item: DayItem) { editing.value = item.task; editingDate.value = item.date }
    fun closeEditor() { editing.value = null }

    fun save(t: CalendarTaskEntity) {
        viewModelScope.launch {
            repo.save(t)
            selected.value = LocalDate.ofEpochDay(t.dateEpochDay).let { if (Recurrence.occursOn(t, selected.value)) selected.value else it }
            editing.value = null
        }
    }

    fun deleteAll(id: Long) { viewModelScope.launch { repo.delete(id); editing.value = null } }
    fun deleteOccurrence(id: Long, date: LocalDate) { viewModelScope.launch { repo.skip(id, date.toEpochDay()); editing.value = null } }
    fun setDone(item: DayItem, done: Boolean) { viewModelScope.launch { repo.setDone(item.task.id, item.date.toEpochDay(), done) } }
    fun addCategory(name: String, color: Int, onDone: (Long) -> Unit) { viewModelScope.launch { onDone(repo.addCategory(name, color)) } }

    /** Din notificare: salt la prima aparitie a taskului de azi incolo. */
    fun jumpToTask(id: Long) {
        viewModelScope.launch {
            val t = repo.task(id) ?: return@launch
            Recurrence.nextDate(t, LocalDate.now())?.let { selected.update { _ -> it } }
        }
    }
}

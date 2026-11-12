package ro.tnote.app.ui.todo

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ro.tnote.app.data.TodoRepository
import ro.tnote.app.data.db.TodoItemEntity
import ro.tnote.app.data.db.TodoListEntity
import ro.tnote.app.data.db.TodoListSummary
import javax.inject.Inject

data class TodoRow(val item: TodoItemEntity, val child: Boolean)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TodoViewModel @Inject constructor(
    private val repo: TodoRepository,
    settingsRepo: ro.tnote.app.data.prefs.SettingsRepository,
) : ViewModel() {
    val settings: StateFlow<ro.tnote.app.data.prefs.AppSettings> = settingsRepo.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ro.tnote.app.data.prefs.AppSettings())


    val lists: StateFlow<List<TodoListSummary>?> = repo.summaries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val currentId = MutableStateFlow<Long?>(null)
    fun open(id: Long?) { currentId.value = id }

    val list: StateFlow<TodoListEntity?> = currentId
        .flatMapLatest { id -> if (id == null) flowOf(null) else repo.observeList(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val rows: StateFlow<List<TodoRow>> = currentId
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else repo.observeItems(id) }
        .map { flatten(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Parinti (nebifati primii), fiecare urmat de copiii lui. */
    private fun flatten(items: List<TodoItemEntity>): List<TodoRow> {
        val ids = items.map { it.id }.toSet()
        val tops = items.filter { it.parentId == null || it.parentId !in ids }
            .sortedWith(compareBy({ it.done }, { it.sortOrder }, { it.id }))
        val out = ArrayList<TodoRow>(items.size)
        for (t in tops) {
            out += TodoRow(t, false)
            items.filter { it.parentId == t.id }.sortedWith(compareBy({ it.done }, { it.sortOrder }, { it.id }))
                .forEach { out += TodoRow(it, true) }
        }
        return out
    }

    fun createList(name: String, onCreated: (Long) -> Unit) {
        viewModelScope.launch { onCreated(repo.createList(name)) }
    }

    fun rename(name: String) { val id = currentId.value ?: return; viewModelScope.launch { repo.rename(id, name) } }

    fun deleteList(onDone: () -> Unit) {
        val id = currentId.value ?: return
        viewModelScope.launch { repo.deleteList(id); onDone() }
    }

    fun addItem(text: String) {
        val id = currentId.value ?: return
        if (text.isBlank()) return
        viewModelScope.launch { repo.addItem(id, text) }
    }

    fun setDone(item: TodoItemEntity, done: Boolean) { viewModelScope.launch { repo.setDone(item.id, done) } }
    fun setText(item: TodoItemEntity, text: String) { if (text.isNotBlank() && text != item.text) viewModelScope.launch { repo.setText(item.id, text.trim()) } }
    fun deleteItem(item: TodoItemEntity) { viewModelScope.launch { repo.deleteItem(item.id) } }
    fun clearDone() { val id = currentId.value ?: return; viewModelScope.launch { repo.clearDone(id) } }
    fun move(item: TodoItemEntity, delta: Int) { val id = currentId.value ?: return; viewModelScope.launch { repo.move(id, item.id, delta) } }
    fun indent(item: TodoItemEntity) { val id = currentId.value ?: return; viewModelScope.launch { repo.indent(id, item.id) } }
    fun outdent(item: TodoItemEntity) { val id = currentId.value ?: return; viewModelScope.launch { repo.outdent(id, item.id) } }

    fun setReminder(at: Long?) { val id = currentId.value ?: return; viewModelScope.launch { repo.setReminder(id, at) } }
    fun saveAlarm(l: TodoListEntity) { viewModelScope.launch { repo.saveAlarm(l) } }

    fun export(markdown: Boolean): String {
        val l = list.value ?: return ""
        return repo.export(l, rows.value.map { it.item }, markdown)
    }
}

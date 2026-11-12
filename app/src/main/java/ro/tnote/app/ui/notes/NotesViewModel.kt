package ro.tnote.app.ui.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ro.tnote.app.R
import ro.tnote.app.data.NotesRepository
import ro.tnote.app.data.PinResult
import ro.tnote.app.data.db.NoteListItem
import ro.tnote.app.data.prefs.SettingsRepository
import ro.tnote.app.domain.blocks.NoteText
import javax.inject.Inject

enum class NoteSort { UPDATED, CREATED, TITLE, MANUAL }

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class NotesViewModel @Inject constructor(
    private val repo: NotesRepository,
    private val settings: SettingsRepository,
    categoryRepo: ro.tnote.app.data.CategoryRepository,
) : ViewModel() {

    val categories: StateFlow<List<ro.tnote.app.data.db.CategoryEntity>> = categoryRepo.observe()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    /** null = toate. */
    val categoryFilter = MutableStateFlow<Long?>(null)

    val query = MutableStateFlow("")

    val sort: StateFlow<NoteSort> = settings.settings
        .map { s -> runCatching { NoteSort.valueOf(s.notesSort) }.getOrDefault(NoteSort.UPDATED) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), NoteSort.UPDATED)

    val notes: StateFlow<List<NoteListItem>?> = combine(query.debounce(180), sort, categoryFilter) { q, s, c -> Triple(q, s, c) }
        .flatMapLatest { (q, s, c) -> repo.observe(q).map { list -> sorted(if (c == null) list else list.filter { it.categoryId == c }, s) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val archived: StateFlow<List<NoteListItem>> = repo.observeArchived()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun archive(n: NoteListItem, v: Boolean) { viewModelScope.launch { repo.setArchived(n.id, v); say(if (v) R.string.archived_msg else R.string.unarchived_msg) } }

    val trash: StateFlow<List<NoteListItem>> = repo.observeTrash()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Mesaje scurte pentru UI (id de string). */
    val messages: SharedFlow<Int> = MutableSharedFlow<Int>(extraBufferCapacity = 4)
    private fun say(res: Int) { (messages as MutableSharedFlow).tryEmit(res) }

    private fun sorted(list: List<NoteListItem>, s: NoteSort): List<NoteListItem> {
        val cmp: Comparator<NoteListItem> = when (s) {
            NoteSort.UPDATED -> compareByDescending { it.updatedAt }
            NoteSort.CREATED -> compareByDescending { it.createdAt }
            NoteSort.TITLE -> compareBy { NoteText.strip(it.title.ifBlank { it.preview }) }
            NoteSort.MANUAL -> compareBy { it.manualOrder }
        }
        return list.sortedWith(compareByDescending<NoteListItem> { it.pinned }.then(cmp))
    }

    fun setSort(s: NoteSort) { viewModelScope.launch { settings.setNotesSort(s.name) } }

    fun togglePin(n: NoteListItem) {
        viewModelScope.launch {
            if (repo.togglePin(n.id, n.pinned) == PinResult.LIMIT) say(R.string.pin_limit)
        }
    }

    fun trash(n: NoteListItem) { viewModelScope.launch { repo.trash(n.id); say(R.string.moved_to_trash) } }

    /** Mutare in ordinea manuala, in cadrul aceluiasi grup (fixate / nefixate). */
    fun move(n: NoteListItem, delta: Int) {
        val all = notes.value ?: return
        val group = all.filter { it.pinned == n.pinned }
        val i = group.indexOfFirst { it.id == n.id }
        val j = i + delta
        if (i < 0 || j !in group.indices) return
        val reordered = group.toMutableList().also { it.add(j, it.removeAt(i)) }
        viewModelScope.launch {
            val others = all.filter { it.pinned != n.pinned }
            val ordered = if (n.pinned) reordered + others else others + reordered
            repo.applyManualOrder(ordered.map { it.id })
        }
    }

    fun restore(n: NoteListItem) { viewModelScope.launch { repo.restore(n.id) } }
    fun deleteForever(n: NoteListItem) { viewModelScope.launch { repo.deleteForever(n.id) } }
    fun emptyTrash() { viewModelScope.launch { repo.emptyTrash() } }
    fun purgeExpired() { viewModelScope.launch { repo.purgeExpiredTrash() } }
}

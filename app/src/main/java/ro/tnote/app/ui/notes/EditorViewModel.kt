package ro.tnote.app.ui.notes

import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import ro.tnote.app.data.AttachmentStore
import ro.tnote.app.data.NotesRepository
import ro.tnote.app.data.PinResult
import ro.tnote.app.data.db.NoteEntity
import ro.tnote.app.domain.blocks.Block
import ro.tnote.app.domain.blocks.BlockCodec
import ro.tnote.app.domain.blocks.BlockType
import ro.tnote.app.domain.blocks.NoteText
import ro.tnote.app.domain.blocks.Spans
import javax.inject.Inject

data class FocusReq(val blockId: String, val pos: Int, val n: Int)

data class EditorState(
    val ready: Boolean = false,
    val noteId: Long = 0,
    val title: String = "",
    val blocks: List<Block> = listOf(Block()),
    val pinned: Boolean = false,
    val reminderAt: Long? = null,
    val categoryId: Long? = null,
    val locked: Boolean = false,
    val archived: Boolean = false,
    /** Notita blocata si inca neautentificata in aceasta sesiune. */
    val needsAuth: Boolean = false,
    val focus: FocusReq? = null,
    /** Se incrementeaza cand textul unui bloc se schimba din afara campului (split, merge, undo). */
    val syncTick: Int = 0,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
)

@HiltViewModel
class EditorViewModel @Inject constructor(
    private val repo: NotesRepository,
    private val attachments: AttachmentStore,
    private val backup: ro.tnote.app.data.backup.BackupService,
    private val appLock: ro.tnote.app.security.AppLock,
) : ViewModel() {
    private val authed = HashSet<Long>()
    var pendingTemplate: Pair<String, List<Block>>? = null


    fun authenticated() {
        authed += _state.value.noteId
        _state.update { it.copy(needsAuth = false) }
    }


    private val _state = MutableStateFlow(EditorState())
    val state: StateFlow<EditorState> = _state.asStateFlow()

    // ATENTIE: dupa _state (ordinea de initializare conteaza; collect ruleaza imediat pe Main.immediate)
    init {
        viewModelScope.launch { appLock.locked.collect { if (it) { authed.clear(); _state.update { s -> if (s.locked && s.noteId != 0L) s.copy(needsAuth = true) else s } } } }
    }

    private var base: NoteEntity? = null
    private val undoStack = ArrayDeque<List<Block>>()
    private val redoStack = ArrayDeque<List<Block>>()
    private var lastTypingAt = 0L
    private var dirty = false
    private var focusCounter = 0
    private val saveMutex = Mutex()
    private var autosave: Job? = null

    /** Selectia curenta (nu e state: doar o citeste toolbar-ul). */
    var selBlock: String? = null
    var selStart = 0
    var selEnd = 0

    // ---------- incarcare / salvare ----------

    fun open(id: Long) {
        viewModelScope.launch {
            flushNow()
            _state.update { it.copy(ready = false) }
            undoStack.clear(); redoStack.clear()
            selBlock = null
            if (id == 0L) {
                base = null
                val tpl = pendingTemplate
                pendingTemplate = null
                val blocks = tpl?.second?.ifEmpty { null } ?: listOf(Block())
                val target = blocks.firstOrNull { it.type.isText && it.text.isEmpty() } ?: blocks.first()
                _state.value = EditorState(
                    ready = true, title = tpl?.first.orEmpty(), blocks = blocks,
                    focus = if (target.type.isText) FocusReq(target.id, 0, ++focusCounter) else null,
                )
            } else {
                val e = withContext(kotlinx.coroutines.Dispatchers.IO) { repo.load(id) }
                base = e
                val blocks = e?.let { BlockCodec.decode(it.blocksJson) }.orEmpty().ifEmpty { listOf(Block()) }
                _state.value = EditorState(ready = true, noteId = id, title = e?.title.orEmpty(), blocks = blocks, pinned = e?.pinned == true, reminderAt = e?.reminderAt, categoryId = e?.categoryId, locked = e?.locked == true, archived = e?.archived == true,
                    needsAuth = e?.locked == true && appLock.config.lockEnabled && id !in authed)
            }
            dirty = false
        }
    }

    private fun scheduleSave() {
        dirty = true
        autosave?.cancel()
        autosave = viewModelScope.launch { delay(600); flushNow() }
    }

    /** Salveaza imediat (se apeleaza si la iesirea din editor). */
    fun flush() { repo.scope.launch { flushNow() } }

    private suspend fun flushNow() = withContext(NonCancellable) {
        saveMutex.withLock {
            if (!dirty) return@withLock
            val s = _state.value
            if (!s.ready) return@withLock
            dirty = false
            if (s.noteId == 0L && NoteText.isEmpty(s.title, s.blocks)) return@withLock
            val id = repo.save(base?.takeIf { it.id == s.noteId }, s.title, s.blocks)
            if (s.noteId == 0L) {
                base = repo.load(id)
                _state.update { if (it.noteId == 0L) it.copy(noteId = id) else it }
            } else {
                base = base?.copy(title = s.title)
            }
        }
    }

    override fun onCleared() { flush() }

    // ---------- istoric ----------

    private fun pushUndo(blocks: List<Block>) {
        undoStack.addLast(blocks)
        if (undoStack.size > 100) undoStack.removeFirst()
    }

    private fun edit(typing: Boolean = false, f: (List<Block>) -> List<Block>) {
        val cur = _state.value
        val now = SystemClock.elapsedRealtime()
        if (!typing || now - lastTypingAt > 1000) pushUndo(cur.blocks)
        lastTypingAt = if (typing) now else 0
        redoStack.clear()
        _state.update { it.copy(blocks = f(it.blocks), canUndo = true, canRedo = false) }
        scheduleSave()
    }

    fun undo() {
        val prev = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(_state.value.blocks)
        _state.update { it.copy(blocks = prev, syncTick = it.syncTick + 1, canUndo = undoStack.isNotEmpty(), canRedo = true) }
        lastTypingAt = 0
        scheduleSave()
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(_state.value.blocks)
        _state.update { it.copy(blocks = next, syncTick = it.syncTick + 1, canUndo = true, canRedo = redoStack.isNotEmpty()) }
        lastTypingAt = 0
        scheduleSave()
    }

    // ---------- titlu / text ----------

    fun setTitle(t: String) {
        _state.update { it.copy(title = t) }
        scheduleSave()
    }

    private fun requestFocus(blockId: String, pos: Int) {
        _state.update { it.copy(focus = FocusReq(blockId, pos, ++focusCounter)) }
    }

    fun consumeFocus(n: Int) {
        _state.update { if (it.focus?.n == n) it.copy(focus = null) else it }
    }

    private fun List<Block>.replaceAt(i: Int, b: Block) = toMutableList().also { it[i] = b }

    fun onText(id: String, newText: String) {
        val blocks = _state.value.blocks
        val i = blocks.indexOfFirst { it.id == id }
        if (i < 0) return
        val b = blocks[i]
        if (b.text == newText) return
        val spans = Spans.applyEdit(b.text, newText, b.spans)
        if ('\n' !in newText) {
            edit(typing = true) { it.replaceAt(i, b.copy(text = newText, spans = spans)) }
            return
        }
        // Enter pe element de lista gol = iesire din lista
        if (b.type.isList && b.text.isEmpty() && newText == "\n") {
            edit {
                it.replaceAt(i, if (b.indent > 0) b.copy(indent = b.indent - 1) else b.copy(type = BlockType.PARAGRAPH, checked = false))
            }
            bump()
            requestFocus(id, 0)
            return
        }
        val lines = Spans.splitLines(newText, spans)
        val nextType = when (b.type) { BlockType.H1, BlockType.H2, BlockType.H3 -> BlockType.PARAGRAPH; else -> b.type }
        val head = b.copy(text = lines.first().first, spans = lines.first().second)
        val tail = lines.drop(1).map { Block(type = nextType, text = it.first, spans = it.second, indent = b.indent) }
        edit { cur -> cur.toMutableList().also { m -> m[i] = head; m.addAll(i + 1, tail) } }
        bump()
        val pos = if (lines.size == 2) 0 else tail.last().text.length
        requestFocus(tail.last().id, pos)
    }

    private fun bump() = _state.update { it.copy(syncTick = it.syncTick + 1) }

    fun backspaceAtStart(id: String) {
        val blocks = _state.value.blocks
        val i = blocks.indexOfFirst { it.id == id }
        if (i < 0) return
        val b = blocks[i]
        if (b.type != BlockType.PARAGRAPH) {
            edit { it.replaceAt(i, b.copy(type = BlockType.PARAGRAPH, checked = false)) }
            return
        }
        if (b.indent > 0) { edit { it.replaceAt(i, b.copy(indent = b.indent - 1)) }; return }
        if (i == 0) return
        val prev = blocks[i - 1]
        if (prev.type.isText) {
            val merged = prev.copy(text = prev.text + b.text, spans = Spans.concat(prev.text.length, prev.spans, b.spans))
            edit { cur -> cur.toMutableList().also { it[i - 1] = merged; it.removeAt(i) } }
            bump()
            requestFocus(prev.id, prev.text.length)
        } else if (b.text.isEmpty()) {
            edit { cur -> cur.toMutableList().also { it.removeAt(i) } }
        }
    }

    // ---------- formatare ----------

    private fun focusedIndex(): Int {
        val id = selBlock ?: return -1
        return _state.value.blocks.indexOfFirst { it.id == id }
    }

    private fun withFocused(f: (Block, Int, Int) -> Block) {
        val i = focusedIndex()
        if (i < 0) return
        val b = _state.value.blocks[i]
        if (!b.type.isText) return
        val whole = selStart == selEnd
        val s = if (whole) 0 else minOf(selStart, selEnd)
        val e = if (whole) b.text.length else maxOf(selStart, selEnd)
        if (b.text.isEmpty()) return
        edit { it.replaceAt(i, f(b, s, e)) }
    }

    /** Fara selectie: se aplica pe tot blocul. */
    fun toggleFormat(flag: Int) = withFocused { b, s, e ->
        b.copy(spans = Spans.toggleFlag(b.text.length, b.spans, s, e, flag))
    }

    fun setTextColor(color: Int) = withFocused { b, s, e ->
        b.copy(spans = Spans.setColor(b.text.length, b.spans, s, e, color))
    }

    fun setHighlight(color: Int) = withFocused { b, s, e ->
        b.copy(spans = Spans.setBg(b.text.length, b.spans, s, e, color))
    }

    fun setType(type: BlockType) {
        val i = focusedIndex()
        if (i < 0) return
        val b = _state.value.blocks[i]
        if (!b.type.isText) return
        edit { it.replaceAt(i, b.copy(type = if (b.type == type) BlockType.PARAGRAPH else type, checked = false)) }
    }

    fun cycleHeading() {
        val i = focusedIndex()
        if (i < 0) return
        val b = _state.value.blocks[i]
        if (!b.type.isText) return
        val next = when (b.type) {
            BlockType.H1 -> BlockType.H2
            BlockType.H2 -> BlockType.H3
            BlockType.H3 -> BlockType.PARAGRAPH
            else -> BlockType.H1
        }
        edit { it.replaceAt(i, b.copy(type = next, checked = false)) }
    }

    fun indent(delta: Int) {
        val i = focusedIndex()
        if (i < 0) return
        val b = _state.value.blocks[i]
        if (!b.type.isText) return
        val n = (b.indent + delta).coerceIn(0, 5)
        if (n != b.indent) edit { it.replaceAt(i, b.copy(indent = n)) }
    }

    fun setChecked(id: String, checked: Boolean) {
        val i = _state.value.blocks.indexOfFirst { it.id == id }
        if (i >= 0) edit { it.replaceAt(i, it[i].copy(checked = checked)) }
    }

    // ---------- blocuri speciale ----------

    fun insertBlock(block: Block) {
        val blocks = _state.value.blocks
        val fi = focusedIndex()
        val at = if (fi >= 0) fi else blocks.lastIndex
        val cur = blocks.getOrNull(at)
        edit { list ->
            val m = list.toMutableList()
            var idx = at + 1
            if (cur != null && cur.type == BlockType.PARAGRAPH && cur.text.isEmpty()) {
                m[at] = block
                idx = at + 1
            } else {
                m.add(idx, block)
                idx++
            }
            if (idx >= m.size || !m[idx].type.isText) m.add(idx, Block())
            m
        }
        if (block.type.isText) requestFocus(block.id, 0)
    }

    fun insertTable() = insertBlock(Block.table())
    fun insertDivider() = insertBlock(Block(type = BlockType.DIVIDER))

    fun attach(uri: Uri, image: Boolean) {
        viewModelScope.launch {
            val a = attachments.import(uri) ?: return@launch
            insertBlock(
                Block(
                    type = if (image) BlockType.IMAGE else BlockType.FILE,
                    uri = a.fileName, name = a.displayName, mime = a.mime,
                ),
            )
        }
    }

    fun deleteBlock(id: String) {
        val i = _state.value.blocks.indexOfFirst { it.id == id }
        if (i < 0) return
        edit { cur -> cur.toMutableList().also { it.removeAt(i); if (it.isEmpty()) it.add(Block()) } }
    }

    // ---------- tabel ----------

    private fun updateTable(id: String, typing: Boolean = false, f: (List<List<String>>) -> List<List<String>>) {
        val i = _state.value.blocks.indexOfFirst { it.id == id }
        if (i < 0) return
        val b = _state.value.blocks[i]
        edit(typing) { it.replaceAt(i, b.copy(cells = f(b.cells))) }
    }

    fun setCell(id: String, r: Int, c: Int, text: String) = updateTable(id, typing = true) { cells ->
        cells.mapIndexed { ri, row -> if (ri == r) row.mapIndexed { ci, v -> if (ci == c) text else v } else row }
    }

    fun addRow(id: String) = updateTable(id) { it + listOf(List(it.firstOrNull()?.size ?: 1) { "" }) }
    fun addColumn(id: String) = updateTable(id) { cells -> cells.map { it + "" } }
    fun removeRow(id: String, r: Int) = updateTable(id) { if (it.size > 1) it.filterIndexed { i, _ -> i != r } else it }
    fun removeColumn(id: String, c: Int) = updateTable(id) { cells ->
        if ((cells.firstOrNull()?.size ?: 0) > 1) cells.map { row -> row.filterIndexed { i, _ -> i != c } } else cells
    }

    // ---------- actiuni pe notita ----------

    fun togglePin(onResult: (PinResult) -> Unit) {
        viewModelScope.launch {
            flushNow()
            val id = _state.value.noteId
            if (id == 0L) return@launch
            val res = withContext(kotlinx.coroutines.Dispatchers.IO) { repo.togglePin(id, _state.value.pinned) }
            if (res != PinResult.LIMIT) _state.update { it.copy(pinned = res == PinResult.PINNED) }
            onResult(res)
        }
    }

    /** Seteaza/sterge mementoul. Notita trebuie sa aiba continut (altfel nu e salvata). */
    fun setReminder(at: Long?, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            dirty = true
            flushNow()
            val id = _state.value.noteId
            if (id == 0L) { onResult(false); return@launch }
            withContext(kotlinx.coroutines.Dispatchers.IO) { repo.setReminder(id, at) }
            _state.update { it.copy(reminderAt = at) }
            onResult(true)
        }
    }

    fun setCategory(cat: Long?, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            dirty = true
            flushNow()
            val id = _state.value.noteId
            if (id == 0L) { onResult(false); return@launch }
            withContext(kotlinx.coroutines.Dispatchers.IO) { repo.setCategory(id, cat) }
            _state.update { it.copy(categoryId = cat) }
            onResult(true)
        }
    }

    /** Blocare/deblocare notita. Necesita blocarea aplicatiei (PIN) activata. */
    fun toggleLock(onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            if (!appLock.config.lockEnabled) { onResult(false); return@launch }
            dirty = true
            flushNow()
            val id = _state.value.noteId
            if (id == 0L) { onResult(false); return@launch }
            val to = !_state.value.locked
            withContext(kotlinx.coroutines.Dispatchers.IO) { repo.setLocked(id, to) }
            if (to) authed += id
            _state.update { it.copy(locked = to) }
            onResult(true)
        }
    }

    fun archive(onDone: () -> Unit) {
        viewModelScope.launch {
            dirty = true
            flushNow()
            val id = _state.value.noteId
            if (id != 0L) withContext(kotlinx.coroutines.Dispatchers.IO) { repo.setArchived(id, !_state.value.archived) }
            dirty = false
            _state.update { it.copy(ready = false) }
            onDone()
        }
    }

    /** Continut primit din alta aplicatie (Partajeaza -> TNote). */
    fun openShared(title: String, text: String, images: List<android.net.Uri>) {
        pendingTemplate = title to text.lines().map { Block(text = it) }.ifEmpty { listOf(Block()) }
        open(0)
        viewModelScope.launch {
            dirty = true
            images.forEach { attach(it, image = true) }
            scheduleSave()
        }
    }

    fun trash(onDone: () -> Unit) {
        viewModelScope.launch {
            flushNow()
            val id = _state.value.noteId
            if (id != 0L) withContext(kotlinx.coroutines.Dispatchers.IO) { repo.trash(id) }
            dirty = false
            _state.update { it.copy(ready = false) }
            onDone()
        }
    }

    /** Fisier .tnote cu aceasta notita (se poate importa in alt TNote). */
    fun exportTnote(cacheDir: java.io.File, onReady: (java.io.File) -> Unit) {
        viewModelScope.launch {
            dirty = true
            flushNow()
            val id = _state.value.noteId
            if (id == 0L) return@launch
            val f = withContext(kotlinx.coroutines.Dispatchers.IO) {
                java.io.File(cacheDir, "shared").also { it.mkdirs() }.resolve(titleForFile() + ".tnote")
                    .also { file -> file.outputStream().use { backup.writeNote(id, it) } }
            }
            onReady(f)
        }
    }

    fun exportPdf(cacheDir: java.io.File, onReady: (java.io.File) -> Unit) {
        viewModelScope.launch {
            val s = _state.value
            val f = withContext(kotlinx.coroutines.Dispatchers.IO) {
                java.io.File(cacheDir, "shared").also { it.mkdirs() }.resolve(titleForFile() + ".pdf").also { file ->
                    file.outputStream().use { ro.tnote.app.data.backup.PdfExporter.write(s.title, s.blocks, attachments.dir, it) }
                }
            }
            onReady(f)
        }
    }

    fun markdown() = _state.value.let { NoteText.toMarkdown(it.title, it.blocks) }
    fun plain() = _state.value.let { NoteText.toPlain(it.title, it.blocks) }
    fun titleForFile() = _state.value.title.ifBlank { "note" }.replace(Regex("[^\\p{L}\\p{N}_-]+"), "_").take(40)
}

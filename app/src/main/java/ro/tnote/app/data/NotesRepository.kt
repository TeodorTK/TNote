package ro.tnote.app.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import ro.tnote.app.data.db.NoteDao
import ro.tnote.app.data.db.NoteEntity
import ro.tnote.app.data.db.NoteListItem
import ro.tnote.app.domain.blocks.Block
import ro.tnote.app.domain.blocks.BlockCodec
import ro.tnote.app.domain.blocks.NoteText
import javax.inject.Inject
import javax.inject.Singleton

enum class PinResult { PINNED, UNPINNED, LIMIT }

@Singleton
class NotesRepository @Inject constructor(
    private val dao: NoteDao,
    private val attachments: AttachmentStore,
    private val scheduler: ro.tnote.app.alarm.AlarmScheduler,
) {
    /** Scope propriu: salvarile nu se pierd cand ViewModel-ul e distrus. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    companion object {
        const val MAX_PINNED = 15
        const val TRASH_DAYS = 30
        private const val DAY_MS = 24L * 60 * 60 * 1000
    }

    fun observe(query: String): Flow<List<NoteListItem>> {
        val q = ftsQuery(query)
        return if (q == null) dao.observeActive() else dao.search(q)
    }

    fun observeTrash() = dao.observeTrash()
    fun observeArchived() = dao.observeArchived()

    suspend fun setArchived(id: Long, v: Boolean) = dao.setArchived(id, v)

    /** Notitele blocate nu isi expun continutul in lista si in cautare (doar titlul). */
    suspend fun setLocked(id: Long, locked: Boolean) {
        val e = dao.get(id) ?: return
        val blocks = BlockCodec.decode(e.blocksJson)
        dao.setLockedWithText(
            id, locked,
            if (locked) NoteText.searchText(e.title, emptyList()) else NoteText.searchText(e.title, blocks),
            if (locked) "" else NoteText.preview(blocks),
        )
    }

    private fun ftsQuery(raw: String): String? {
        val tokens = NoteText.strip(raw).split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return null
        return tokens.joinToString(" ") { "$it*" }
    }

    suspend fun load(id: Long): NoteEntity? = dao.get(id)

    /** Insereaza (id==0) sau actualizeaza. Intoarce id-ul. */
    suspend fun save(base: NoteEntity?, title: String, blocks: List<Block>): Long {
        val now = System.currentTimeMillis()
        val json = BlockCodec.encode(blocks)
        val locked = base != null && base.id != 0L && dao.isLocked(base.id) == true
        val plain = NoteText.searchText(title, if (locked) emptyList() else blocks)
        val preview = if (locked) "" else NoteText.preview(blocks)
        if (base == null || base.id == 0L) {
            val e = NoteEntity(
                title = title, blocksJson = json, plainText = plain, preview = preview,
                createdAt = now, updatedAt = now, manualOrder = dao.minManualOrder() - 1,
            )
            return dao.insert(e)
        }
        dao.updateContent(base.id, title, json, plain, preview, now)
        return base.id
    }

    suspend fun setCategory(id: Long, cat: Long?) = dao.setCategory(id, cat)

    suspend fun setReminder(id: Long, at: Long?) {
        dao.setReminder(id, at)
        if (at == null) scheduler.cancelReminder(ro.tnote.app.alarm.AlarmScheduler.Kind.NOTE, id)
        else scheduler.scheduleReminder(ro.tnote.app.alarm.AlarmScheduler.Kind.NOTE, id, at)
    }

    suspend fun togglePin(id: Long, currentlyPinned: Boolean): PinResult {
        if (currentlyPinned) { dao.setPinned(id, false, 0); return PinResult.UNPINNED }
        if (dao.pinnedCount() >= MAX_PINNED) return PinResult.LIMIT
        dao.setPinned(id, true, (System.currentTimeMillis() / 1000).toInt())
        return PinResult.PINNED
    }

    suspend fun applyManualOrder(idsInOrder: List<Long>) =
        idsInOrder.forEachIndexed { i, id -> dao.setManualOrder(id, i) }

    suspend fun trash(id: Long) {
        dao.moveToTrash(id, System.currentTimeMillis())
        scheduler.cancelReminder(ro.tnote.app.alarm.AlarmScheduler.Kind.NOTE, id)
    }
    suspend fun restore(id: Long) = dao.restore(id)

    suspend fun deleteForever(id: Long) {
        dao.blocksOf(id)?.let { attachments.delete(BlockCodec.attachmentsOf(it)) }
        dao.deleteForever(id)
    }

    suspend fun emptyTrash() {
        dao.trashedBlocks().forEach { attachments.delete(BlockCodec.attachmentsOf(it)) }
        dao.emptyTrash()
    }

    /** Sterge definitiv notitele din cos mai vechi de 30 de zile. */
    suspend fun purgeExpiredTrash() {
        val before = System.currentTimeMillis() - TRASH_DAYS * DAY_MS
        dao.expiredTrash(before).forEach { attachments.delete(BlockCodec.attachmentsOf(it.blocksJson)) }
        dao.purgeTrashBefore(before)
    }
}

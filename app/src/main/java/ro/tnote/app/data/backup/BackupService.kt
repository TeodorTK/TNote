package ro.tnote.app.data.backup

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.room.withTransaction
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import ro.tnote.app.alarm.AlarmScheduler
import ro.tnote.app.data.AttachmentStore
import ro.tnote.app.data.db.CalendarDao
import ro.tnote.app.data.db.CategoryDao
import ro.tnote.app.data.db.CategoryEntity
import ro.tnote.app.data.db.NoteDao
import ro.tnote.app.data.db.TNoteDatabase
import ro.tnote.app.data.db.TodoDao
import ro.tnote.app.data.prefs.SettingsRepository
import ro.tnote.app.domain.blocks.BlockCodec
import ro.tnote.app.domain.blocks.NoteText
import ro.tnote.app.domain.calendar.DayItem
import ro.tnote.app.domain.calendar.Ics
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

/** Rezultatul citirii unui fisier .tnote: datele + atasamentele extrase intr-un folder temporar. */
class ParsedBackup(val data: BackupData, val dir: File)

data class BackupFile(val name: String, val uri: Uri, val size: Long, val modified: Long)

@Singleton
class BackupService @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val db: TNoteDatabase,
    private val noteDao: NoteDao,
    private val todoDao: TodoDao,
    private val calDao: CalendarDao,
    private val catDao: CategoryDao,
    private val attachments: AttachmentStore,
    private val settings: SettingsRepository,
    private val scheduler: AlarmScheduler,
) {
    companion object {
        const val KEEP_VERSIONS = 7
        const val PREFIX = "tnote-backup-"
        const val EXT = ".tnote"
    }

    // ---------- colectare ----------

    suspend fun collect(): BackupData = BackupData(
        categories = catDao.all(), notes = noteDao.allNotes(), todoLists = todoDao.allListsRaw(),
        todoItems = todoDao.allItems(), tasks = calDao.allTasks(), occurrences = calDao.allOccurrences(),
        settings = settings.exportable(),
    )

    suspend fun isEmpty() = noteDao.count() == 0 && todoDao.count() == 0 && calDao.count() == 0

    // ---------- scriere .tnote ----------

    suspend fun write(out: OutputStream, data: BackupData) =
        withContext(Dispatchers.IO) {
            ZipOutputStream(out.buffered()).use { zip ->
                zip.putNextEntry(ZipEntry("manifest.json"))
                zip.write("""{"app":"TNote","format":${BackupCodec.FORMAT_VERSION},"created":${System.currentTimeMillis()}}""".toByteArray())
                zip.closeEntry()
                zip.putNextEntry(ZipEntry("data.json"))
                zip.write(BackupCodec.encode(data).toByteArray(Charsets.UTF_8))
                zip.closeEntry()
                data.notes.flatMap { BlockCodec.attachmentsOf(it.blocksJson) }.toSet().forEach { name ->
                    val f = attachments.file(name)
                    if (f.isFile) {
                        zip.putNextEntry(ZipEntry("attachments/$name"))
                        f.inputStream().use { it.copyTo(zip) }
                        zip.closeEntry()
                    }
                }
            }
        }

    suspend fun writeAll(out: OutputStream) = write(out, collect())

    /** O singura notita (cu categoria ei) pentru partajare/import in alt TNote. */
    suspend fun writeNote(noteId: Long, out: OutputStream) {
        val n = noteDao.get(noteId) ?: return
        val cats = catDao.all().filter { it.id == n.categoryId }
        write(out, BackupData(categories = cats, notes = listOf(n.copy(pinned = false, reminderAt = null, deletedAt = null)), settings = emptyMap()))
    }

    // ---------- citire .tnote ----------

    suspend fun read(input: InputStream): ParsedBackup = withContext(Dispatchers.IO) {
        val dir = File(ctx.cacheDir, "import_${System.currentTimeMillis()}").also { it.mkdirs() }
        var json: String? = null
        try {
            ZipInputStream(input.buffered()).use { zip ->
                var e = zip.nextEntry
                while (e != null) {
                    val name = e.name
                    when {
                        name == "data.json" -> json = zip.readBytes().toString(Charsets.UTF_8)
                        name.startsWith("attachments/") && !e.isDirectory -> {
                            // File(name).name evita path traversal ("../")
                            File(dir, File(name).name).outputStream().use { zip.copyTo(it) }
                        }
                    }
                    zip.closeEntry()
                    e = zip.nextEntry
                }
            }
            val j = json ?: error("data.json missing")
            ParsedBackup(BackupCodec.decode(j), dir)
        } catch (t: Throwable) {
            dir.deleteRecursively()
            throw t
        }
    }

    // ---------- aplicare ----------

    private suspend fun cancelAllScheduled() {
        noteDao.allNotes().forEach { scheduler.cancelReminder(AlarmScheduler.Kind.NOTE, it.id) }
        todoDao.allListsRaw().forEach {
            scheduler.cancelReminder(AlarmScheduler.Kind.TODO, it.id); scheduler.cancelAlarm(it.id)
        }
        calDao.allTasks().forEach { scheduler.cancelCalendarTask(it.id) }
    }

    private fun moveAttachments(from: File, replace: Boolean) {
        if (replace) attachments.dir.listFiles()?.forEach { it.delete() }
        from.listFiles()?.forEach { f ->
            val target = attachments.file(f.name)
            if (!target.exists() && !f.renameTo(target)) { f.copyTo(target, overwrite = true) }
        }
        from.deleteRecursively()
    }

    /** Inlocuieste TOT continutul aplicatiei cu cel din backup. */
    suspend fun restoreReplace(p: ParsedBackup) = withContext(Dispatchers.IO) {
        cancelAllScheduled()
        db.clearAllTables()
        db.withTransaction {
            val d = p.data
            d.categories.forEach { catDao.upsert(it) }
            d.notes.forEach { noteDao.insert(it) }
            d.todoLists.forEach { todoDao.insertList(it) }
            d.todoItems.sortedBy { it.parentId != null }.forEach { todoDao.insertItem(it) }
            d.tasks.forEach { calDao.insert(it) }
            d.occurrences.forEach { calDao.upsertOccurrence(it) }
        }
        rebuildFts()
        moveAttachments(p.dir, replace = true)
        settings.applyExported(p.data.settings)
        scheduler.rescheduleAll()
    }

    /** Adauga continutul din backup peste cel existent (id-uri noi). */
    suspend fun importMerge(p: ParsedBackup) = withContext(Dispatchers.IO) {
        val d = p.data
        val existingCats = catDao.all()
        val catMap = HashMap<Long, Long>()
        val base = existingCats.size
        db.withTransaction {
            d.categories.forEachIndexed { i, c ->
                val match = existingCats.firstOrNull { it.name.equals(c.name, ignoreCase = true) }
                catMap[c.id] = match?.id ?: catDao.upsert(CategoryEntity(name = c.name, colorArgb = c.colorArgb, sortOrder = base + i))
            }
            var order = noteDao.minManualOrder()
            d.notes.forEach { n ->
                noteDao.insert(n.copy(id = 0, categoryId = n.categoryId?.let { catMap[it] }, pinned = false, manualOrder = --order))
            }
            val listMap = HashMap<Long, Long>()
            d.todoLists.forEach { l -> listMap[l.id] = todoDao.insertList(l.copy(id = 0)) }
            val itemMap = HashMap<Long, Long>()
            d.todoItems.filter { it.parentId == null }.forEach { i ->
                listMap[i.listId]?.let { itemMap[i.id] = todoDao.insertItem(i.copy(id = 0, listId = it)) }
            }
            d.todoItems.filter { it.parentId != null }.forEach { i ->
                val lid = listMap[i.listId] ?: return@forEach
                todoDao.insertItem(i.copy(id = 0, listId = lid, parentId = itemMap[i.parentId]))
            }
            val taskMap = HashMap<Long, Long>()
            d.tasks.forEach { t -> taskMap[t.id] = calDao.insert(t.copy(id = 0, categoryId = t.categoryId?.let { catMap[it] })) }
            d.occurrences.forEach { o -> taskMap[o.taskId]?.let { calDao.upsertOccurrence(o.copy(taskId = it)) } }
        }
        moveAttachments(p.dir, replace = false)
        scheduler.rescheduleAll()
    }

    fun discard(p: ParsedBackup) { p.dir.deleteRecursively() }

    private fun rebuildFts() {
        runCatching { db.openHelper.writableDatabase.execSQL("INSERT INTO note_fts(note_fts) VALUES('rebuild')") }
    }

    // ---------- export lizibil pe PC ----------

    private fun safeName(s: String, fallback: String) =
        s.replace(Regex("[^\\p{L}\\p{N}_ -]+"), "_").trim().take(60).ifEmpty { fallback }

    suspend fun exportForPc(out: OutputStream) = withContext(Dispatchers.IO) {
        val d = collect()
        ZipOutputStream(out.buffered()).use { zip ->
            fun text(path: String, content: String) {
                zip.putNextEntry(ZipEntry(path)); zip.write(content.toByteArray(Charsets.UTF_8)); zip.closeEntry()
            }
            text(
                "README.txt",
                "TNote export.\nnotes/  - fiecare notita ca Markdown (.md); atasamentele sunt in attachments/\ntodo/   - listele de sarcini (.md)\ncalendar.ics - taskurile (import in Google Calendar / Outlook)\ndata.json - toate datele in format TNote (pentru Import in aplicatie)\n",
            )
            d.notes.filter { it.deletedAt == null }.forEach { n ->
                val blocks = BlockCodec.decode(n.blocksJson)
                text("notes/${safeName(n.title, "note")}-${n.id}.md", NoteText.toMarkdown(n.title, blocks, "../attachments"))
            }
            d.todoLists.forEach { l ->
                val items = d.todoItems.filter { it.listId == l.id }
                val sb = StringBuilder("# ${l.name}\n\n")
                items.filter { it.parentId == null }.sortedBy { it.sortOrder }.forEach { t ->
                    sb.append(if (t.done) "- [x] " else "- [ ] ").append(t.text).append('\n')
                    items.filter { it.parentId == t.id }.sortedBy { it.sortOrder }
                        .forEach { c -> sb.append(if (c.done) "  - [x] " else "  - [ ] ").append(c.text).append('\n') }
                }
                text("todo/${safeName(l.name, "list")}-${l.id}.md", sb.toString())
            }
            text("calendar.ics", Ics.forTasks(d.tasks.map { DayItem(it, LocalDate.ofEpochDay(it.dateEpochDay), false) }))
            text("data.json", BackupCodec.encode(d))
            d.notes.flatMap { BlockCodec.attachmentsOf(it.blocksJson) }.toSet().forEach { name ->
                val f = attachments.file(name)
                if (f.isFile) { zip.putNextEntry(ZipEntry("attachments/$name")); f.inputStream().use { it.copyTo(zip) }; zip.closeEntry() }
            }
        }
    }

    // ---------- backup in folder ----------

    private fun folder(uri: String?): DocumentFile? =
        uri?.let { DocumentFile.fromTreeUri(ctx, Uri.parse(it)) }?.takeIf { it.exists() && it.canWrite() }

    private fun isBackupName(n: String?) = n != null && n.startsWith(PREFIX) && n.contains(EXT)

    /** Scrie un backup nou in folderul ales si pastreaza ultimele [KEEP_VERSIONS]. */
    suspend fun backupToFolder(): Boolean = withContext(Dispatchers.IO) {
        val s = settings.settings.first()
        val dir = folder(s.backupFolder) ?: return@withContext false
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val f = dir.createFile("application/octet-stream", "$PREFIX$stamp$EXT") ?: return@withContext false
        val ok = runCatching {
            ctx.contentResolver.openOutputStream(f.uri, "w")!!.use { writeAll(it) }
        }.isSuccess
        if (!ok) { f.delete(); return@withContext false }
        dir.listFiles().filter { isBackupName(it.name) }.sortedByDescending { it.name }.drop(KEEP_VERSIONS).forEach { it.delete() }
        settings.setLastBackup(System.currentTimeMillis())
        true
    }

    fun listBackups(treeUri: String?): List<BackupFile> {
        val dir = treeUri?.let { DocumentFile.fromTreeUri(ctx, Uri.parse(it)) } ?: return emptyList()
        return dir.listFiles().filter { it.isFile && (isBackupName(it.name) || it.name?.endsWith(EXT) == true) }
            .sortedByDescending { it.lastModified() }
            .map { BackupFile(it.name.orEmpty(), it.uri, it.length(), it.lastModified()) }
    }
}

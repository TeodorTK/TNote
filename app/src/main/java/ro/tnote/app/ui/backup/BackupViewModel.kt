package ro.tnote.app.ui.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ro.tnote.app.R
import ro.tnote.app.data.backup.BackupFile
import ro.tnote.app.data.backup.BackupService
import ro.tnote.app.data.backup.ParsedBackup
import ro.tnote.app.data.backup.RestoreEvents
import ro.tnote.app.data.prefs.AppSettings
import ro.tnote.app.data.prefs.SettingsRepository
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

data class UiMsg(val res: Int, val arg: String? = null)

@HiltViewModel
class BackupViewModel @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val service: BackupService,
    private val settingsRepo: SettingsRepository,
    private val events: RestoreEvents,
    private val calendarRepo: ro.tnote.app.data.CalendarRepository,
) : ViewModel() {
    val settings: StateFlow<AppSettings> = settingsRepo.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    private val _busy = MutableStateFlow(false)
    val busy = _busy.asStateFlow()
    private val _messages = MutableSharedFlow<UiMsg>(extraBufferCapacity = 4)
    val messages: SharedFlow<UiMsg> = _messages

    /** Backup citit din fisier, in asteptarea alegerii: inlocuieste / imbina. */
    private val _pending = MutableStateFlow<ParsedBackup?>(null)
    val pending = _pending.asStateFlow()

    private val _folderBackups = MutableStateFlow<List<BackupFile>?>(null)
    val folderBackups = _folderBackups.asStateFlow()

    private fun say(res: Int, arg: String? = null) { _messages.tryEmit(UiMsg(res, arg)) }

    private fun launchBusy(block: suspend () -> Unit) {
        viewModelScope.launch {
            _busy.value = true
            try { block() } catch (t: Throwable) { say(R.string.backup_failed, t.message) } finally { _busy.value = false }
        }
    }

    // ---------- export ----------

    fun exportAll(uri: Uri) = launchBusy {
        ctx.contentResolver.openOutputStream(uri, "w")!!.use { service.writeAll(it) }
        say(R.string.export_done)
    }

    fun exportForPc(uri: Uri) = launchBusy {
        ctx.contentResolver.openOutputStream(uri, "w")!!.use { service.exportForPc(it) }
        say(R.string.export_done)
    }

    fun shareAll(onReady: (File) -> Unit) = launchBusy {
        val f = withContext(Dispatchers.IO) {
            File(ctx.cacheDir, "shared").also { it.mkdirs() }.resolve("tnote-" + stamp() + ".tnote")
        }
        f.outputStream().use { service.writeAll(it) }
        onReady(f)
    }

    fun defaultFileName(ext: String) = "tnote-" + stamp() + ext
    private fun stamp() = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())

    // ---------- folder / automat ----------

    fun setFolder(uri: Uri) {
        runCatching {
            ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }
        viewModelScope.launch {
            settingsRepo.setBackupFolder(uri.toString())
            settingsRepo.setAutoBackup(true)
            say(R.string.folder_set)
        }
    }

    fun setAuto(on: Boolean) { viewModelScope.launch { settingsRepo.setAutoBackup(on) } }

    fun backupNow() = launchBusy {
        if (service.backupToFolder()) say(R.string.backup_done) else say(R.string.backup_no_folder)
    }

    /** Afiseaza lista backup-urilor din folderul curent. */
    fun showFolderBackups(treeUri: String? = null) {
        viewModelScope.launch {
            val uri = treeUri ?: settingsRepo.settings.first().backupFolder
            val list = withContext(Dispatchers.IO) { service.listBackups(uri) }
            if (list.isEmpty()) say(R.string.no_backups_found) else _folderBackups.value = list
        }
    }

    fun dismissFolderBackups() { _folderBackups.value = null }

    /** Folder ales la prima pornire (fara a-l seta ca destinatie de backup). */
    fun pickFolderForRestore(uri: Uri) {
        runCatching { ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
        showFolderBackups(uri.toString())
    }

    // ---------- import / restaurare ----------

    fun loadForImport(uri: Uri) = launchBusy {
        _folderBackups.value = null
        val parsed = ctx.contentResolver.openInputStream(uri)!!.use { service.read(it) }
        _pending.value?.let { service.discard(it) }
        _pending.value = parsed
    }

    fun applyPending(replace: Boolean) {
        val p = _pending.value ?: return
        _pending.value = null
        launchBusy {
            if (replace) service.restoreReplace(p) else service.importMerge(p)
            settingsRepo.setFirstRunHandled()
            events.epoch.value++
            say(R.string.import_done)
        }
    }

    fun cancelPending() { _pending.value?.let { service.discard(it) }; _pending.value = null }

    fun importIcs(uri: Uri) = launchBusy {
        val text = withContext(Dispatchers.IO) { ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) } }
        val notify = settingsRepo.settings.first().calendarNotifyDefault
        val tasks = ro.tnote.app.domain.calendar.IcsParser.parse(text, notify)
        tasks.forEach { calendarRepo.save(it) }
        say(R.string.ics_imported, tasks.size.toString())
    }

    fun markFirstRunHandled() { viewModelScope.launch { settingsRepo.setFirstRunHandled() } }
}

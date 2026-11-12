package ro.tnote.app.backup

import android.content.Context
import androidx.room.InvalidationTracker
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import ro.tnote.app.data.db.TNoteDatabase
import ro.tnote.app.data.prefs.SettingsRepository
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Backup automat fara servicii permanente: la prima modificare se programeaza (WorkManager) un backup peste 2 minute
 * (modificarile din acest interval se grupeaza), plus o rulare zilnica de siguranta.
 */
@Singleton
class BackupScheduler @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val settings: SettingsRepository,
    private val db: TNoteDatabase,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val wm get() = WorkManager.getInstance(ctx)

    @Volatile private var enabled = false

    private fun enqueueDebounced() {
        wm.enqueueUniqueWork(
            DEBOUNCED, ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<BackupWorker>().setInitialDelay(2, TimeUnit.MINUTES).build(),
        )
    }

    fun start() {
        db.invalidationTracker.addObserver(
            object : InvalidationTracker.Observer(arrayOf("note", "todo_list", "todo_item", "calendar_task", "task_occurrence", "category")) {
                override fun onInvalidated(tables: Set<String>) { if (enabled) enqueueDebounced() }
            },
        )
        scope.launch {
            settings.settings.map { it.autoBackup && it.backupFolder != null }.distinctUntilChanged().collect { on ->
                enabled = on
                if (!on) {
                    wm.cancelUniqueWork(DAILY); wm.cancelUniqueWork(DEBOUNCED)
                } else {
                    wm.enqueueUniquePeriodicWork(
                        DAILY, ExistingPeriodicWorkPolicy.KEEP,
                        PeriodicWorkRequestBuilder<BackupWorker>(24, TimeUnit.HOURS)
                            .setInputData(Data.Builder().putBoolean(BackupWorker.KEY_DAILY, true).build()).build(),
                    )
                }
            }
        }
    }

    companion object {
        private const val DAILY = "backup-daily"
        private const val DEBOUNCED = "backup-debounced"
    }
}

package ro.tnote.app.backup

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first
import ro.tnote.app.data.backup.BackupService
import ro.tnote.app.data.prefs.SettingsRepository

@EntryPoint
@InstallIn(SingletonComponent::class)
interface BackupEntry {
    fun backup(): BackupService
    fun settings(): SettingsRepository
}

class BackupWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val e = EntryPointAccessors.fromApplication(applicationContext, BackupEntry::class.java)
        val s = e.settings().settings.first()
        if (!s.autoBackup || s.backupFolder == null) return Result.success()
        // rularea zilnica sare peste backup daca unul recent exista deja
        if (inputData.getBoolean(KEY_DAILY, false) && System.currentTimeMillis() - s.lastBackupAt < 12 * 3600_000L) return Result.success()
        val ok = e.backup().backupToFolder()
        return if (ok || runAttemptCount >= 3) Result.success() else Result.retry()
    }

    companion object { const val KEY_DAILY = "daily" }
}

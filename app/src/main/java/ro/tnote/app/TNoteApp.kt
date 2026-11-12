package ro.tnote.app

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.launch
import ro.tnote.app.data.NotesRepository
import javax.inject.Inject

@HiltAndroidApp
class TNoteApp : Application() {
    @Inject lateinit var notes: NotesRepository
    @Inject lateinit var widgetUpdater: ro.tnote.app.widget.WidgetUpdater
    @Inject lateinit var backupScheduler: ro.tnote.app.backup.BackupScheduler

    override fun onCreate() {
        super.onCreate()
        ro.tnote.app.alarm.Notifications.ensureChannels(this)
        // Curata cosul (>30 zile) la pornire; nu exista serviciu permanent.
        backupScheduler.start()
        widgetUpdater.start()
        notes.scope.launch { notes.purgeExpiredTrash() }
    }
}

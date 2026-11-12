package ro.tnote.app

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.launch
import ro.tnote.app.data.NotesRepository
import javax.inject.Inject

@HiltAndroidApp
class TNoteApp : Application() {
    @Inject lateinit var notes: NotesRepository

    override fun onCreate() {
        super.onCreate()
        ro.tnote.app.alarm.Notifications.ensureChannels(this)
        // Curata cosul (>30 zile) la pornire; nu exista serviciu permanent.
        notes.scope.launch { notes.purgeExpiredTrash() }
    }
}

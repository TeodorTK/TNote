package ro.tnote.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import ro.tnote.app.data.prefs.AppSettings
import ro.tnote.app.data.prefs.SettingsRepository
import javax.inject.Inject

@HiltViewModel
class AppViewModel @Inject constructor(
    private val repo: SettingsRepository,
    val lock: ro.tnote.app.security.AppLock,
    private val backup: ro.tnote.app.data.backup.BackupService,
    val restoreEvents: ro.tnote.app.data.backup.RestoreEvents,
) : ViewModel() {
    private val _showRestorePrompt = kotlinx.coroutines.flow.MutableStateFlow(false)
    val showRestorePrompt = _showRestorePrompt

    init {
        viewModelScope.launch {
            val handled = repo.settings.first().firstRunHandled
            if (!handled) {
                if (backup.isEmpty()) _showRestorePrompt.value = true else repo.setFirstRunHandled()
            }
        }
    }

    val settings = repo.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())
}

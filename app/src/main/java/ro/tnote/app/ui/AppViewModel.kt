package ro.tnote.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import ro.tnote.app.data.prefs.AppSettings
import ro.tnote.app.data.prefs.SettingsRepository
import javax.inject.Inject

@HiltViewModel
class AppViewModel @Inject constructor(repo: SettingsRepository, val lock: ro.tnote.app.security.AppLock) : ViewModel() {
    val settings = repo.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())
}

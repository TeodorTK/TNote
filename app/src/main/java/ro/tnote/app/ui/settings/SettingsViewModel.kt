package ro.tnote.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ro.tnote.app.data.CategoryRepository
import ro.tnote.app.data.db.CategoryEntity
import ro.tnote.app.data.prefs.AppSettings
import ro.tnote.app.data.prefs.SettingsRepository
import ro.tnote.app.domain.security.PinHasher
import ro.tnote.app.security.AppLock
import ro.tnote.app.ui.theme.AccentColor
import ro.tnote.app.ui.theme.ThemeVariant
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repo: SettingsRepository,
    private val categoryRepo: CategoryRepository,
    val lock: AppLock,
) : ViewModel() {
    val settings: StateFlow<AppSettings> = repo.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())
    val categories: StateFlow<List<CategoryEntity>> = categoryRepo.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setTheme(v: ThemeVariant) = viewModelScope.launch { repo.setTheme(v) }
    fun setAccent(a: AccentColor) = viewModelScope.launch { repo.setAccent(a) }
    fun setCalendarNotify(v: Boolean) = viewModelScope.launch { repo.setCalendarNotifyDefault(v) }
    fun setHideRecents(v: Boolean) = viewModelScope.launch { repo.setHideRecents(v) }
    fun setBiometric(v: Boolean) = viewModelScope.launch { repo.setBiometric(v) }
    fun setDefaultRingtone(uri: String?) = viewModelScope.launch { repo.setDefaultRingtone(uri) }
    fun setDefaultVibration(v: Int) = viewModelScope.launch { repo.setDefaultVibration(v) }

    fun setPin(pin: String) = viewModelScope.launch { repo.setPin(PinHasher.hash(pin), pin.length) }
    fun disableLock() = viewModelScope.launch { repo.disableLock() }
    fun verifyPin(pin: String) = lock.verify(pin)

    fun saveCategory(c: CategoryEntity) = viewModelScope.launch { categoryRepo.save(c) }
    fun deleteCategory(id: Long) = viewModelScope.launch { categoryRepo.delete(id) }
}

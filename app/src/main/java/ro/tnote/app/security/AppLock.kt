package ro.tnote.app.security

import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import ro.tnote.app.data.prefs.AppSettings
import ro.tnote.app.data.prefs.SettingsRepository
import ro.tnote.app.domain.security.PinHasher
import javax.inject.Inject
import javax.inject.Singleton

/** Stare de blocare a aplicatiei. Se blocheaza la pornire si dupa 5 minute in fundal. */
@Singleton
class AppLock @Inject constructor(settings: SettingsRepository) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _locked = MutableStateFlow(true)
    private val _ready = MutableStateFlow(false)
    val locked: StateFlow<Boolean> = _locked.asStateFlow()
    /** false pana se citesc setarile (evita fulgerul ecranului de blocare). */
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    @Volatile var config: AppSettings = AppSettings()
        private set
    private var backgroundAt = 0L

    init {
        scope.launch {
            settings.settings.collect { s ->
                val first = !_ready.value
                config = s
                if (first) _locked.value = s.lockEnabled
                if (!s.lockEnabled) _locked.value = false
                _ready.value = true
            }
        }
    }

    fun onBackground() { backgroundAt = SystemClock.elapsedRealtime() }

    fun onForeground() {
        if (config.lockEnabled && !_locked.value && backgroundAt > 0 &&
            SystemClock.elapsedRealtime() - backgroundAt >= TIMEOUT_MS
        ) _locked.value = true
    }

    fun unlock() { _locked.value = false }

    fun verify(pin: String) = PinHasher.verify(pin, config.pinHash)

    companion object { const val TIMEOUT_MS = 5 * 60 * 1000L }
}

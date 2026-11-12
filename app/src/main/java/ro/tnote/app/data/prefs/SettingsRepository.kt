package ro.tnote.app.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import ro.tnote.app.ui.theme.AccentColor
import ro.tnote.app.ui.theme.ThemeVariant
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore by preferencesDataStore("settings")

data class AppSettings(
    val theme: ThemeVariant = ThemeVariant.GRAPHITE,
    val accent: AccentColor = AccentColor.TEAL,
    val notesSort: String = "UPDATED",
    val calendarNotifyDefault: Boolean = true,
    val lockEnabled: Boolean = false,
    val biometricEnabled: Boolean = false,
    val pinHash: String? = null,
    val pinLength: Int = 4,
    val hideRecents: Boolean = true,
    val defaultRingtone: String? = null,
    val defaultVibration: Int = 1,
    val backupFolder: String? = null,
    val autoBackup: Boolean = false,
    val lastBackupAt: Long = 0L,
    val firstRunHandled: Boolean = false,
)

@Singleton
class SettingsRepository @Inject constructor(@ApplicationContext private val ctx: Context) {
    private val kTheme = stringPreferencesKey("theme")
    private val kAccent = stringPreferencesKey("accent")
    private val kNotesSort = stringPreferencesKey("notes_sort")
    private val kLock = androidx.datastore.preferences.core.booleanPreferencesKey("lock_enabled")
    private val kBio = androidx.datastore.preferences.core.booleanPreferencesKey("biometric_enabled")
    private val kPin = stringPreferencesKey("pin_hash")
    private val kPinLen = androidx.datastore.preferences.core.intPreferencesKey("pin_length")
    private val kRecents = androidx.datastore.preferences.core.booleanPreferencesKey("hide_recents")
    private val kRingtone = stringPreferencesKey("default_ringtone")
    private val kVibration = androidx.datastore.preferences.core.intPreferencesKey("default_vibration")
    private val kBackupFolder = stringPreferencesKey("backup_folder")
    private val kAutoBackup = androidx.datastore.preferences.core.booleanPreferencesKey("auto_backup")
    private val kLastBackup = androidx.datastore.preferences.core.longPreferencesKey("last_backup")
    private val kFirstRun = androidx.datastore.preferences.core.booleanPreferencesKey("first_run_handled")
    private val kCalNotify = androidx.datastore.preferences.core.booleanPreferencesKey("cal_notify_default")

    val settings: Flow<AppSettings> = ctx.dataStore.data.map { it.toSettings() }

    suspend fun setTheme(v: ThemeVariant) = ctx.dataStore.edit { it[kTheme] = v.name }
    suspend fun setAccent(a: AccentColor) = ctx.dataStore.edit { it[kAccent] = a.name }
    suspend fun setCalendarNotifyDefault(v: Boolean) = ctx.dataStore.edit { it[kCalNotify] = v }
    suspend fun setPin(hash: String, length: Int) = ctx.dataStore.edit { it[kPin] = hash; it[kPinLen] = length; it[kLock] = true }
    suspend fun disableLock() = ctx.dataStore.edit { it[kLock] = false; it.remove(kPin); it[kBio] = false }
    suspend fun setBiometric(v: Boolean) = ctx.dataStore.edit { it[kBio] = v }
    suspend fun setHideRecents(v: Boolean) = ctx.dataStore.edit { it[kRecents] = v }
    suspend fun setDefaultRingtone(uri: String?) = ctx.dataStore.edit { if (uri == null) it.remove(kRingtone) else it[kRingtone] = uri }
    suspend fun setDefaultVibration(v: Int) = ctx.dataStore.edit { it[kVibration] = v }
    suspend fun setBackupFolder(uri: String?) = ctx.dataStore.edit { if (uri == null) it.remove(kBackupFolder) else it[kBackupFolder] = uri }
    suspend fun setAutoBackup(v: Boolean) = ctx.dataStore.edit { it[kAutoBackup] = v }
    suspend fun setLastBackup(t: Long) = ctx.dataStore.edit { it[kLastBackup] = t }
    suspend fun setFirstRunHandled() = ctx.dataStore.edit { it[kFirstRun] = true }

    /** Setari care merg in backup (fara PIN/blocare si fara URI-uri locale). */
    suspend fun exportable(): Map<String, String> = settings.first().let {
        mapOf(
            "theme" to it.theme.name, "accent" to it.accent.name, "notesSort" to it.notesSort,
            "calendarNotifyDefault" to it.calendarNotifyDefault.toString(), "hideRecents" to it.hideRecents.toString(),
            "defaultVibration" to it.defaultVibration.toString(),
        )
    }

    suspend fun applyExported(m: Map<String, String>) {
        m["theme"]?.let { v -> runCatching { ThemeVariant.valueOf(v) }.getOrNull()?.let { setTheme(it) } }
        m["accent"]?.let { v -> runCatching { AccentColor.valueOf(v) }.getOrNull()?.let { setAccent(it) } }
        m["notesSort"]?.let { setNotesSort(it) }
        m["calendarNotifyDefault"]?.toBooleanStrictOrNull()?.let { setCalendarNotifyDefault(it) }
        m["hideRecents"]?.toBooleanStrictOrNull()?.let { setHideRecents(it) }
        m["defaultVibration"]?.toIntOrNull()?.let { setDefaultVibration(it) }
    }

    suspend fun setNotesSort(v: String) = ctx.dataStore.edit { it[kNotesSort] = v }

    private fun Preferences.toSettings() = AppSettings(
        theme = this[kTheme]?.let { runCatching { ThemeVariant.valueOf(it) }.getOrNull() } ?: ThemeVariant.GRAPHITE,
        accent = this[kAccent]?.let { runCatching { AccentColor.valueOf(it) }.getOrNull() } ?: AccentColor.TEAL,
        notesSort = this[kNotesSort] ?: "UPDATED",
        calendarNotifyDefault = this[kCalNotify] ?: true,
        lockEnabled = (this[kLock] ?: false) && this[kPin] != null,
        biometricEnabled = this[kBio] ?: false,
        pinHash = this[kPin],
        pinLength = this[kPinLen] ?: 4,
        hideRecents = this[kRecents] ?: true,
        defaultRingtone = this[kRingtone],
        defaultVibration = this[kVibration] ?: 1,
        backupFolder = this[kBackupFolder],
        autoBackup = this[kAutoBackup] ?: false,
        lastBackupAt = this[kLastBackup] ?: 0L,
        firstRunHandled = this[kFirstRun] ?: false,
    )
}

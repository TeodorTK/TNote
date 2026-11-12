package ro.tnote.app.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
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
)

@Singleton
class SettingsRepository @Inject constructor(@ApplicationContext private val ctx: Context) {
    private val kTheme = stringPreferencesKey("theme")
    private val kAccent = stringPreferencesKey("accent")
    private val kNotesSort = stringPreferencesKey("notes_sort")
    private val kCalNotify = androidx.datastore.preferences.core.booleanPreferencesKey("cal_notify_default")

    val settings: Flow<AppSettings> = ctx.dataStore.data.map { it.toSettings() }

    suspend fun setTheme(v: ThemeVariant) = ctx.dataStore.edit { it[kTheme] = v.name }
    suspend fun setAccent(a: AccentColor) = ctx.dataStore.edit { it[kAccent] = a.name }
    suspend fun setCalendarNotifyDefault(v: Boolean) = ctx.dataStore.edit { it[kCalNotify] = v }
    suspend fun setNotesSort(v: String) = ctx.dataStore.edit { it[kNotesSort] = v }

    private fun Preferences.toSettings() = AppSettings(
        theme = this[kTheme]?.let { runCatching { ThemeVariant.valueOf(it) }.getOrNull() } ?: ThemeVariant.GRAPHITE,
        accent = this[kAccent]?.let { runCatching { AccentColor.valueOf(it) }.getOrNull() } ?: AccentColor.TEAL,
        notesSort = this[kNotesSort] ?: "UPDATED",
        calendarNotifyDefault = this[kCalNotify] ?: true,
    )
}

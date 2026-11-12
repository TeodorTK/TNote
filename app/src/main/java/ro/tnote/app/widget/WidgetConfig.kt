package ro.tnote.app.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.lifecycle.ViewModel
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewModelScope
import androidx.hilt.navigation.compose.hiltViewModel
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import androidx.datastore.preferences.core.Preferences
import ro.tnote.app.R
import ro.tnote.app.data.NotesRepository
import ro.tnote.app.data.TodoRepository
import ro.tnote.app.ui.theme.TNoteTheme
import javax.inject.Inject

@HiltViewModel
class WidgetPickerViewModel @Inject constructor(notes: NotesRepository, todo: TodoRepository) : ViewModel() {
    val notes = notes.observe("").map { l -> l.sortedByDescending { it.updatedAt }.map { Triple(it.id, it.title.ifBlank { it.preview.lineSequence().firstOrNull().orEmpty() }, it.preview) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val lists = todo.summaries().map { l -> l.map { Triple(it.id, it.name, "${it.doneCount}/${it.total}") } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
}

abstract class BaseWidgetConfig : ComponentActivity() {
    protected abstract val titleRes: Int
    protected abstract val isNote: Boolean

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appWidgetId = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        setResult(Activity.RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return }
        setContent {
            TNoteTheme {
                val vm: WidgetPickerViewModel = hiltViewModel()
                val items by (if (isNote) vm.notes else vm.lists).collectAsState()
                Picker(stringResource(titleRes), items) { chosen -> pick(appWidgetId, chosen) }
            }
        }
    }

    private fun pick(appWidgetId: Int, chosen: Long) {
        lifecycleScope.launch {
            val gid = GlanceAppWidgetManager(this@BaseWidgetConfig).getGlanceIdBy(appWidgetId)
            updateAppWidgetState(this@BaseWidgetConfig, gid) {
                it[if (isNote) WKeys.NoteId else WKeys.ListId] = chosen
            }
            if (isNote) NoteWidget().update(this@BaseWidgetConfig, gid) else TodoWidget().update(this@BaseWidgetConfig, gid)
            setResult(Activity.RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
            finish()
        }
    }
}

@AndroidEntryPoint
class NoteWidgetConfigActivity : BaseWidgetConfig() {
    override val titleRes = R.string.widget_pick_note
    override val isNote = true
}

@AndroidEntryPoint
class TodoWidgetConfigActivity : BaseWidgetConfig() {
    override val titleRes = R.string.widget_pick_list
    override val isNote = false
}

@Composable
private fun Picker(title: String, items: List<Triple<Long, String, String>>, onPick: (Long) -> Unit) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = 12.dp))
            if (items.isEmpty()) Text(stringResource(R.string.widget_nothing_to_pick), color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyColumn {
                items(items, key = { it.first }) { (id, name, sub) ->
                    Column(Modifier.fillMaxWidth().clickable { onPick(id) }.padding(vertical = 12.dp)) {
                        Text(name.ifBlank { stringResource(R.string.empty_note) }, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(sub.replace('\n', ' '), maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

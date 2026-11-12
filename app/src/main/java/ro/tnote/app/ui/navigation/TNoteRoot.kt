package ro.tnote.app.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import ro.tnote.app.R
import ro.tnote.app.ui.calendar.CalendarScreen
import ro.tnote.app.ui.notes.NotesScreen
import ro.tnote.app.ui.settings.SettingsScreen
import ro.tnote.app.ui.todo.TodoScreen

enum class Tab(@StringRes val label: Int, val icon: ImageVector) {
    NOTES(R.string.tab_notes, Icons.Filled.StickyNote2),
    TODO(R.string.tab_todo, Icons.Filled.Checklist),
    CALENDAR(R.string.tab_calendar, Icons.Filled.CalendarMonth),
    SETTINGS(R.string.tab_settings, Icons.Filled.Settings),
}

/** Telefon (compact): bara jos. Tableta (medium/expanded): bara laterala. */
@Composable
fun TNoteRoot(widthClass: WindowWidthSizeClass) {
    var tab by rememberSaveable { mutableStateOf(Tab.NOTES) }
    val useRail = widthClass != WindowWidthSizeClass.Compact
    val link by ro.tnote.app.alarm.DeepLink.target.collectAsState()
    val shared by ro.tnote.app.share.ShareIntake.content.collectAsState()
    androidx.compose.runtime.LaunchedEffect(shared) { if (shared != null) tab = Tab.NOTES }
    androidx.compose.runtime.LaunchedEffect(link) {
        when (link?.type) {
            ro.tnote.app.alarm.DeepLink.TYPE_NOTE, ro.tnote.app.alarm.DeepLink.TYPE_NEW_NOTE -> tab = Tab.NOTES
            ro.tnote.app.alarm.DeepLink.TYPE_TODO, ro.tnote.app.alarm.DeepLink.TYPE_NEW_LIST -> tab = Tab.TODO
            ro.tnote.app.alarm.DeepLink.TYPE_CAL, ro.tnote.app.alarm.DeepLink.TYPE_DAY, ro.tnote.app.alarm.DeepLink.TYPE_NEW_TASK -> tab = Tab.CALENDAR
        }
    }

    Scaffold(
        bottomBar = {
            if (!useRail) NavigationBar {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t, onClick = { tab = t },
                        icon = { Icon(t.icon, null) }, label = { Text(stringResource(t.label)) },
                    )
                }
            }
        },
    ) { pad ->
        Row(Modifier.fillMaxSize().padding(pad)) {
            if (useRail) NavigationRail {
                Tab.entries.forEach { t ->
                    NavigationRailItem(
                        selected = tab == t, onClick = { tab = t },
                        icon = { Icon(t.icon, null) }, label = { Text(stringResource(t.label)) },
                    )
                }
            }
            when (tab) {
                Tab.NOTES -> NotesScreen(twoPane = useRail)
                Tab.TODO -> TodoScreen(twoPane = useRail)
                Tab.CALENDAR -> CalendarScreen(twoPane = useRail)
                Tab.SETTINGS -> SettingsScreen()
            }
        }
    }
}

package ro.tnote.app.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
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

    val imeOpen = WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current) > 0
    val showBar = !useRail && !ro.tnote.app.ui.common.Chrome.hideNav && !imeOpen
    // Ecranele pastreaza loc jos pentru bara plutitoare.
    androidx.compose.runtime.CompositionLocalProvider(LocalNavInset provides if (showBar) 104.dp else 16.dp) {
        Row(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            if (useRail) NavigationRail(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.statusBarsPadding(),
            ) {
                androidx.compose.foundation.layout.Spacer(Modifier.height(12.dp))
                Tab.entries.forEach { t ->
                    NavigationRailItem(
                        selected = tab == t, onClick = { tab = t },
                        icon = { Icon(t.icon, null) }, label = { Text(stringResource(t.label)) },
                    )
                }
            }
            Box(Modifier.weight(1f).fillMaxSize()) {
                when (tab) {
                    Tab.NOTES -> NotesScreen(twoPane = useRail)
                    Tab.TODO -> TodoScreen(twoPane = useRail)
                    Tab.CALENDAR -> CalendarScreen(twoPane = useRail)
                    Tab.SETTINGS -> SettingsScreen()
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = showBar,
                    enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.slideInVertically { it },
                    exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.slideOutVertically { it },
                    modifier = Modifier.align(Alignment.BottomCenter),
                ) { FloatingNav(tab) { tab = it } }
            }
        }
    }
}

/** Spatiul de lasat jos in liste ca sa nu fie acoperite de bara plutitoare. */
val LocalNavInset = androidx.compose.runtime.compositionLocalOf { 104.dp }

@Composable
private fun FloatingNav(current: Tab, onSelect: (Tab) -> Unit) {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp)
    Row(
        Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp).fillMaxWidth().height(72.dp)
            .shadow(16.dp, shape).clip(shape).background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, ro.tnote.app.ui.theme.T.colors.border, shape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Tab.entries.forEach { t ->
            val sel = t == current
            Column(
                Modifier.weight(1f).fillMaxSize().clickable(role = androidx.compose.ui.semantics.Role.Tab) { onSelect(t) },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    Modifier.width(56.dp).height(30.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(15.dp))
                        .background(if (sel) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else Color.Transparent),
                    contentAlignment = Alignment.Center,
                ) { Icon(t.icon, null, Modifier.size(22.dp), tint = if (sel) MaterialTheme.colorScheme.primary else ro.tnote.app.ui.theme.T.colors.muted) }
                Text(
                    stringResource(t.label), fontSize = 11.sp,
                    fontWeight = if (sel) androidx.compose.ui.text.font.FontWeight.SemiBold else androidx.compose.ui.text.font.FontWeight.Normal,
                    color = if (sel) MaterialTheme.colorScheme.primary else ro.tnote.app.ui.theme.T.colors.muted,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

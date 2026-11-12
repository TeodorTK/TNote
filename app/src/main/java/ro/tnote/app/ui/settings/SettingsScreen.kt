package ro.tnote.app.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import ro.tnote.app.ui.theme.AccentColor
import ro.tnote.app.ui.theme.ThemeVariant

@Composable
fun SettingsScreen(vm: SettingsViewModel = hiltViewModel()) {
    val s by vm.settings.collectAsState()
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text(stringResource(ro.tnote.app.R.string.settings_theme), style = MaterialTheme.typography.titleMedium)
        ThemeVariant.entries.forEach { v ->
            Row(Modifier.fillMaxWidth().clickable { vm.setTheme(v) }, verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = s.theme == v, onClick = { vm.setTheme(v) })
                Text(stringResource(v.label))
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(ro.tnote.app.R.string.settings_calendar_notify), Modifier.weight(1f))
            androidx.compose.material3.Switch(checked = s.calendarNotifyDefault, onCheckedChange = vm::setCalendarNotify)
        }
        Text(
            stringResource(ro.tnote.app.R.string.settings_accent),
            style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 16.dp),
        )
        AccentColor.entries.forEach { a ->
            Row(Modifier.fillMaxWidth().clickable { vm.setAccent(a) }, verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = s.accent == a, onClick = { vm.setAccent(a) })
                Text(stringResource(a.label), color = a.color)
            }
        }
    }
}

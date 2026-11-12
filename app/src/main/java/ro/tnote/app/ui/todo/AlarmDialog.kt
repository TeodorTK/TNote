package ro.tnote.app.ui.todo

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import ro.tnote.app.R
import ro.tnote.app.data.db.TodoListEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun AlarmDialog(
    list: TodoListEntity, defaultRingtone: String?, defaultVibration: Int,
    onSave: (TodoListEntity) -> Unit, onDismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    var enabled by remember { mutableStateOf(list.alarmEnabled || true) }
    val time = rememberTimePickerState(list.alarmHour, list.alarmMinute, is24Hour = true)
    var days by remember { mutableIntStateOf(list.alarmDaysMask) }
    var date by remember { mutableStateOf(list.alarmDateEpochDay?.let { LocalDate.ofEpochDay(it) }) }
    var ringtone by remember { mutableStateOf(if (list.alarmEnabled) list.ringtoneUri else (list.ringtoneUri ?: defaultRingtone)) }
    var vibration by remember { mutableIntStateOf(if (list.alarmEnabled) list.vibrationPattern else defaultVibration) }
    var volume by remember { mutableIntStateOf(list.volumePercent) }
    var gradual by remember { mutableStateOf(list.gradualVolume) }
    var pickDate by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) {
            val u = r.data?.let { IntentCompat.getParcelableExtra(it, RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java) }
            ringtone = u?.toString()
        }
    }
    val ringtoneName = remember(ringtone) {
        val u = ringtone?.let { Uri.parse(it) } ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        runCatching { RingtoneManager.getRingtone(ctx, u).getTitle(ctx) }.getOrDefault("—")
    }
    val dayLabels = stringArrayResource(R.array.weekdays_short)
    val vibLabels = stringArrayResource(R.array.vibration_patterns)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.alarm)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TimeInput(time)
                Text(stringResource(R.string.alarm_days), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    dayLabels.forEachIndexed { i, label ->
                        FilterChip(
                            selected = days and (1 shl i) != 0,
                            onClick = { days = days xor (1 shl i); if (days != 0) date = null },
                            label = { Text(label) },
                        )
                    }
                }
                if (days == 0) {
                    OutlinedButton(onClick = { pickDate = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.CalendarMonth, null)
                        Text(
                            date?.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)) ?: stringResource(R.string.alarm_next_occurrence),
                            Modifier.padding(start = 8.dp),
                        )
                    }
                }
                OutlinedButton(
                    onClick = {
                        picker.launch(
                            Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                                putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                                putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                                putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, ringtone?.let { Uri.parse(it) })
                            },
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Filled.MusicNote, null)
                    Text(ringtoneName, Modifier.padding(start = 8.dp), maxLines = 1)
                }
                Text(stringResource(R.string.vibration), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    vibLabels.forEachIndexed { i, label ->
                        FilterChip(selected = vibration == i, onClick = { vibration = i }, label = { Text(label) })
                    }
                }
                Text(stringResource(R.string.volume, volume), style = MaterialTheme.typography.labelLarge)
                Slider(value = volume.toFloat(), onValueChange = { volume = it.toInt() }, valueRange = 10f..100f)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.gradual_volume), Modifier.weight(1f))
                    Switch(checked = gradual, onCheckedChange = { gradual = it })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    list.copy(
                        alarmEnabled = true, alarmHour = time.hour, alarmMinute = time.minute,
                        alarmDaysMask = days, alarmDateEpochDay = if (days == 0) date?.toEpochDay() else null,
                        ringtoneUri = ringtone, vibrationPattern = vibration, volumePercent = volume, gradualVolume = gradual,
                    ),
                )
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            Row {
                if (list.alarmEnabled) TextButton(onClick = { onSave(list.copy(alarmEnabled = false)) }) {
                    Text(stringResource(R.string.remove), color = MaterialTheme.colorScheme.error)
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            }
        },
    )
    if (pickDate) {
        val ps = rememberDatePickerState(
            initialSelectedDateMillis = (date ?: LocalDate.now()).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton({
                    ps.selectedDateMillis?.let { date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                    pickDate = false
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = { TextButton({ pickDate = false }) { Text(stringResource(R.string.cancel)) } },
        ) { DatePicker(ps) }
    }
}

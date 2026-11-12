package ro.tnote.app.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import ro.tnote.app.R
import ro.tnote.app.data.db.CalendarTaskEntity
import ro.tnote.app.data.db.CategoryEntity
import ro.tnote.app.domain.calendar.DayItem
import ro.tnote.app.domain.calendar.Ics
import ro.tnote.app.domain.calendar.Rec
import ro.tnote.app.ui.common.DatePickDialog
import ro.tnote.app.ui.common.Share
import ro.tnote.app.ui.common.TimePickDialog
import ro.tnote.app.ui.common.formatMinute
import ro.tnote.app.ui.common.rememberNotificationPermission
import ro.tnote.app.ui.notes.EditorPalette
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private val ALARM_OFFSETS = listOf(0, 5, 10, 15, 60, 120, 1440, 2880)
private val REC_TYPES = listOf(Rec.NONE, Rec.DAILY, Rec.WEEKLY, Rec.MONTHLY, Rec.YEARLY, Rec.EVERY_N_DAYS)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskEditor(
    initial: CalendarTaskEntity, occurrenceDate: LocalDate, categories: List<CategoryEntity>,
    onSave: (CalendarTaskEntity) -> Unit, onDeleteAll: (Long) -> Unit, onDeleteOne: (Long, LocalDate) -> Unit,
    onAddCategory: (String, Int, (Long) -> Unit) -> Unit, onClose: () -> Unit,
) {
    val ctx = LocalContext.current
    val ensureNotif = rememberNotificationPermission()
    var title by remember { mutableStateOf(initial.title) }
    var desc by remember { mutableStateOf(initial.description) }
    var date by remember { mutableStateOf(LocalDate.ofEpochDay(initial.dateEpochDay)) }
    var allDay by remember { mutableStateOf(initial.allDay) }
    var start by remember { mutableStateOf(initial.startMinute ?: 9 * 60) }
    var end by remember { mutableStateOf(initial.endMinute) }
    var category by remember { mutableStateOf(initial.categoryId) }
    var notify by remember { mutableStateOf(initial.notifyEnabled) }
    var notifyCustom by remember { mutableStateOf(initial.notifyAtMinuteOfDay) }
    var alarm by remember { mutableStateOf(initial.alarmEnabled) }
    var offset by remember { mutableStateOf(initial.alarmOffsetMinutes) }
    var recType by remember { mutableStateOf(initial.recurType) }
    var interval by remember { mutableStateOf(initial.recurInterval.toString()) }
    var days by remember { mutableStateOf(initial.recurDaysMask) }
    var until by remember { mutableStateOf(initial.recurUntilEpochDay?.let { LocalDate.ofEpochDay(it) }) }
    var picker by remember { mutableStateOf<String?>(null) } // date | start | end | notify | until
    var showAddCat by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val dayLabels = stringArrayResource(R.array.weekdays_short)
    val recLabels = stringArrayResource(R.array.recurrence_types)
    val offLabels = stringArrayResource(R.array.alarm_offsets)
    val isNew = initial.id == 0L
    val fmt = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)

    fun build() = initial.copy(
        title = title.trim(), description = desc.trim(),
        dateEpochDay = date.toEpochDay(), allDay = allDay,
        startMinute = if (allDay) null else start,
        endMinute = if (allDay) null else end?.takeIf { it > start },
        categoryId = category, notifyEnabled = notify, notifyAtMinuteOfDay = if (notify) notifyCustom else null,
        alarmEnabled = alarm, alarmOffsetMinutes = offset,
        recurType = recType, recurInterval = interval.toIntOrNull()?.coerceIn(1, 365) ?: 1,
        recurDaysMask = if (recType == Rec.WEEKLY) days else 0,
        recurUntilEpochDay = if (recType == Rec.NONE) null else until?.toEpochDay(),
    )

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
            Text(
                stringResource(if (isNew) R.string.new_task else R.string.edit_task),
                style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f),
            )
            if (!isNew) {
                IconButton({
                    val item = DayItem(build(), occurrenceDate, false)
                    Share.file(ctx, "task.ics", "text/calendar", Ics.forTasks(listOf(item)))
                }) { Icon(Icons.Filled.Share, stringResource(R.string.share_ics)) }
                IconButton({ if (recType == Rec.NONE) confirmDelete = true else confirmDelete = true }) {
                    Icon(Icons.Filled.Delete, stringResource(R.string.delete), tint = MaterialTheme.colorScheme.error)
                }
            }
            TextButton(enabled = title.isNotBlank(), onClick = {
                if (notify || alarm) ensureNotif()
                onSave(build())
            }) { Text(stringResource(R.string.save)) }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.task_title)) }, singleLine = true)
            OutlinedTextField(desc, { desc = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.task_description)) }, minLines = 2)

            OutlinedButton({ picker = "date" }, Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.CalendarMonth, null); Text(date.format(fmt), Modifier.padding(start = 8.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.all_day_task), Modifier.weight(1f)); Switch(allDay, { allDay = it })
            }
            if (!allDay) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ picker = "start" }, Modifier.weight(1f)) { Icon(Icons.Filled.Schedule, null); Text(formatMinute(start), Modifier.padding(start = 8.dp)) }
                OutlinedButton({ picker = "end" }, Modifier.weight(1f)) {
                    Text(end?.let { stringResource(R.string.until_time, formatMinute(it)) } ?: stringResource(R.string.no_end_time))
                }
                if (end != null) TextButton({ end = null }) { Text("✕") }
            }

            Text(stringResource(R.string.category), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(category == null, { category = null }, label = { Text(stringResource(R.string.none)) })
                categories.forEach { c ->
                    FilterChip(
                        category == c.id, { category = c.id }, label = { Text(c.name) },
                        leadingIcon = { Box(Modifier.size(12.dp).clip(CircleShape).background(Color(c.colorArgb))) },
                    )
                }
                AssistChip({ showAddCat = true }, label = { Text(stringResource(R.string.new_category)) }, leadingIcon = { Icon(Icons.Filled.Add, null) })
            }

            Text(stringResource(R.string.repeat), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                REC_TYPES.forEachIndexed { i, t -> FilterChip(recType == t, { recType = t }, label = { Text(recLabels[i]) }) }
            }
            if (recType == Rec.WEEKLY) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                dayLabels.forEachIndexed { i, l -> FilterChip(days and (1 shl i) != 0, { days = days xor (1 shl i) }, label = { Text(l) }) }
            }
            if (recType == Rec.EVERY_N_DAYS) OutlinedTextField(
                interval, { interval = it.filter(Char::isDigit).take(3) }, label = { Text(stringResource(R.string.every_n_days)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true,
            )
            if (recType != Rec.NONE) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ picker = "until" }) {
                    Text(until?.let { stringResource(R.string.until_date, it.format(fmt)) } ?: stringResource(R.string.forever))
                }
                if (until != null) TextButton({ until = null }) { Text(stringResource(R.string.forever)) }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.notification), Modifier.weight(1f)); Switch(notify, { notify = it })
            }
            if (notify) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(notifyCustom == null, { notifyCustom = null }, label = { Text(stringResource(R.string.at_task_time)) })
                FilterChip(
                    notifyCustom != null, { picker = "notify" },
                    label = { Text(notifyCustom?.let { stringResource(R.string.at_custom_time, formatMinute(it)) } ?: stringResource(R.string.at_custom_time_pick)) },
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.alarm), Modifier.weight(1f)); Switch(alarm, { alarm = it })
            }
            if (alarm) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ALARM_OFFSETS.forEachIndexed { i, m -> FilterChip(offset == m, { offset = m }, label = { Text(offLabels[i]) }) }
            }
            Box(Modifier.size(24.dp))
        }
    }

    when (picker) {
        "date" -> DatePickDialog(date, { date = it; picker = null }, { picker = null })
        "until" -> DatePickDialog(until ?: date, { until = it; picker = null }, { picker = null })
        "start" -> TimePickDialog(start, { start = it; picker = null }, { picker = null })
        "end" -> TimePickDialog(end ?: (start + 60).coerceAtMost(1439), { end = it; picker = null }, { picker = null })
        "notify" -> TimePickDialog(notifyCustom ?: 8 * 60, { notifyCustom = it; picker = null }, { picker = null })
    }

    if (showAddCat) {
        var name by remember { mutableStateOf("") }
        var color by remember { mutableStateOf(EditorPalette[5]) }
        AlertDialog(
            onDismissRequest = { showAddCat = false },
            title = { Text(stringResource(R.string.new_category)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(name, { name = it }, singleLine = true, label = { Text(stringResource(R.string.category_name)) })
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        EditorPalette.take(8).forEach { c ->
                            Box(
                                Modifier.size(32.dp).clip(CircleShape).background(Color(c)).clickable { color = c }
                                    .then(if (c == color) Modifier.background(Color.White.copy(alpha = 0.35f)) else Modifier),
                            ) { if (c == color) Text("✓", Modifier.align(Alignment.Center), color = Color.Black) }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    onAddCategory(name, color) { category = it }
                    showAddCat = false
                }) { Text(stringResource(R.string.create)) }
            },
            dismissButton = { TextButton({ showAddCat = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    if (confirmDelete) {
        val recurring = initial.recurType != Rec.NONE
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_task)) },
            text = { Text(stringResource(if (recurring) R.string.delete_recurring_msg else R.string.delete_task_msg)) },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End) {
                    if (recurring) TextButton({ confirmDelete = false; onDeleteOne(initial.id, occurrenceDate) }) { Text(stringResource(R.string.only_this_one)) }
                    TextButton({ confirmDelete = false; onDeleteAll(initial.id) }) {
                        Text(stringResource(if (recurring) R.string.all_occurrences else R.string.delete), color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            dismissButton = { TextButton({ confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

package ro.tnote.app.ui.calendar

import androidx.compose.foundation.clickable
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ro.tnote.app.R
import ro.tnote.app.data.db.CategoryEntity
import ro.tnote.app.domain.calendar.DayItem
import ro.tnote.app.domain.calendar.RoHolidays
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.WeekFields
import java.util.Locale

@Composable
fun ModeBar(mode: Int, onMode: (Int) -> Unit) {
    val tc = ro.tnote.app.ui.theme.T.colors
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, tc.border, androidx.compose.foundation.shape.RoundedCornerShape(14.dp)).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        listOf(R.string.mode_month, R.string.mode_week, R.string.mode_agenda).forEachIndexed { i, r ->
            val sel = mode == i
            Box(
                Modifier.weight(1f).height(34.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                    .background(if (sel) MaterialTheme.colorScheme.surfaceContainerHigh else androidx.compose.ui.graphics.Color.Transparent)
                    .clickable { onMode(i) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(r), fontSize = 13.sp,
                    fontWeight = if (sel) androidx.compose.ui.text.font.FontWeight.SemiBold else androidx.compose.ui.text.font.FontWeight.Normal,
                    color = if (sel) MaterialTheme.colorScheme.onSurface else tc.muted,
                )
            }
        }
    }
}

private val DAY_FMT: DateTimeFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)

@Composable
private fun DayHeader(date: LocalDate, holiday: String?, onClick: () -> Unit, onAdd: (() -> Unit)?) {
    val today = date == LocalDate.now()
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                date.format(DAY_FMT), style = MaterialTheme.typography.titleSmall,
                color = if (today) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
            if (holiday != null) Text(holiday, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        if (onAdd != null) IconButton(onAdd) { Icon(Icons.Filled.Add, stringResource(R.string.new_task)) }
    }
}

/** Saptamana curenta (dupa prima zi a saptamanii din locale) ca lista de zile. */
@Composable
fun WeekView(
    selected: LocalDate, data: CalendarData, categories: List<CategoryEntity>, holidays: Boolean,
    onSelect: (LocalDate) -> Unit, onToggle: (DayItem, Boolean) -> Unit, onOpen: (DayItem) -> Unit, onAdd: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val first = WeekFields.of(Locale.getDefault()).firstDayOfWeek
    val start = selected.minusDays(((selected.dayOfWeek.value - first.value + 7) % 7).toLong())
    val hol = remember(start.year, holidays) { if (holidays) RoHolidays.forYear(start.year) + RoHolidays.forYear(start.year + 1) else emptyMap() }
    Column(modifier) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton({ onSelect(selected.minusWeeks(1)) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.previous_month)) }
            Text(
                stringResource(R.string.week_of, start.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))),
                Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            IconButton({ onSelect(LocalDate.now()) }) { Icon(Icons.Filled.Today, stringResource(R.string.today)) }
            IconButton({ onSelect(selected.plusWeeks(1)) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.next_month)) }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 88.dp)) {
            for (i in 0 until 7) {
                val d = start.plusDays(i.toLong())
                val items = data.on(d)
                item(key = "wh$i") { DayHeader(d, hol[d]?.let { holidayLabel(it) }, onClick = { onSelect(d) }, onAdd = { onAdd(d) }) }
                if (items.isEmpty()) item(key = "we$i") { Box(Modifier.padding(horizontal = 16.dp, vertical = 2.dp)) { Text("—", color = MaterialTheme.colorScheme.onSurfaceVariant) } }
                else items(items.size, key = { "wt$i-${items[it].task.id}" }) { k ->
                    Box(Modifier.padding(horizontal = 12.dp, vertical = 2.dp)) { TaskChip(items[k], categories, onToggle, onOpen) }
                }
            }
        }
    }
}

/** Lista cronologica a taskurilor din urmatoarele 120 de zile. */
@Composable
fun AgendaView(
    data: CalendarData, categories: List<CategoryEntity>, holidays: Boolean,
    onToggle: (DayItem, Boolean) -> Unit, onOpen: (DayItem) -> Unit, modifier: Modifier = Modifier,
) {
    val today = LocalDate.now()
    val days = remember(data) {
        (0 until 120).map { today.plusDays(it.toLong()) }.map { it to data.on(it) }.filter { it.second.isNotEmpty() }
    }
    val hol = remember(today.year, holidays) { if (holidays) RoHolidays.forYear(today.year) + RoHolidays.forYear(today.year + 1) else emptyMap() }
    if (days.isEmpty()) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.agenda_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 88.dp)) {
        days.forEach { (d, items) ->
            item(key = "ah${d.toEpochDay()}") { DayHeader(d, hol[d]?.let { holidayLabel(it) }, onClick = {}, onAdd = null) }
            items(items.size, key = { "at${d.toEpochDay()}-${items[it].task.id}" }) { k ->
                Box(Modifier.padding(horizontal = 12.dp, vertical = 2.dp)) { TaskChip(items[k], categories, onToggle, onOpen) }
            }
        }
    }
}

@Composable
private fun holidayLabel(h: ro.tnote.app.domain.calendar.Holiday): String = holidayName(h)

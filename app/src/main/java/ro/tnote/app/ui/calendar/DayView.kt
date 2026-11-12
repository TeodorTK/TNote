package ro.tnote.app.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ro.tnote.app.R
import ro.tnote.app.data.db.CategoryEntity
import ro.tnote.app.domain.calendar.DayItem
import ro.tnote.app.domain.calendar.Rec
import ro.tnote.app.ui.common.formatMinute
import java.time.LocalDate

/** Axa orelor 00-23; mai multe taskuri pe aceeasi ora; sectiune "toata ziua" sus. */
@Composable
fun DayView(
    date: LocalDate, items: List<DayItem>, categories: List<CategoryEntity>,
    onToggle: (DayItem, Boolean) -> Unit, onOpen: (DayItem) -> Unit, onAddAt: (Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state = rememberLazyListState()
    val allDay = items.filter { it.task.allDay || it.task.startMinute == null }
    val byHour = items.filter { !it.task.allDay && it.task.startMinute != null }.groupBy { it.task.startMinute!! / 60 }
    LaunchedEffect(date) {
        val target = if (date == LocalDate.now()) java.time.LocalTime.now().hour else (byHour.keys.minOrNull() ?: 7)
        state.scrollToItem((target + 1).coerceIn(0, 24), 0)
    }
    LazyColumn(modifier, state = state, contentPadding = PaddingValues(bottom = 88.dp)) {
        item(key = "allday") {
            Row(Modifier.fillMaxWidth().clickable { onAddAt(null) }.padding(vertical = 6.dp), verticalAlignment = Alignment.Top) {
                Text(stringResource(R.string.all_day), Modifier.width(56.dp).padding(start = 8.dp, top = 4.dp), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Column(Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (allDay.isEmpty()) Box(Modifier.heightIn(min = 28.dp))
                    allDay.forEach { TaskChip(it, categories, onToggle, onOpen) }
                }
            }
            HorizontalDivider()
        }
        items(24, key = { "h$it" }) { h ->
            val here = byHour[h].orEmpty()
            Row(Modifier.fillMaxWidth().clickable { onAddAt(h) }.padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
                Text(
                    "%02d:00".format(h), Modifier.width(56.dp).padding(start = 8.dp, top = 4.dp), fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column(Modifier.weight(1f).padding(end = 8.dp).heightIn(min = 40.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    here.forEach { TaskChip(it, categories, onToggle, onOpen) }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
        }
    }
}

@Composable
internal fun TaskChip(item: DayItem, categories: List<CategoryEntity>, onToggle: (DayItem, Boolean) -> Unit, onOpen: (DayItem) -> Unit) {
    val t = item.task
    val color = categories.firstOrNull { it.id == t.categoryId }?.let { Color(it.colorArgb) } ?: MaterialTheme.colorScheme.primary
    Row(
        Modifier.fillMaxWidth().background(color.copy(alpha = 0.18f), MaterialTheme.shapes.small).clickable { onOpen(item) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(4.dp).fillMaxHeight().heightIn(min = 44.dp).background(color, MaterialTheme.shapes.small))
        Checkbox(item.done, { onToggle(item, it) })
        Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
            Text(
                t.title, maxLines = 2, overflow = TextOverflow.Ellipsis,
                textDecoration = if (item.done) TextDecoration.LineThrough else null,
                color = if (item.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
            if (!t.allDay && t.startMinute != null) {
                Text(
                    formatMinute(t.startMinute) + (t.endMinute?.let { " – " + formatMinute(it) } ?: ""),
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (t.recurType != Rec.NONE) Icon(Icons.Filled.Repeat, null, Modifier.padding(end = 4.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        if (t.alarmEnabled) Icon(Icons.Filled.Alarm, null, Modifier.padding(end = 4.dp), tint = MaterialTheme.colorScheme.primary)
        else if (t.notifyEnabled) Icon(Icons.Filled.Notifications, null, Modifier.padding(end = 8.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

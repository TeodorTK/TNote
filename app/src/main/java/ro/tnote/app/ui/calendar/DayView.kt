package ro.tnote.app.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ro.tnote.app.R
import ro.tnote.app.data.db.CategoryEntity
import ro.tnote.app.domain.calendar.DayItem
import ro.tnote.app.domain.calendar.Rec
import ro.tnote.app.ui.common.RoundCheck
import ro.tnote.app.ui.common.formatMinute
import ro.tnote.app.ui.theme.T

/** Lista zilei: coloana orei + card colorat (categoria). Toata ziua apare primul. */
@Composable
fun DayList(
    items: List<DayItem>, categories: List<CategoryEntity>,
    onToggle: (DayItem, Boolean) -> Unit, onOpen: (DayItem) -> Unit, onAdd: () -> Unit,
    bottomPadding: Dp, modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) {
        Box(modifier.clickable(onClick = onAdd).padding(bottom = bottomPadding), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.no_tasks_day), color = T.colors.muted, fontSize = 14.sp)
        }
        return
    }
    LazyColumn(
        modifier, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(items, key = { "${it.task.id}-${it.date}" }) { item ->
            Row(verticalAlignment = Alignment.Top) {
                val t = item.task
                Text(
                    if (t.allDay || t.startMinute == null) stringResource(R.string.all_day_short) else formatMinute(t.startMinute),
                    Modifier.width(52.dp).padding(top = 14.dp), fontSize = 12.sp, color = T.colors.faint,
                )
                Box(Modifier.weight(1f)) { TaskChip(item, categories, onToggle, onOpen) }
            }
        }
    }
}

/** Card de task (folosit in zi, saptamana si agenda). */
@Composable
internal fun TaskChip(item: DayItem, categories: List<CategoryEntity>, onToggle: (DayItem, Boolean) -> Unit, onOpen: (DayItem) -> Unit) {
    val t = item.task
    val cat = categories.firstOrNull { it.id == t.categoryId }
    val color = cat?.let { Color(it.colorArgb) } ?: MaterialTheme.colorScheme.primary
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(if (item.done) MaterialTheme.colorScheme.surfaceVariant else color.copy(alpha = 0.13f))
            .clickable { onOpen(item) }.padding(start = 10.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(4.dp).heightIn(min = 36.dp).fillMaxHeight().clip(RoundedCornerShape(2.dp)).background(if (item.done) T.colors.faint else color))
        Column(Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                t.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis,
                textDecoration = if (item.done) TextDecoration.LineThrough else null,
                color = if (item.done) T.colors.faint else MaterialTheme.colorScheme.onSurface,
            )
            val sub = buildList {
                if (!t.allDay && t.startMinute != null) add(formatMinute(t.startMinute) + (t.endMinute?.let { " – " + formatMinute(it) } ?: ""))
                if (cat != null) add(cat.name)
            }.joinToString(" · ")
            if (sub.isNotEmpty()) Text(sub, fontSize = 12.sp, color = T.colors.muted)
        }
        if (t.recurType != Rec.NONE) Icon(Icons.Filled.Repeat, null, Modifier.size(16.dp), tint = T.colors.muted)
        if (t.alarmEnabled) Icon(Icons.Filled.Alarm, null, Modifier.padding(start = 4.dp).size(16.dp), tint = MaterialTheme.colorScheme.primary)
        else if (t.notifyEnabled) Icon(Icons.Filled.Notifications, null, Modifier.padding(start = 4.dp).size(16.dp), tint = T.colors.muted)
        RoundCheck(item.done, 20.dp) { onToggle(item, !item.done) }
    }
}

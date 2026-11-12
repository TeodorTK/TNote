package ro.tnote.app.ui.calendar

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ro.tnote.app.domain.calendar.Holiday
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

const val PAGER_BASE = 1200

fun monthForPage(page: Int): YearMonth = YearMonth.now().plusMonths((page - PAGER_BASE).toLong())
fun pageForMonth(m: YearMonth): Int = PAGER_BASE + java.time.temporal.ChronoUnit.MONTHS.between(YearMonth.now(), m).toInt()

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MonthPager(
    state: PagerState, data: CalendarData, selected: LocalDate, holidays: Boolean,
    onSelect: (LocalDate) -> Unit, modifier: Modifier = Modifier,
) {
    HorizontalPager(state, modifier = modifier, beyondViewportPageCount = 0) { page ->
        MonthGrid(monthForPage(page), data, selected, holidays, onSelect)
    }
}

@Composable
fun WeekdayHeader() {
    val first = WeekFields.of(Locale.getDefault()).firstDayOfWeek
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        for (i in 0 until 7) {
            Text(
                first.plus(i.toLong()).getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                Modifier.weight(1f), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 1,
            )
        }
    }
}

@Composable
private fun MonthGrid(month: YearMonth, data: CalendarData, selected: LocalDate, holidays: Boolean, onSelect: (LocalDate) -> Unit) {
    val first = WeekFields.of(Locale.getDefault()).firstDayOfWeek
    val firstOfMonth = month.atDay(1)
    val offset = (firstOfMonth.dayOfWeek.value - first.value + 7) % 7
    val gridStart = firstOfMonth.minusDays(offset.toLong())
    val today = LocalDate.now()
    val hol = remember(month.year, holidays) {
        if (holidays) buildMap { for (y in month.year - 1..month.year + 1) putAll(ro.tnote.app.domain.calendar.RoHolidays.forYear(y)) }
        else emptyMap<LocalDate, Holiday>()
    }
    val counts = remember(data, month) {
        (0 until 42).associate { i -> val d = gridStart.plusDays(i.toLong()); d to data.on(d) }
    }
    Column(Modifier.padding(horizontal = 8.dp)) {
        for (row in 0 until 6) {
            Row(Modifier.fillMaxWidth()) {
                for (col in 0 until 7) {
                    val d = gridStart.plusDays((row * 7 + col).toLong())
                    val items = counts[d].orEmpty()
                    val inMonth = d.month == month.month
                    val isSel = d == selected
                    val isHol = d in hol || d.dayOfWeek == DayOfWeek.SUNDAY && holidays
                    Box(
                        Modifier.weight(1f).height(48.dp).padding(2.dp).clip(MaterialTheme.shapes.small)
                            .background(if (isSel) MaterialTheme.colorScheme.primaryContainer else androidx.compose.ui.graphics.Color.Transparent)
                            .then(if (d == today) Modifier.border(1.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.small) else Modifier)
                            .clickable { onSelect(d) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "${d.dayOfMonth}", fontSize = 15.sp,
                                fontWeight = if (isSel || d == today) FontWeight.Bold else FontWeight.Normal,
                                color = when {
                                    !inMonth -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                    d in hol -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.onSurface
                                },
                            )
                            if (items.isNotEmpty()) {
                                val pending = items.count { !it.done }
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(top = 2.dp)) {
                                    if (items.size <= 3) repeat(items.size) { k ->
                                        Box(Modifier.size(5.dp).clip(CircleShape).background(
                                            if (items[k].done) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f) else MaterialTheme.colorScheme.primary,
                                        ))
                                    } else Text("$pending/${items.size}", fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

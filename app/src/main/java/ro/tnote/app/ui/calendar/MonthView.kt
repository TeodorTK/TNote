package ro.tnote.app.ui.calendar

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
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
    categories: List<ro.tnote.app.data.db.CategoryEntity>,
    onSelect: (LocalDate) -> Unit, modifier: Modifier = Modifier,
) {
    HorizontalPager(state, modifier = modifier, beyondViewportPageCount = 0) { page ->
        MonthGrid(monthForPage(page), data, selected, holidays, categories, onSelect)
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
private fun MonthGrid(
    month: YearMonth, data: CalendarData, selected: LocalDate, holidays: Boolean,
    categories: List<ro.tnote.app.data.db.CategoryEntity>, onSelect: (LocalDate) -> Unit,
) {
    val first = WeekFields.of(Locale.getDefault()).firstDayOfWeek
    val firstOfMonth = month.atDay(1)
    val offset = (firstOfMonth.dayOfWeek.value - first.value + 7) % 7
    val gridStart = firstOfMonth.minusDays(offset.toLong())
    val today = LocalDate.now()
    val tc = ro.tnote.app.ui.theme.T.colors
    val accent = MaterialTheme.colorScheme.primary
    val hol = remember(month.year, holidays) {
        if (holidays) buildMap { for (y in month.year - 1..month.year + 1) putAll(ro.tnote.app.domain.calendar.RoHolidays.forYear(y)) }
        else emptyMap<LocalDate, Holiday>()
    }
    val days = remember(data, month) {
        (0 until 42).associate { i -> val d = gridStart.plusDays(i.toLong()); d to data.on(d) }
    }
    val rows = if ((offset + month.lengthOfMonth()) > 35) 6 else 5
    Column(Modifier.padding(horizontal = 12.dp)) {
        for (row in 0 until rows) {
            Row(Modifier.fillMaxWidth()) {
                for (col in 0 until 7) {
                    val d = gridStart.plusDays((row * 7 + col).toLong())
                    val items = days[d].orEmpty()
                    val inMonth = d.month == month.month
                    val isSel = d == selected
                    val pending = items.count { !it.done }
                    Box(
                        Modifier.weight(1f).height(46.dp).padding(3.dp).clip(RoundedCornerShape(14.dp))
                            .background(if (isSel) accent else androidx.compose.ui.graphics.Color.Transparent)
                            .then(if (d == today && !isSel) Modifier.border(1.5.dp, accent, RoundedCornerShape(14.dp)) else Modifier)
                            .clickable { onSelect(d) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "${d.dayOfMonth}", fontSize = 15.sp,
                                fontWeight = if (isSel || d == today) FontWeight.Bold else FontWeight.Normal,
                                color = when {
                                    isSel -> tc.onAccent
                                    !inMonth -> tc.faint.copy(alpha = 0.45f)
                                    d in hol -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.onSurface
                                },
                            )
                            if (items.isNotEmpty() && inMonth) {
                                if (isSel) Text("$pending", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = tc.onAccent)
                                else Row(horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(top = 2.dp)) {
                                    items.take(3).forEach { it2 ->
                                        val c = categories.firstOrNull { c -> c.id == it2.task.categoryId }?.let { c -> androidx.compose.ui.graphics.Color(c.colorArgb) } ?: accent
                                        Box(Modifier.size(5.dp).clip(CircleShape).background(if (it2.done) tc.faint.copy(alpha = 0.5f) else c))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

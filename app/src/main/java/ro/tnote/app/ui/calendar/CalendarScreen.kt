package ro.tnote.app.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.sp


import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import kotlinx.coroutines.launch
import ro.tnote.app.R
import ro.tnote.app.alarm.DeepLink
import ro.tnote.app.domain.calendar.Ics
import ro.tnote.app.domain.calendar.RoHolidays
import ro.tnote.app.ui.common.Share
import ro.tnote.app.ui.common.formatMinute
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CalendarScreen(twoPane: Boolean) {
    val vm: CalendarViewModel = hiltViewModel()
    val ctx = LocalContext.current
    val data by vm.data.collectAsState()
    val selected by vm.selected.collectAsState()
    val categories by vm.categories.collectAsState()
    val editing by vm.editing.collectAsState()
    val editingDate by vm.editingDate.collectAsState()
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val pager = rememberPagerState(initialPage = pageForMonth(YearMonth.from(selected)), pageCount = { PAGER_BASE * 2 })
    var monthPicker by remember { mutableStateOf(false) }
    var mode by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(0) }
    val showHolidays = remember { Locale.getDefault().language == "ro" }

    // sincronizeaza pager-ul cu ziua aleasa din exterior (deep link, "azi")
    LaunchedEffect(selected) {
        val target = pageForMonth(YearMonth.from(selected))
        if (pager.currentPage != target) pager.animateScrollToPage(target)
    }
    val link by DeepLink.target.collectAsState()
    LaunchedEffect(link) {
        link?.takeIf { it.type == DeepLink.TYPE_CAL }?.let { vm.jumpToTask(it.id); DeepLink.consume() }
        link?.takeIf { it.type == DeepLink.TYPE_NEW_TASK }?.let { vm.newTask(LocalDate.now()); DeepLink.consume() }
        link?.takeIf { it.type == DeepLink.TYPE_DAY }?.let { vm.select(LocalDate.ofEpochDay(it.id)); DeepLink.consume() }
    }

    val task = editing
    LaunchedEffect(task != null) { ro.tnote.app.ui.common.Chrome.hideNav = task != null }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { ro.tnote.app.ui.common.Chrome.hideNav = false } }
    if (task != null) {
        BackHandler { vm.closeEditor() }
        TaskEditor(
            initial = task, occurrenceDate = editingDate ?: selected, categories = categories,
            onSave = vm::save, onDeleteAll = vm::deleteAll, onDeleteOne = vm::deleteOccurrence,
            onAddCategory = vm::addCategory, onClose = vm::closeEditor,
        )
        return
    }

    val month = monthForPage(pager.currentPage)
    val items = remember(data, selected) { data.on(selected) }
    val holiday = remember(selected, showHolidays) { if (showHolidays) RoHolidays.forYear(selected.year)[selected] else null }

    val navInset = ro.tnote.app.ui.navigation.LocalNavInset.current
    val tc = ro.tnote.app.ui.theme.T.colors

    val header: @Composable () -> Unit = {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable { monthPicker = true }, verticalAlignment = Alignment.Bottom) {
                Text(
                    month.month.getDisplayName(TextStyle.FULL_STANDALONE, Locale.getDefault()).replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.headlineMedium, maxLines = 1,
                )
                Text(" ${month.year}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Medium, color = tc.faint)
            }
            ro.tnote.app.ui.common.SquareIconButton(Icons.Filled.Today, stringResource(R.string.today), size = 40.dp) { vm.select(LocalDate.now()) }
            if (mode == 0) {
                ro.tnote.app.ui.common.SquareIconButton(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.previous_month), size = 40.dp) {
                    scope.launch { pager.animateScrollToPage(pager.currentPage - 1) }
                }
                ro.tnote.app.ui.common.SquareIconButton(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.next_month), size = 40.dp) {
                    scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                }
            }
        }
    }

    val monthPart: @Composable (Modifier) -> Unit = { m ->
        Column(m.padding(top = 6.dp)) {
            WeekdayHeader()
            MonthPager(pager, data, selected, showHolidays, categories, vm::select)
        }
    }

    val dayPart: @Composable (Modifier) -> Unit = { m ->
        Column(
            m.clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(tc.sheet)
                .border(1.dp, tc.divider, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)),
        ) {
            var menu by remember { mutableStateOf(false) }
            Box(Modifier.padding(top = 10.dp).align(Alignment.CenterHorizontally).width(36.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(tc.border))
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    val isToday = selected == LocalDate.now()
                    val dayName = selected.format(DateTimeFormatter.ofPattern("EEEE d"))
                    Text(
                        if (isToday) stringResource(R.string.today) + " · " + dayName else selected.format(DateTimeFormatter.ofPattern("EEEE, d MMMM")).replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.titleMedium, fontSize = 17.sp,
                    )
                    holiday?.let { Text(holidayName(it), fontSize = 12.sp, color = MaterialTheme.colorScheme.error) }
                }
                Text(stringResource(R.string.tasks_count, items.size), fontSize = 13.sp, color = tc.muted)
                Box {
                    IconButton({ menu = true }) { Icon(Icons.Filled.MoreVert, null, tint = tc.muted) }
                    DropdownMenu(menu, { menu = false }) {
                        DropdownMenuItem({ Text(stringResource(R.string.copy_day)) }, {
                            menu = false; Share.copy(ctx, "TNote", dayText(selected, items))
                            Toast.makeText(ctx, ctx.getString(R.string.copied), Toast.LENGTH_SHORT).show()
                        }, leadingIcon = { Icon(Icons.Filled.ContentCopy, null) })
                        DropdownMenuItem({ Text(stringResource(R.string.share_day)) }, { menu = false; Share.text(ctx, dayText(selected, items)) }, leadingIcon = { Icon(Icons.Filled.Share, null) })
                        DropdownMenuItem({ Text(stringResource(R.string.share_ics)) }, {
                            menu = false; Share.file(ctx, "tnote-$selected.ics", "text/calendar", Ics.forTasks(items))
                        }, leadingIcon = { Icon(Icons.Filled.Share, null) })
                    }
                }
            }
            DayList(
                items, categories, onToggle = vm::setDone, onOpen = vm::edit, onAdd = { vm.newTask(selected) },
                bottomPadding = if (twoPane) 88.dp else navInset + 72.dp, modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        }
    }

    Column(Modifier.fillMaxSize()) {
        header()
        ModeBar(mode) { mode = it }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (mode == 1) WeekView(
                selected, data, categories, showHolidays, vm::select, vm::setDone, vm::edit, { vm.newTask(it) },
                Modifier.fillMaxSize().padding(bottom = if (twoPane) 0.dp else navInset),
            ) else if (mode == 2) AgendaView(data, categories, showHolidays, vm::setDone, vm::edit, Modifier.fillMaxSize().padding(bottom = if (twoPane) 0.dp else navInset))
            else if (twoPane) Row(Modifier.fillMaxSize()) {
                monthPart(Modifier.width(420.dp).fillMaxHeight().padding(horizontal = 8.dp))
                dayPart(Modifier.weight(1f).fillMaxHeight().padding(top = 8.dp, end = 8.dp))
            } else Column(Modifier.fillMaxSize()) {
                monthPart(Modifier.fillMaxWidth())
                dayPart(Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp))
            }
            FloatingActionButton(
                onClick = { vm.newTask(selected) },
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = (if (twoPane) 0.dp else navInset) + 16.dp),
                containerColor = MaterialTheme.colorScheme.primary, contentColor = tc.onAccent, shape = RoundedCornerShape(18.dp),
            ) { Icon(Icons.Filled.Add, stringResource(R.string.new_task)) }
        }
    }

    if (monthPicker) {
        var year by remember { mutableStateOf(month.year) }
        AlertDialog(
            onDismissRequest = { monthPicker = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton({ year-- }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, null) }
                    Text("$year", Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    IconButton({ year++ }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null) }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (r in 0 until 4) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (c in 0 until 3) {
                            val m = r * 3 + c + 1
                            FilterChip(
                                selected = year == month.year && m == month.monthValue,
                                onClick = {
                                    val target = YearMonth.of(year, m)
                                    scope.launch { pager.scrollToPage(pageForMonth(target)) }
                                    vm.select(target.atDay(minOf(selected.dayOfMonth, target.lengthOfMonth())))
                                    monthPicker = false
                                },
                                label = { Text(java.time.Month.of(m).getDisplayName(TextStyle.SHORT_STANDALONE, Locale.getDefault()), maxLines = 1) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton({ monthPicker = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
internal fun holidayName(h: ro.tnote.app.domain.calendar.Holiday): String = stringResource(
    when (h) {
        ro.tnote.app.domain.calendar.Holiday.NEW_YEAR -> R.string.hol_new_year
        ro.tnote.app.domain.calendar.Holiday.BAPTISM -> R.string.hol_baptism
        ro.tnote.app.domain.calendar.Holiday.JOHN -> R.string.hol_john
        ro.tnote.app.domain.calendar.Holiday.UNIRII -> R.string.hol_unirii
        ro.tnote.app.domain.calendar.Holiday.GOOD_FRIDAY -> R.string.hol_good_friday
        ro.tnote.app.domain.calendar.Holiday.EASTER -> R.string.hol_easter
        ro.tnote.app.domain.calendar.Holiday.EASTER_MON -> R.string.hol_easter_mon
        ro.tnote.app.domain.calendar.Holiday.LABOUR -> R.string.hol_labour
        ro.tnote.app.domain.calendar.Holiday.PENTECOST -> R.string.hol_pentecost
        ro.tnote.app.domain.calendar.Holiday.PENTECOST_MON -> R.string.hol_pentecost_mon
        ro.tnote.app.domain.calendar.Holiday.CHILDREN -> R.string.hol_children
        ro.tnote.app.domain.calendar.Holiday.ASSUMPTION -> R.string.hol_assumption
        ro.tnote.app.domain.calendar.Holiday.ANDREW -> R.string.hol_andrew
        ro.tnote.app.domain.calendar.Holiday.NATIONAL -> R.string.hol_national
        ro.tnote.app.domain.calendar.Holiday.CHRISTMAS -> R.string.hol_christmas
    },
)

private fun dayText(date: LocalDate, items: List<ro.tnote.app.domain.calendar.DayItem>): String {
    val sb = StringBuilder(date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL))).append('\n')
    for (i in items) {
        val t = i.task
        val time = if (t.allDay || t.startMinute == null) "" else formatMinute(t.startMinute) + (t.endMinute?.let { "–" + formatMinute(it) } ?: "") + " "
        sb.append(if (i.done) "[x] " else "[ ] ").append(time).append(t.title).append('\n')
    }
    return sb.toString().trimEnd()
}

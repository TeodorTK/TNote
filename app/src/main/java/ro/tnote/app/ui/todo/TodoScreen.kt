package ro.tnote.app.ui.todo

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.FormatIndentDecrease
import androidx.compose.material.icons.automirrored.filled.FormatIndentIncrease
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import ro.tnote.app.ui.theme.T


import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.imePadding
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ChecklistRtl
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatIndentDecrease
import androidx.compose.material.icons.filled.FormatIndentIncrease
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import ro.tnote.app.R
import ro.tnote.app.alarm.DeepLink
import ro.tnote.app.data.db.TodoItemEntity
import ro.tnote.app.data.db.TodoListSummary
import ro.tnote.app.ui.common.ReminderDialog
import ro.tnote.app.ui.common.Share
import ro.tnote.app.ui.common.formatDateTime
import ro.tnote.app.ui.common.rememberNotificationPermission

@Composable
fun TodoScreen(twoPane: Boolean) {
    val vm: TodoViewModel = hiltViewModel()
    var openId by rememberSaveable { mutableStateOf<Long?>(null) }
    var creating by remember { mutableStateOf(false) }

    LaunchedEffect(openId) { vm.open(openId) }
    val link by DeepLink.target.collectAsState()
    LaunchedEffect(link) {
        link?.takeIf { it.type == DeepLink.TYPE_TODO }?.let { openId = it.id; DeepLink.consume() }
        link?.takeIf { it.type == DeepLink.TYPE_NEW_LIST }?.let { creating = true; DeepLink.consume() }
    }

    val hideNav = !twoPane && openId != null
    LaunchedEffect(hideNav) { ro.tnote.app.ui.common.Chrome.hideNav = hideNav }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { ro.tnote.app.ui.common.Chrome.hideNav = false } }

    val list: @Composable (Modifier) -> Unit = { m ->
        TodoLists(vm, m, selected = if (twoPane) openId else null, onOpen = { openId = it }, onNew = { creating = true })
    }
    if (twoPane) {
        Row(Modifier.fillMaxSize()) {
            list(Modifier.width(340.dp).fillMaxSize())
            VerticalDivider()
            Box(Modifier.weight(1f).fillMaxSize()) {
                if (openId != null) TodoDetail(vm, showBack = false, onBack = { openId = null })
                else Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.pick_a_list), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    } else if (openId != null) {
        BackHandler { openId = null }
        TodoDetail(vm, showBack = true, onBack = { openId = null })
    } else list(Modifier.fillMaxSize())

    if (creating) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { creating = false },
            title = { Text(stringResource(R.string.new_list)) },
            text = {
                OutlinedTextField(name, { name = it }, singleLine = true, placeholder = { Text(stringResource(R.string.list_name)) })
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    vm.createList(name) { openId = it }
                    creating = false
                }) { Text(stringResource(R.string.create)) }
            },
            dismissButton = { TextButton({ creating = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun TodoLists(vm: TodoViewModel, modifier: Modifier, selected: Long?, onOpen: (Long) -> Unit, onNew: () -> Unit) {
    val lists by vm.lists.collectAsState()
    val navInset = ro.tnote.app.ui.navigation.LocalNavInset.current
    Box(modifier) {
        Column(Modifier.fillMaxSize()) {
            ro.tnote.app.ui.common.ScreenHeader(
                stringResource(R.string.tab_todo),
                lists?.let { l -> stringResource(R.string.todo_lists_count, l.size) },
            )
            val items = lists
            when {
                items == null -> {}
                items.isEmpty() -> Box(Modifier.fillMaxSize().padding(bottom = navInset), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.placeholder_todo), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                else -> LazyColumn(
                    Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = navInset + 80.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(items, key = { it.id }) { l -> ListCard(l, l.id == selected) { onOpen(l.id) } }
                }
            }
        }
        ExtendedFloatingActionButton(
            onClick = onNew, modifier = Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = navInset + 8.dp),
            containerColor = MaterialTheme.colorScheme.primary, contentColor = T.colors.onAccent,
            shape = RoundedCornerShape(18.dp),
            icon = { Icon(Icons.Filled.Add, null) }, text = { Text(stringResource(R.string.new_list), fontWeight = FontWeight.SemiBold) },
        )
    }
}

@Composable
private fun ListCard(l: TodoListSummary, selected: Boolean, onClick: () -> Unit) {
    ro.tnote.app.ui.common.TCard(Modifier.fillMaxWidth(), selected = selected, onClick = onClick) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(l.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(stringResource(R.string.done_of, l.doneCount, l.total), fontSize = 13.sp, color = T.colors.muted)
                if (l.reminderAt != null || l.alarmEnabled) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                    l.reminderAt?.let {
                        ro.tnote.app.ui.common.Tag(
                            ro.tnote.app.ui.common.reminderLabel(it),
                            if (it < System.currentTimeMillis()) T.colors.danger else T.colors.reminder, icon = Icons.Filled.NotificationsActive,
                        )
                    }
                    if (l.alarmEnabled) ro.tnote.app.ui.common.Tag(
                        "%02d:%02d".format(l.alarmHour, l.alarmMinute) + " · " + daysLabel(l.alarmDaysMask),
                        MaterialTheme.colorScheme.primary, icon = Icons.Filled.Alarm,
                    )
                }
            }
            if (l.total > 0) ro.tnote.app.ui.common.ProgressRing(l.doneCount.toFloat() / l.total, 52.dp, 5.dp)
        }
    }
}

@Composable
private fun daysLabel(mask: Int): String {
    val d = androidx.compose.ui.res.stringArrayResource(R.array.weekdays_short)
    return when (mask) {
        0 -> stringResource(R.string.once)
        127 -> stringResource(R.string.daily)
        31 -> d[0] + "–" + d[4]
        96 -> d[5] + "–" + d[6]
        else -> d.filterIndexed { i, _ -> mask and (1 shl i) != 0 }.joinToString(", ")
    }
}

@Composable
private fun TodoDetail(vm: TodoViewModel, showBack: Boolean, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val list by vm.list.collectAsState()
    val rows by vm.rows.collectAsState()
    val appSettings by vm.settings.collectAsState()
    val ensureNotif = rememberNotificationPermission()
    var menu by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf<String?>(null) }
    var showDone by rememberSaveable { mutableStateOf(true) }
    val l = list
    if (l == null) { Box(Modifier.fillMaxSize()); return }

    // grupuri: un parinte + copiii lui raman impreuna
    val groups = remember(rows) {
        val out = ArrayList<List<TodoRow>>()
        for (r in rows) if (!r.child || out.isEmpty()) out += listOf(r) else out[out.lastIndex] = out.last() + r
        out
    }
    val active = groups.filter { !it.first().item.done }
    val done = groups.filter { it.first().item.done }
    val total = rows.size
    val doneCount = rows.count { it.item.done }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (showBack) IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
            Box(Modifier.weight(1f))
            if (l.alarmEnabled) Row(
                Modifier.clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                    .clickable { ensureNotif(); dialog = "alarm" }.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Filled.Alarm, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                Text("%02d:%02d".format(l.alarmHour, l.alarmMinute) + " · " + daysLabel(l.alarmDaysMask), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
            } else IconButton({ ensureNotif(); dialog = "alarm" }) { Icon(Icons.Filled.Alarm, stringResource(R.string.alarm), tint = T.colors.muted) }
            IconButton({ ensureNotif(); dialog = "reminder" }) {
                Icon(
                    Icons.Filled.NotificationsActive, stringResource(R.string.reminder),
                    tint = l.reminderAt?.let { if (it < System.currentTimeMillis()) T.colors.danger else T.colors.reminder } ?: T.colors.muted,
                )
            }
            Box {
                IconButton({ menu = true }) { Icon(Icons.Filled.MoreVert, null) }
                DropdownMenu(menu, { menu = false }) {
                    DropdownMenuItem({ Text(stringResource(R.string.rename)) }, { menu = false; dialog = "rename" }, leadingIcon = { Icon(Icons.Filled.Edit, null) })
                    DropdownMenuItem({ Text(stringResource(R.string.clear_done)) }, { menu = false; vm.clearDone() }, leadingIcon = { Icon(Icons.Filled.DeleteSweep, null) })
                    DropdownMenuItem({ Text(stringResource(R.string.copy_markdown)) }, {
                        menu = false; Share.copy(ctx, "TNote", vm.export(true)); Toast.makeText(ctx, ctx.getString(R.string.copied), Toast.LENGTH_SHORT).show()
                    }, leadingIcon = { Icon(Icons.Filled.ContentCopy, null) })
                    DropdownMenuItem({ Text(stringResource(R.string.share_text)) }, { menu = false; Share.text(ctx, vm.export(false)) }, leadingIcon = { Icon(Icons.Filled.Share, null) })
                    DropdownMenuItem({ Text(stringResource(R.string.share_md_file)) }, {
                        menu = false; Share.file(ctx, l.name.replace(Regex("[^\\p{L}\\p{N}_-]+"), "_").take(40) + ".md", "text/markdown", vm.export(true))
                    }, leadingIcon = { Icon(Icons.Filled.Share, null) })
                    HorizontalDivider()
                    DropdownMenuItem(
                        { Text(stringResource(R.string.delete_list), color = MaterialTheme.colorScheme.error) },
                        { menu = false; dialog = "delete" },
                        leadingIcon = { Icon(Icons.Filled.Delete, null, tint = MaterialTheme.colorScheme.error) },
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(l.name, style = MaterialTheme.typography.headlineMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(stringResource(R.string.done_of, doneCount, total), fontSize = 14.sp, color = T.colors.muted)
                l.reminderAt?.let { Text(stringResource(R.string.reminder_at, formatDateTime(it)), fontSize = 12.sp, color = T.colors.faint) }
            }
            if (total > 0) ro.tnote.app.ui.common.ProgressRing(doneCount.toFloat() / total)
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
            val flat = active.flatten()
            itemsIndexed(flat, key = { _, r -> r.item.id }) { i, r ->
                GroupRow(r, vm, first = i == 0, last = i == flat.lastIndex, dim = false)
            }
            if (done.isNotEmpty()) {
                item(key = "done_header") {
                    Row(
                        Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(10.dp)).clickable { showDone = !showDone }.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(if (showDone) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null, Modifier.size(18.dp), tint = T.colors.muted)
                        Text(
                            stringResource(R.string.done_section, done.sumOf { it.size }).uppercase(), Modifier.padding(start = 6.dp),
                            fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp, color = T.colors.muted,
                        )
                    }
                }
                if (showDone) {
                    val flatDone = done.flatten()
                    itemsIndexed(flatDone, key = { _, r -> r.item.id }) { i, r ->
                        GroupRow(r, vm, first = i == 0, last = i == flatDone.lastIndex, dim = true)
                    }
                }
            }
        }
        AddItemBar(vm)
    }

    when (dialog) {
        "reminder" -> ReminderDialog(
            initial = l.reminderAt,
            onSave = { vm.setReminder(it); dialog = null },
            onRemove = if (l.reminderAt != null) ({ vm.setReminder(null); dialog = null }) else null,
            onDismiss = { dialog = null },
        )
        "alarm" -> AlarmDialog(l, appSettings.defaultRingtone, appSettings.defaultVibration, onSave = { vm.saveAlarm(it); dialog = null }, onDismiss = { dialog = null })
        "rename" -> {
            var name by remember { mutableStateOf(l.name) }
            AlertDialog(
                onDismissRequest = { dialog = null },
                title = { Text(stringResource(R.string.rename)) },
                text = { OutlinedTextField(name, { name = it }, singleLine = true) },
                confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { vm.rename(name); dialog = null }) { Text(stringResource(R.string.save)) } },
                dismissButton = { TextButton({ dialog = null }) { Text(stringResource(R.string.cancel)) } },
            )
        }
        "delete" -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text(stringResource(R.string.delete_list)) },
            text = { Text(stringResource(R.string.delete_list_msg)) },
            confirmButton = { TextButton({ dialog = null; vm.deleteList(onBack) }) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton({ dialog = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** Rand dintr-un grup cu colturi rotunjite doar la capete (arata ca un singur card). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GroupRow(r: TodoRow, vm: TodoViewModel, first: Boolean, last: Boolean, dim: Boolean) {
    val item = r.item
    val radius = 18.dp
    val shape = RoundedCornerShape(
        topStart = if (first) radius else 0.dp, topEnd = if (first) radius else 0.dp,
        bottomStart = if (last) radius else 0.dp, bottomEnd = if (last) radius else 0.dp,
    )
    var text by remember(item.id, item.text) { mutableStateOf(item.text) }
    var menu by remember { mutableStateOf(false) }
    val bg = if (dim) T.colors.sheet else MaterialTheme.colorScheme.surfaceVariant
    Column(Modifier.fillMaxWidth().clip(shape).background(bg)) {
        if (!first) Box(Modifier.padding(start = if (r.child) 88.dp else 56.dp).fillMaxWidth().height(1.dp).background(T.colors.divider))
        Box {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(start = if (r.child) 32.dp else 4.dp, end = 4.dp)
                    .combinedClickable(onClick = {}, onLongClick = { menu = true }),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ro.tnote.app.ui.common.RoundCheck(item.done, if (r.child) 18.dp else 22.dp) { vm.setDone(item, !item.done) }
                BasicTextField(
                    value = text, onValueChange = { text = it },
                    textStyle = TextStyle(
                        fontSize = if (r.child) 15.sp else 16.sp,
                        color = if (item.done) T.colors.faint else MaterialTheme.colorScheme.onSurface,
                        textDecoration = if (item.done) TextDecoration.LineThrough else null,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { vm.setText(item, text) }),
                    modifier = Modifier.weight(1f).padding(vertical = 12.dp).onFocusChanged { if (!it.isFocused) vm.setText(item, text) },
                )
                IconButton({ menu = true }) { Icon(Icons.Filled.MoreVert, null, tint = T.colors.faint) }
            }
            DropdownMenu(menu, { menu = false }) {
                DropdownMenuItem({ Text(stringResource(R.string.move_up)) }, { vm.move(item, -1) }, leadingIcon = { Icon(Icons.Filled.ArrowUpward, null) })
                DropdownMenuItem({ Text(stringResource(R.string.move_down)) }, { vm.move(item, 1) }, leadingIcon = { Icon(Icons.Filled.ArrowDownward, null) })
                if (!r.child) DropdownMenuItem({ Text(stringResource(R.string.make_subtask)) }, { menu = false; vm.indent(item) }, leadingIcon = { Icon(Icons.AutoMirrored.Filled.FormatIndentIncrease, null) })
                else DropdownMenuItem({ Text(stringResource(R.string.make_task)) }, { menu = false; vm.outdent(item) }, leadingIcon = { Icon(Icons.AutoMirrored.Filled.FormatIndentDecrease, null) })
                DropdownMenuItem(
                    { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) },
                    { menu = false; vm.deleteItem(item) },
                    leadingIcon = { Icon(Icons.Filled.Close, null, tint = MaterialTheme.colorScheme.error) },
                )
            }
        }
    }
}

@Composable
private fun AddItemBar(vm: TodoViewModel) {
    var text by remember { mutableStateOf("") }
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier.fillMaxWidth().imePadding().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp)
            .height(56.dp).clip(shape).background(MaterialTheme.colorScheme.surfaceVariant).border(1.dp, T.colors.border, shape)
            .padding(start = 16.dp, end = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Add, null, Modifier.size(20.dp), tint = T.colors.faint)
        Box(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            if (text.isEmpty()) Text(stringResource(R.string.add_task), color = T.colors.muted, fontSize = 16.sp)
            BasicTextField(
                text, { text = it }, singleLine = true,
                textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { vm.addItem(text); text = "" }),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Box(
            Modifier.size(42.dp).clip(RoundedCornerShape(14.dp))
                .background(if (text.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh)
                .clickable(enabled = text.isNotBlank()) { vm.addItem(text); text = "" },
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.AutoMirrored.Filled.ArrowForward, stringResource(R.string.add_task), tint = if (text.isNotBlank()) T.colors.onAccent else T.colors.faint) }
    }
}

package ro.tnote.app.ui.todo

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
    Box(modifier) {
        val items = lists
        when {
            items == null -> {}
            items.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.placeholder_todo), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            else -> LazyColumn(
                Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp, 12.dp, 12.dp, 88.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(items, key = { it.id }) { l -> ListCard(l, l.id == selected) { onOpen(l.id) } }
            }
        }
        FloatingActionButton(
            onClick = onNew, modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            containerColor = MaterialTheme.colorScheme.primary,
        ) { Icon(Icons.Filled.Add, stringResource(R.string.new_list)) }
    }
}

@Composable
private fun ListCard(l: TodoListSummary, selected: Boolean, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(l.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                l.reminderAt?.let {
                    val expired = it < System.currentTimeMillis()
                    Icon(Icons.Filled.NotificationsActive, null, Modifier.padding(start = 6.dp),
                        tint = if (expired) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                }
                if (l.alarmEnabled) Icon(Icons.Filled.Alarm, null, Modifier.padding(start = 6.dp), tint = MaterialTheme.colorScheme.primary)
            }
            Text(
                stringResource(R.string.todo_progress, l.doneCount, l.total),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
            if (l.total > 0) LinearProgressIndicator(
                progress = { l.doneCount.toFloat() / l.total }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
        }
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
    var dialog by remember { mutableStateOf<String?>(null) } // reminder | alarm | rename | delete
    val l = list

    if (l == null) { Box(Modifier.fillMaxSize()); return }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (showBack) IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
            Text(l.name, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(start = if (showBack) 0.dp else 16.dp))
            IconButton({ ensureNotif(); dialog = "reminder" }) {
                Icon(Icons.Filled.NotificationsActive, stringResource(R.string.reminder),
                    tint = l.reminderAt?.let { if (it < System.currentTimeMillis()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary }
                        ?: MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton({ ensureNotif(); dialog = "alarm" }) {
                Icon(Icons.Filled.Alarm, stringResource(R.string.alarm),
                    tint = if (l.alarmEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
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
        l.reminderAt?.let {
            Text(stringResource(R.string.reminder_at, formatDateTime(it)), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp))
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
            items(rows, key = { it.item.id }) { r -> ItemRow(r, vm) }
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ItemRow(r: TodoRow, vm: TodoViewModel) {
    val item = r.item
    var text by remember(item.id, item.text) { mutableStateOf(item.text) }
    var menu by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier.fillMaxWidth().padding(start = if (r.child) 32.dp else 0.dp)
                .combinedClickable(onClick = {}, onLongClick = { menu = true }),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(item.done, { vm.setDone(item, it) })
            BasicTextField(
                value = text, onValueChange = { text = it },
                textStyle = TextStyle(
                    fontSize = MaterialTheme.typography.bodyLarge.fontSize,
                    color = if (item.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    textDecoration = if (item.done) TextDecoration.LineThrough else null,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { vm.setText(item, text) }),
                modifier = Modifier.weight(1f).padding(vertical = 10.dp)
                    .androidxOnBlur { vm.setText(item, text) },
            )
            IconButton({ menu = true }) { Icon(Icons.Filled.MoreVert, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        DropdownMenu(menu, { menu = false }) {
            DropdownMenuItem({ Text(stringResource(R.string.move_up)) }, { vm.move(item, -1) }, leadingIcon = { Icon(Icons.Filled.ArrowUpward, null) })
            DropdownMenuItem({ Text(stringResource(R.string.move_down)) }, { vm.move(item, 1) }, leadingIcon = { Icon(Icons.Filled.ArrowDownward, null) })
            if (!r.child) DropdownMenuItem({ Text(stringResource(R.string.make_subtask)) }, { menu = false; vm.indent(item) }, leadingIcon = { Icon(Icons.Filled.FormatIndentIncrease, null) })
            else DropdownMenuItem({ Text(stringResource(R.string.make_task)) }, { menu = false; vm.outdent(item) }, leadingIcon = { Icon(Icons.Filled.FormatIndentDecrease, null) })
            DropdownMenuItem(
                { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) },
                { menu = false; vm.deleteItem(item) },
                leadingIcon = { Icon(Icons.Filled.Close, null, tint = MaterialTheme.colorScheme.error) },
            )
        }
    }
}

private fun Modifier.androidxOnBlur(onBlur: () -> Unit): Modifier =
    this.then(Modifier.onFocusChanged { if (!it.isFocused) onBlur() })

@Composable
private fun AddItemBar(vm: TodoViewModel) {
    var text by remember { mutableStateOf("") }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
            .androidxImePadding(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            text, { text = it }, modifier = Modifier.weight(1f), singleLine = true,
            placeholder = { Text(stringResource(R.string.add_task)) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { vm.addItem(text); text = "" }),
            shape = MaterialTheme.shapes.extraLarge,
        )
        IconButton({ vm.addItem(text); text = "" }, enabled = text.isNotBlank()) { Icon(Icons.Filled.Add, stringResource(R.string.add_task)) }
    }
}

private fun Modifier.androidxImePadding(): Modifier = this.then(Modifier.imePadding())

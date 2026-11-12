package ro.tnote.app.ui.notes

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import ro.tnote.app.R
import ro.tnote.app.data.db.NoteListItem
import java.io.File

/** twoPane = tableta: lista in stanga, editorul in dreapta. */
@Composable
fun NotesScreen(twoPane: Boolean) {
    val ctx = LocalContext.current
    val listVm: NotesViewModel = hiltViewModel()
    val editorVm: EditorViewModel = hiltViewModel()
    val dir = remember { File(ctx.filesDir, "attachments") }
    // null = nimic deschis, 0 = notita noua
    var openId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showTrash by rememberSaveable { mutableStateOf(false) }
    var showArchive by rememberSaveable { mutableStateOf(false) }
    var pickTemplate by remember { mutableStateOf(false) }
    var nonce by remember { mutableStateOf(0) }
    val editorState by editorVm.state.collectAsState()
    val categories by listVm.categories.collectAsState()
    val lockVm: ro.tnote.app.ui.security.LockViewModel = hiltViewModel()

    LaunchedEffect(openId, nonce) { openId?.let { editorVm.open(it) } }
    val link by ro.tnote.app.alarm.DeepLink.target.collectAsState()
    LaunchedEffect(link) {
        link?.takeIf { it.type == ro.tnote.app.alarm.DeepLink.TYPE_NOTE }?.let {
            showTrash = false; showArchive = false; openId = it.id; ro.tnote.app.alarm.DeepLink.consume()
        }
        link?.takeIf { it.type == ro.tnote.app.alarm.DeepLink.TYPE_NEW_NOTE }?.let {
            showTrash = false; showArchive = false; openId = 0L; nonce++; ro.tnote.app.alarm.DeepLink.consume()
        }
    }
    val shared by ro.tnote.app.share.ShareIntake.content.collectAsState()
    LaunchedEffect(shared) {
        shared?.let {
            showTrash = false; showArchive = false; openId = 0L
            editorVm.openShared(it.title, it.text, it.images)
            ro.tnote.app.share.ShareIntake.consume()
        }
    }
    LaunchedEffect(Unit) {
        listVm.messages.collect { Toast.makeText(ctx, ctx.getString(it), Toast.LENGTH_SHORT).show() }
    }

    if (showTrash) {
        BackHandler { showTrash = false }
        var authed by remember { mutableStateOf(!lockVm.lock.config.lockEnabled) }
        if (!authed) ro.tnote.app.ui.security.LockScreen(onUnlocked = { authed = true }, onCancel = { showTrash = false })
        else TrashScreen(listVm, onBack = { showTrash = false })
        return
    }

    if (showArchive) {
        BackHandler { showArchive = false }
        ArchiveScreen(listVm, onBack = { showArchive = false }, onOpen = { showArchive = false; openId = it })
        return
    }

    val closeEditor = { openId = null }
    if (pickTemplate) TemplateDialog(
        onPick = { t ->
            pickTemplate = false
            editorVm.pendingTemplate = Templates.build(ctx, t)
            openId = 0L; nonce++
        },
        onDismiss = { pickTemplate = false },
    )
    val editorBody: @Composable (Boolean) -> Unit = { back ->
        if (editorState.ready && editorState.needsAuth) {
            ro.tnote.app.ui.security.LockScreen(onUnlocked = editorVm::authenticated, onCancel = closeEditor)
        } else NoteEditor(editorVm, categories, dir, showBack = back, onBack = closeEditor)
    }
    val list: @Composable (Modifier) -> Unit = { m ->
        NotesList(
            vm = listVm, modifier = m,
            selectedId = if (twoPane) editorState.noteId.takeIf { it != 0L } else null,
            onOpen = { openId = it },
            onNew = { pickTemplate = true },
            onTrash = { showTrash = true },
            onArchive = { showArchive = true },
        )
    }

    if (twoPane) {
        Row(Modifier.fillMaxSize()) {
            list(Modifier.width(360.dp).fillMaxSize())
            VerticalDivider()
            Box(Modifier.weight(1f).fillMaxSize()) {
                if (openId != null) editorBody(false)
                else Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.pick_a_note), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    } else if (openId != null) {
        editorBody(true)
    } else {
        list(Modifier.fillMaxSize())
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NotesList(
    vm: NotesViewModel,
    modifier: Modifier,
    selectedId: Long?,
    onOpen: (Long) -> Unit,
    onNew: () -> Unit,
    onTrash: () -> Unit,
    onArchive: () -> Unit,
) {
    val notes by vm.notes.collectAsState()
    val query by vm.query.collectAsState()
    val sort by vm.sort.collectAsState()
    var sortMenu by remember { mutableStateOf(false) }

    Box(modifier) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = query, onValueChange = { vm.query.value = it },
                    modifier = Modifier.weight(1f), singleLine = true,
                    placeholder = { Text(stringResource(R.string.search_notes)) },
                    leadingIcon = { Icon(Icons.Filled.Search, null) },
                    trailingIcon = { if (query.isNotEmpty()) IconButton({ vm.query.value = "" }) { Icon(Icons.Filled.Close, null) } },
                    shape = MaterialTheme.shapes.extraLarge,
                )
                Box {
                    IconButton(onClick = { sortMenu = true }) { Icon(Icons.Filled.Sort, stringResource(R.string.sort)) }
                    DropdownMenu(sortMenu, { sortMenu = false }) {
                        NoteSort.entries.forEach { s ->
                            DropdownMenuItem(
                                text = { Text(stringResource(sortLabel(s)), color = if (s == sort) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface) },
                                onClick = { vm.setSort(s); sortMenu = false },
                            )
                        }
                    }
                }
                IconButton(onClick = onArchive) { Icon(Icons.Filled.Archive, stringResource(R.string.archive)) }
                IconButton(onClick = onTrash) { Icon(Icons.Filled.Delete, stringResource(R.string.trash)) }
            }
            val cats by vm.categories.collectAsState()
            val filter by vm.categoryFilter.collectAsState()
            if (cats.isNotEmpty()) androidx.compose.foundation.lazy.LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(bottom = 6.dp),
            ) {
                item { androidx.compose.material3.FilterChip(filter == null, { vm.categoryFilter.value = null }, label = { Text(stringResource(R.string.all)) }) }
                items(cats.size) { i ->
                    val c = cats[i]
                    androidx.compose.material3.FilterChip(
                        filter == c.id, { vm.categoryFilter.value = if (filter == c.id) null else c.id }, label = { Text(c.name) },
                        leadingIcon = { Box(Modifier.size(10.dp).clip(androidx.compose.foundation.shape.CircleShape).background(androidx.compose.ui.graphics.Color(c.colorArgb))) },
                    )
                }
            }
            val items = notes
            when {
                items == null -> Box(Modifier.fillMaxSize())
                items.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(stringResource(if (query.isBlank()) R.string.placeholder_notes else R.string.no_results), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                else -> LazyVerticalStaggeredGrid(
                    columns = StaggeredGridCells.Adaptive(160.dp),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 88.dp),
                    verticalItemSpacing = 10.dp,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(items, key = { it.id }) { n ->
                        NoteCard(n, selected = n.id == selectedId, manual = sort == NoteSort.MANUAL, vm = vm, onOpen = { onOpen(n.id) })
                    }
                }
            }
        }
        FloatingActionButton(
            onClick = onNew,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            containerColor = MaterialTheme.colorScheme.primary,
        ) { Icon(Icons.Filled.Add, stringResource(R.string.new_note)) }
    }
}

private fun sortLabel(s: NoteSort) = when (s) {
    NoteSort.UPDATED -> R.string.sort_updated
    NoteSort.CREATED -> R.string.sort_created
    NoteSort.TITLE -> R.string.sort_title
    NoteSort.MANUAL -> R.string.sort_manual
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NoteCard(n: NoteListItem, selected: Boolean, manual: Boolean, vm: NotesViewModel, onOpen: () -> Unit) {
    val cats by vm.categories.collectAsState()
    val catColor = cats.firstOrNull { it.id == n.categoryId }?.colorArgb
    var menu by remember { mutableStateOf(false) }
    val reminderColor = n.reminderAt?.let { if (it < System.currentTimeMillis()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary }
    Box {
        Card(
            colors = CardDefaults.cardColors(
                containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
            ),
            modifier = Modifier.fillMaxWidth().combinedClickable(onClick = onOpen, onLongClick = { menu = true }),
        ) {
            Column(Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (n.title.isNotBlank()) {
                        Text(n.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    } else Box(Modifier.weight(1f))
                    if (catColor != null) Box(Modifier.padding(start = 4.dp).size(10.dp).clip(androidx.compose.foundation.shape.CircleShape).background(androidx.compose.ui.graphics.Color(catColor)))
                    if (reminderColor != null) Icon(Icons.Filled.NotificationsActive, null, tint = reminderColor, modifier = Modifier.padding(start = 4.dp))
                    if (n.locked) Icon(Icons.Filled.Lock, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp).size(18.dp))
                    if (n.pinned) Icon(Icons.Filled.PushPin, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 4.dp))
                }
                if (n.preview.isNotBlank()) {
                    Text(
                        n.preview, style = MaterialTheme.typography.bodyMedium, maxLines = 8, overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = if (n.title.isNotBlank()) 6.dp else 0.dp),
                    )
                } else if (n.title.isBlank()) {
                    Text(stringResource(R.string.empty_note), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        DropdownMenu(menu, { menu = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(if (n.pinned) R.string.unpin else R.string.pin)) },
                leadingIcon = { Icon(Icons.Filled.PushPin, null) },
                onClick = { menu = false; vm.togglePin(n) },
            )
            if (manual) {
                DropdownMenuItem(text = { Text(stringResource(R.string.move_up)) }, leadingIcon = { Icon(Icons.Filled.ArrowUpward, null) }, onClick = { vm.move(n, -1) })
                DropdownMenuItem(text = { Text(stringResource(R.string.move_down)) }, leadingIcon = { Icon(Icons.Filled.ArrowDownward, null) }, onClick = { vm.move(n, 1) })
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.archive)) },
                leadingIcon = { Icon(Icons.Filled.Archive, null) },
                onClick = { menu = false; vm.archive(n, true) },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.move_to_trash), color = MaterialTheme.colorScheme.error) },
                leadingIcon = { Icon(Icons.Filled.Delete, null, tint = MaterialTheme.colorScheme.error) },
                onClick = { menu = false; vm.trash(n) },
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TemplateDialog(onPick: (NoteTemplate) -> Unit, onDismiss: () -> Unit) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.new_note)) },
        text = {
            Column {
                NoteTemplate.entries.forEach { t ->
                    Text(
                        stringResource(t.label), style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.fillMaxWidth().combinedClickable(onClick = { onPick(t) }).padding(vertical = 12.dp),
                    )
                }
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

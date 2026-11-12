package ro.tnote.app.ui.notes

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.BorderColor
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatColorText
import androidx.compose.material.icons.filled.FormatIndentDecrease
import androidx.compose.material.icons.filled.FormatIndentIncrease
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.FormatStrikethrough
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.HorizontalRule
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import ro.tnote.app.R
import ro.tnote.app.data.PinResult
import ro.tnote.app.domain.blocks.Block
import ro.tnote.app.domain.blocks.BlockType
import ro.tnote.app.domain.blocks.Fmt
import ro.tnote.app.domain.blocks.numbering
import ro.tnote.app.ui.common.Share
import java.io.File

@Composable
fun NoteEditor(vm: EditorViewModel, categories: List<ro.tnote.app.data.db.CategoryEntity>, attachmentDir: File, showBack: Boolean, onBack: () -> Unit) {
    val s by vm.state.collectAsState()
    val closeAndSave = { vm.flush(); onBack() }
    if (showBack) BackHandler(onBack = closeAndSave)

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { vm.attach(it, image = true) }
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { vm.attach(it, image = false) }
    }

    Column(Modifier.fillMaxSize()) {
        EditorTopBar(vm, s, categories, showBack, closeAndSave, onBack)
        if (!s.ready) {
            Box(Modifier.weight(1f))
        } else {
            val nums = remember(s.blocks) { s.blocks.numbering() }
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 24.dp),
            ) {
                item(key = "meta") {
                    val cat = categories.firstOrNull { it.id == s.categoryId }
                    if (cat != null || s.reminderAt != null || s.pinned || s.locked) Row(
                        Modifier.padding(top = 4.dp, bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (cat != null) ro.tnote.app.ui.common.Tag(cat.name, Color(cat.colorArgb))
                        s.reminderAt?.let {
                            ro.tnote.app.ui.common.Tag(
                                ro.tnote.app.ui.common.reminderLabel(it),
                                if (it < System.currentTimeMillis()) MaterialTheme.colorScheme.error else ro.tnote.app.ui.theme.T.colors.reminder,
                                icon = Icons.Filled.NotificationsActive,
                            )
                        }
                        if (s.pinned) ro.tnote.app.ui.common.Tag(stringResource(R.string.pinned_section), MaterialTheme.colorScheme.primary, icon = Icons.Filled.PushPin)
                        if (s.locked) ro.tnote.app.ui.common.Tag(stringResource(R.string.lock_note), ro.tnote.app.ui.theme.T.colors.muted, icon = Icons.Filled.Lock)
                    }
                }
                item(key = "title") {
                    BasicTextField(
                        value = s.title,
                        onValueChange = vm::setTitle,
                        textStyle = MaterialTheme.typography.headlineMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        decorationBox = { inner ->
                            Box {
                                if (s.title.isEmpty()) Text(stringResource(R.string.note_title_hint), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
                                inner()
                            }
                        },
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    )
                }
                itemsIndexed(s.blocks, key = { _, b -> b.id }) { i, b ->
                    BlockRow(b, nums[i], s, vm, attachmentDir, placeholder = s.blocks.size == 1 && b.text.isEmpty())
                }
            }
            FormatToolbar(vm, s, onImage = {
                imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }, onFile = { filePicker.launch(arrayOf("*/*")) })
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun EditorTopBar(vm: EditorViewModel, s: EditorState, categories: List<ro.tnote.app.data.db.CategoryEntity>, showBack: Boolean, closeAndSave: () -> Unit, onDone: () -> Unit) {
    val ctx = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    var reminderDialog by remember { mutableStateOf(false) }
    var categoryDialog by remember { mutableStateOf(false) }
    if (categoryDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { categoryDialog = false },
            title = { Text(stringResource(R.string.category)) },
            text = {
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    androidx.compose.material3.FilterChip(s.categoryId == null, { categoryDialog = false; vm.setCategory(null) {} }, label = { Text(stringResource(R.string.none)) })
                    categories.forEach { c ->
                        androidx.compose.material3.FilterChip(
                            s.categoryId == c.id, { categoryDialog = false; vm.setCategory(c.id) {} }, label = { Text(c.name) },
                            leadingIcon = { Box(Modifier.size(12.dp).clip(CircleShape).background(Color(c.colorArgb))) },
                        )
                    }
                }
            },
            confirmButton = { androidx.compose.material3.TextButton({ categoryDialog = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    val ensureNotif = ro.tnote.app.ui.common.rememberNotificationPermission()
    if (reminderDialog) {
        val done = { ok: Boolean ->
            if (!ok) Toast.makeText(ctx, ctx.getString(R.string.write_first), Toast.LENGTH_SHORT).show()
        }
        ro.tnote.app.ui.common.ReminderDialog(
            initial = s.reminderAt,
            onSave = { at -> reminderDialog = false; vm.setReminder(at, done) },
            onRemove = if (s.reminderAt != null) ({ reminderDialog = false; vm.setReminder(null, done) }) else null,
            onDismiss = { reminderDialog = false },
        )
    }
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (showBack) IconButton(onClick = closeAndSave) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
        Text(
            if (s.noteId != 0L) stringResource(R.string.saved_now) else "",
            Modifier.weight(1f).padding(start = if (showBack) 0.dp else 16.dp), fontSize = 12.sp,
            color = ro.tnote.app.ui.theme.T.colors.faint,
        )
        IconButton(onClick = { ensureNotif(); reminderDialog = true }) {
            Icon(
                Icons.Filled.NotificationsActive, stringResource(R.string.reminder),
                tint = s.reminderAt?.let { if (it < System.currentTimeMillis()) MaterialTheme.colorScheme.error else ro.tnote.app.ui.theme.T.colors.reminder }
                    ?: MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = vm::undo, enabled = s.canUndo) { Icon(Icons.AutoMirrored.Filled.Undo, stringResource(R.string.undo)) }
        IconButton(onClick = vm::redo, enabled = s.canRedo) { Icon(Icons.AutoMirrored.Filled.Redo, stringResource(R.string.redo)) }
        Box {
            IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, null) }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(if (s.pinned) R.string.unpin else R.string.pin)) },
                    leadingIcon = { Icon(Icons.Filled.PushPin, null) },
                    onClick = {
                        menu = false
                        vm.togglePin { r -> if (r == PinResult.LIMIT) Toast.makeText(ctx, ctx.getString(R.string.pin_limit), Toast.LENGTH_SHORT).show() }
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.category)) },
                    leadingIcon = { Icon(Icons.Filled.Label, null) },
                    onClick = { menu = false; categoryDialog = true },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(if (s.locked) R.string.unlock_note else R.string.lock_note)) },
                    leadingIcon = { Icon(Icons.Filled.Lock, null) },
                    onClick = {
                        menu = false
                        vm.toggleLock { ok -> if (!ok) Toast.makeText(ctx, ctx.getString(R.string.lock_needs_pin), Toast.LENGTH_LONG).show() }
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(if (s.archived) R.string.unarchive else R.string.archive)) },
                    leadingIcon = { Icon(Icons.Filled.Archive, null) },
                    onClick = { menu = false; vm.archive(onDone) },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.copy_text)) },
                    leadingIcon = { Icon(Icons.Filled.ContentCopy, null) },
                    onClick = { menu = false; Share.copy(ctx, "TNote", vm.plain()); Toast.makeText(ctx, ctx.getString(R.string.copied), Toast.LENGTH_SHORT).show() },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.copy_markdown)) },
                    leadingIcon = { Icon(Icons.Filled.ContentCopy, null) },
                    onClick = { menu = false; Share.copy(ctx, "TNote", vm.markdown()); Toast.makeText(ctx, ctx.getString(R.string.copied), Toast.LENGTH_SHORT).show() },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.share_text)) },
                    leadingIcon = { Icon(Icons.Filled.Share, null) },
                    onClick = { menu = false; Share.text(ctx, vm.plain()) },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.share_md_file)) },
                    leadingIcon = { Icon(Icons.Filled.Share, null) },
                    onClick = { menu = false; Share.file(ctx, vm.titleForFile() + ".md", "text/markdown", vm.markdown()) },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.share_pdf)) },
                    leadingIcon = { Icon(Icons.Filled.Share, null) },
                    onClick = { menu = false; vm.exportPdf(ctx.cacheDir) { f -> Share.shareFile(ctx, f, "application/pdf") } },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.share_tnote)) },
                    leadingIcon = { Icon(Icons.Filled.Share, null) },
                    onClick = { menu = false; vm.exportTnote(ctx.cacheDir) { f -> Share.shareFile(ctx, f, "application/octet-stream") } },
                )
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.move_to_trash), color = MaterialTheme.colorScheme.error) },
                    leadingIcon = { Icon(Icons.Filled.Delete, null, tint = MaterialTheme.colorScheme.error) },
                    onClick = { menu = false; vm.trash(onDone) },
                )
            }
        }
    }
}

@Composable
private fun BlockRow(b: Block, number: Int, s: EditorState, vm: EditorViewModel, dir: File, placeholder: Boolean) {
    val ctx = LocalContext.current
    when (b.type) {
        BlockType.DIVIDER -> Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            HorizontalDivider(Modifier.weight(1f))
            IconButton(onClick = { vm.deleteBlock(b.id) }) { Icon(Icons.Filled.Close, stringResource(R.string.delete)) }
        }
        BlockType.IMAGE -> Box(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            AsyncImage(
                model = File(dir, b.uri),
                contentDescription = b.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).clip(MaterialTheme.shapes.medium)
                    .clickable { Share.open(ctx, File(dir, b.uri), b.mime.ifEmpty { "image/*" }) },
            )
            IconButton(
                onClick = { vm.deleteBlock(b.id) },
                modifier = Modifier.align(Alignment.TopEnd),
                colors = IconButtonDefaults.iconButtonColors(containerColor = Color.Black.copy(alpha = 0.5f), contentColor = Color.White),
            ) { Icon(Icons.Filled.Close, stringResource(R.string.delete)) }
        }
        BlockType.FILE -> Surface(
            color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).clickable { Share.open(ctx, File(dir, b.uri), b.mime) },
        ) {
            Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.AttachFile, null, tint = MaterialTheme.colorScheme.primary)
                Text(b.name, Modifier.weight(1f).padding(horizontal = 8.dp), maxLines = 2)
                IconButton(onClick = { vm.deleteBlock(b.id) }) { Icon(Icons.Filled.Close, stringResource(R.string.delete)) }
            }
        }
        BlockType.TABLE -> TableBlock(b, vm)
        else -> TextBlock(b, number, s, vm, placeholder)
    }
}

@Composable
private fun TextBlock(b: Block, number: Int, s: EditorState, vm: EditorViewModel, placeholder: Boolean) {
    var tfv by remember(b.id) { mutableStateOf(TextFieldValue(b.text)) }
    val fr = remember(b.id) { FocusRequester() }

    LaunchedEffect(b.text, s.syncTick) {
        if (tfv.text != b.text) tfv = TextFieldValue(b.text, TextRange(b.text.length))
    }
    val focus = s.focus
    LaunchedEffect(focus?.n) {
        if (focus != null && focus.blockId == b.id) {
            if (runCatching { fr.requestFocus() }.isFailure) {
                delay(80)
                runCatching { fr.requestFocus() }
            }
            tfv = tfv.copy(selection = TextRange(focus.pos.coerceIn(0, tfv.text.length)))
            vm.consumeFocus(focus.n)
        }
    }

    val size = when (b.type) { BlockType.H1 -> 28.sp; BlockType.H2 -> 22.sp; BlockType.H3 -> 18.sp; else -> 16.sp }
    val heading = b.type == BlockType.H1 || b.type == BlockType.H2 || b.type == BlockType.H3
    val doneStyle = if (b.type == BlockType.CHECK && b.checked)
        SpanStyle(textDecoration = TextDecoration.LineThrough, color = MaterialTheme.colorScheme.onSurfaceVariant) else null
    val color = MaterialTheme.colorScheme.onSurface
    val transformation = remember(b.spans, doneStyle) { SpanTransformation(b.spans, doneStyle) }

    Row(Modifier.fillMaxWidth().padding(start = (b.indent * 24).dp, top = if (heading) 10.dp else 2.dp, bottom = 2.dp)) {
        when (b.type) {
            BlockType.BULLET -> Text("•", Modifier.width(24.dp).padding(top = 1.dp), fontSize = 18.sp, color = MaterialTheme.colorScheme.primary)
            BlockType.NUMBERED -> Text("$number.", Modifier.width(28.dp), fontSize = 16.sp, color = MaterialTheme.colorScheme.primary)
            BlockType.CHECK -> Box(Modifier.size(width = 28.dp, height = 24.dp), contentAlignment = Alignment.CenterStart) {
                val on = b.checked
                Box(
                    Modifier.size(20.dp).clip(CircleShape)
                        .background(if (on) MaterialTheme.colorScheme.primary else Color.Transparent)
                        .then(if (on) Modifier else Modifier.border(2.dp, Color(0xFF4A5160), CircleShape))
                        .clickable { vm.setChecked(b.id, !on) },
                    contentAlignment = Alignment.Center,
                ) { if (on) Icon(Icons.Filled.Check, null, Modifier.size(13.dp), tint = ro.tnote.app.ui.theme.T.colors.onAccent) }
            }
            else -> {}
        }
        BasicTextField(
            value = tfv,
            onValueChange = { nv ->
                val changed = nv.text != tfv.text
                tfv = nv
                vm.selBlock = b.id
                vm.selStart = nv.selection.min
                vm.selEnd = nv.selection.max
                if (changed) vm.onText(b.id, nv.text)
            },
            textStyle = TextStyle(fontSize = size, fontWeight = if (heading) FontWeight.Bold else null, color = color, lineHeight = size * 1.35f),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            visualTransformation = transformation,
            decorationBox = { inner ->
                Box {
                    if (placeholder) Text(stringResource(R.string.note_body_hint), fontSize = size, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
                    inner()
                }
            },
            modifier = Modifier
                .weight(1f)
                .focusRequester(fr)
                .onFocusChanged { if (it.isFocused) { vm.selBlock = b.id; vm.selStart = tfv.selection.min; vm.selEnd = tfv.selection.max } }
                .onPreviewKeyEvent { ev ->
                    if (ev.key == Key.Backspace && ev.type == KeyEventType.KeyDown && tfv.selection.collapsed && tfv.selection.start == 0) {
                        vm.backspaceAtStart(b.id); true
                    } else false
                },
        )
    }
}

@Composable
private fun FormatToolbar(vm: EditorViewModel, s: EditorState, onImage: () -> Unit, onFile: () -> Unit) {
    var colorMenu by remember { mutableStateOf(false) }
    var bgMenu by remember { mutableStateOf(false) }
    var insertMenu by remember { mutableStateOf(false) }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, ro.tnote.app.ui.theme.T.colors.border),
        shadowElevation = 8.dp,
        modifier = Modifier.fillMaxWidth().imePadding().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            TB(Icons.Filled.FormatBold, R.string.fmt_bold) { vm.toggleFormat(Fmt.BOLD) }
            TB(Icons.Filled.FormatItalic, R.string.fmt_italic) { vm.toggleFormat(Fmt.ITALIC) }
            TB(Icons.Filled.FormatUnderlined, R.string.fmt_underline) { vm.toggleFormat(Fmt.UNDERLINE) }
            TB(Icons.Filled.FormatStrikethrough, R.string.fmt_strike) { vm.toggleFormat(Fmt.STRIKE) }
            Box {
                TB(Icons.Filled.FormatColorText, R.string.fmt_color) { colorMenu = true }
                PaletteMenu(colorMenu, { colorMenu = false }) { vm.setTextColor(it) }
            }
            Box {
                TB(Icons.Filled.BorderColor, R.string.fmt_highlight) { bgMenu = true }
                PaletteMenu(bgMenu, { bgMenu = false }) { vm.setHighlight(it) }
            }
            TB(Icons.Filled.TextFields, R.string.fmt_heading) { vm.cycleHeading() }
            TB(Icons.AutoMirrored.Filled.FormatListBulleted, R.string.fmt_bullets) { vm.setType(BlockType.BULLET) }
            TB(Icons.Filled.FormatListNumbered, R.string.fmt_numbered) { vm.setType(BlockType.NUMBERED) }
            TB(Icons.Filled.CheckBox, R.string.fmt_checklist) { vm.setType(BlockType.CHECK) }
            TB(Icons.Filled.FormatIndentIncrease, R.string.fmt_indent) { vm.indent(1) }
            TB(Icons.Filled.FormatIndentDecrease, R.string.fmt_outdent) { vm.indent(-1) }
            Box {
                TB(Icons.Filled.AttachFile, R.string.insert) { insertMenu = true }
                DropdownMenu(insertMenu, { insertMenu = false }) {
                    DropdownMenuItem({ Text(stringResource(R.string.insert_image)) }, { insertMenu = false; onImage() }, leadingIcon = { Icon(Icons.Filled.Image, null) })
                    DropdownMenuItem({ Text(stringResource(R.string.insert_file)) }, { insertMenu = false; onFile() }, leadingIcon = { Icon(Icons.Filled.AttachFile, null) })
                    DropdownMenuItem({ Text(stringResource(R.string.insert_table)) }, { insertMenu = false; vm.insertTable() }, leadingIcon = { Icon(Icons.Filled.TableChart, null) })
                    DropdownMenuItem({ Text(stringResource(R.string.insert_divider)) }, { insertMenu = false; vm.insertDivider() }, leadingIcon = { Icon(Icons.Filled.HorizontalRule, null) })
                }
            }
        }
    }
}

@Composable
private fun TB(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: Int, onClick: () -> Unit) {
    IconButton(onClick = onClick) { Icon(icon, stringResource(desc)) }
}

@Composable
private fun PaletteMenu(expanded: Boolean, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    DropdownMenu(expanded, onDismiss) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EditorPalette.forEach { c ->
                Box(Modifier.size(28.dp).clip(CircleShape).background(Color(c)).clickable { onPick(c); onDismiss() })
            }
        }
        DropdownMenuItem(
            text = { Text(stringResource(R.string.fmt_clear)) },
            leadingIcon = { Icon(Icons.Filled.Close, null) },
            onClick = { onPick(0); onDismiss() },
        )
    }
}

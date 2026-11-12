package ro.tnote.app.ui.backup

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ro.tnote.app.R
import ro.tnote.app.data.backup.BackupFile
import ro.tnote.app.ui.common.Share
import ro.tnote.app.ui.common.formatDateTime

/** Dialoguri comune (alegere din folder, confirmare import) si afisarea mesajelor. */
@Composable
fun BackupDialogs(vm: BackupViewModel) {
    val ctx = LocalContext.current
    val pending by vm.pending.collectAsState()
    val backups by vm.folderBackups.collectAsState()
    val busy by vm.busy.collectAsState()

    LaunchedEffect(Unit) {
        vm.messages.collect { m ->
            val text = ctx.getString(m.res) + (m.arg?.let { ": $it" } ?: "")
            Toast.makeText(ctx, text, Toast.LENGTH_LONG).show()
        }
    }
    if (busy) AlertDialog(
        onDismissRequest = {}, confirmButton = {},
        title = { Text(stringResource(R.string.working)) },
        text = { Row(verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.padding(end = 16.dp)) } },
    )
    backups?.let { list ->
        AlertDialog(
            onDismissRequest = vm::dismissFolderBackups,
            title = { Text(stringResource(R.string.choose_backup)) },
            text = {
                LazyColumn { items(list, key = { it.uri.toString() }) { f -> BackupRow(f) { vm.loadForImport(f.uri) } } }
            },
            confirmButton = { TextButton(vm::dismissFolderBackups) { Text(stringResource(R.string.cancel)) } },
        )
    }
    pending?.let { p ->
        AlertDialog(
            onDismissRequest = vm::cancelPending,
            title = { Text(stringResource(R.string.import_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.import_summary,
                        p.data.notes.count { it.deletedAt == null }, p.data.todoLists.size, p.data.tasks.size,
                    ),
                )
            },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End) {
                    TextButton({ vm.applyPending(replace = false) }) { Text(stringResource(R.string.import_merge)) }
                    TextButton({ vm.applyPending(replace = true) }) { Text(stringResource(R.string.import_replace), color = MaterialTheme.colorScheme.error) }
                }
            },
            dismissButton = { TextButton(vm::cancelPending) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun BackupRow(f: BackupFile, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp)) {
        Text(f.name, maxLines = 1)
        Text(
            formatDateTime(f.modified) + " · " + (f.size / 1024) + " KB",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Continutul sectiunii „Backup si date” din Setari. */
@Composable
fun BackupSettingsContent(vm: BackupViewModel) {
    val ctx = LocalContext.current
    val s by vm.settings.collectAsState()

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? -> uri?.let(vm::setFolder) }
    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? -> uri?.let(vm::loadForImport) }
    val icsPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? -> uri?.let(vm::importIcs) }
    val exportPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri: Uri? -> uri?.let(vm::exportAll) }
    val pcPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri: Uri? -> uri?.let(vm::exportForPc) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.auto_backup), Modifier.weight(1f))
            Switch(s.autoBackup && s.backupFolder != null, { on ->
                if (on && s.backupFolder == null) folderPicker.launch(null) else vm.setAuto(on)
            })
        }
        Text(
            if (s.backupFolder != null) stringResource(R.string.backup_folder_set) else stringResource(R.string.backup_folder_none),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (s.lastBackupAt > 0) Text(
            stringResource(R.string.last_backup, formatDateTime(s.lastBackupAt)),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton({ folderPicker.launch(null) }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.choose_folder)) }
        OutlinedButton({ vm.backupNow() }, Modifier.fillMaxWidth(), enabled = s.backupFolder != null) { Text(stringResource(R.string.backup_now)) }
        OutlinedButton({ vm.showFolderBackups() }, Modifier.fillMaxWidth(), enabled = s.backupFolder != null) { Text(stringResource(R.string.restore_from_folder)) }
        OutlinedButton({ importPicker.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.import_file)) }
        OutlinedButton({ icsPicker.launch(arrayOf("text/calendar", "*/*")) }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.import_ics)) }
        Text(stringResource(R.string.export_section), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
        OutlinedButton({ exportPicker.launch(vm.defaultFileName(".tnote")) }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.export_all)) }
        OutlinedButton({ vm.shareAll { f -> Share.shareFile(ctx, f, "application/octet-stream") } }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.share_all)) }
        OutlinedButton({ pcPicker.launch(vm.defaultFileName("-pc.zip")) }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.export_pc)) }
        Text(stringResource(R.string.backup_unencrypted), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** La prima pornire cu baza goala: propune restaurarea dintr-un backup (dupa reinstalare). */
@Composable
fun FirstRunPrompt(show: Boolean, vm: BackupViewModel, onClose: () -> Unit) {
    if (!show) return
    val fileP = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? -> uri?.let { vm.loadForImport(it); onClose() } }
    val folderP = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? -> uri?.let { vm.pickFolderForRestore(it); onClose() } }
    AlertDialog(
        onDismissRequest = {},
        title = { Text(stringResource(R.string.restore_prompt_title)) },
        text = { Text(stringResource(R.string.restore_prompt_msg)) },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                TextButton({ folderP.launch(null) }) { Text(stringResource(R.string.restore_from_folder_pick)) }
                TextButton({ fileP.launch(arrayOf("*/*")) }) { Text(stringResource(R.string.import_file)) }
                TextButton({ vm.markFirstRunHandled(); onClose() }) { Text(stringResource(R.string.start_fresh)) }
            }
        },
    )
}

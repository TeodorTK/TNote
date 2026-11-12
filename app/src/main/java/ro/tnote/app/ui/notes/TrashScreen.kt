package ro.tnote.app.ui.notes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ro.tnote.app.R
import ro.tnote.app.data.NotesRepository
import ro.tnote.app.data.db.NoteListItem

@Composable
fun TrashScreen(vm: NotesViewModel, onBack: () -> Unit) {
    val items by vm.trash.collectAsState()
    var confirmOne by remember { mutableStateOf<NoteListItem?>(null) }
    var confirmAll by remember { mutableStateOf(false) }
    // TODO etapa 5: cere amprenta/PIN inainte de a afisa cosul.
    LaunchedEffect(Unit) { vm.purgeExpired() }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
            Text(stringResource(R.string.trash), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            if (items.isNotEmpty()) IconButton(onClick = { confirmAll = true }) { Icon(Icons.Filled.DeleteSweep, stringResource(R.string.empty_trash)) }
        }
        Text(
            stringResource(R.string.trash_info, NotesRepository.TRASH_DAYS),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        if (items.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.trash_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else LazyColumn(
            Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(items, key = { it.id }) { n ->
                val days = ((n.deletedAt ?: 0) + NotesRepository.TRASH_DAYS * 86_400_000L - System.currentTimeMillis()) / 86_400_000L
                val left = days.toInt().coerceAtLeast(0)
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
                            Text(
                                n.title.ifBlank { n.preview.lineSequence().firstOrNull().orEmpty().ifBlank { stringResource(R.string.empty_note) } },
                                maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                pluralStringResource(R.plurals.days_left, left, left),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { vm.restore(n) }) { Icon(Icons.Filled.Restore, stringResource(R.string.restore)) }
                        IconButton(onClick = { confirmOne = n }) { Icon(Icons.Filled.DeleteForever, stringResource(R.string.delete_forever), tint = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
    }

    confirmOne?.let { n ->
        AlertDialog(
            onDismissRequest = { confirmOne = null },
            title = { Text(stringResource(R.string.delete_forever)) },
            text = { Text(stringResource(R.string.delete_forever_msg)) },
            confirmButton = { TextButton({ vm.deleteForever(n); confirmOne = null }) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton({ confirmOne = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    if (confirmAll) {
        AlertDialog(
            onDismissRequest = { confirmAll = false },
            title = { Text(stringResource(R.string.empty_trash)) },
            text = { Text(stringResource(R.string.empty_trash_msg)) },
            confirmButton = { TextButton({ vm.emptyTrash(); confirmAll = false }) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton({ confirmAll = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

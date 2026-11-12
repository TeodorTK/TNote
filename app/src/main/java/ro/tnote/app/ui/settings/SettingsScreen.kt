package ro.tnote.app.ui.settings

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.unit.sp


import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import androidx.core.os.LocaleListCompat
import androidx.hilt.navigation.compose.hiltViewModel
import ro.tnote.app.R
import ro.tnote.app.alarm.OemSettings
import ro.tnote.app.data.db.CategoryEntity
import ro.tnote.app.ui.notes.EditorPalette
import ro.tnote.app.ui.security.biometricAvailable
import ro.tnote.app.ui.security.showBiometric
import ro.tnote.app.ui.theme.AccentColor
import ro.tnote.app.ui.theme.ThemeVariant

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(vm: SettingsViewModel = hiltViewModel()) {
    val ctx = LocalContext.current
    val s by vm.settings.collectAsState()
    val categories by vm.categories.collectAsState()
    var dialog by remember { mutableStateOf<String?>(null) } // pin_setup | pin_change | pin_off
    var editCat by remember { mutableStateOf<CategoryEntity?>(null) }
    var deleteCat by remember { mutableStateOf<CategoryEntity?>(null) }

    val ringtonePicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) {
            val u = r.data?.let { IntentCompat.getParcelableExtra(it, RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java) }
            vm.setDefaultRingtone(u?.toString())
        }
    }
    val ringtoneName = remember(s.defaultRingtone) {
        val u = s.defaultRingtone?.let { Uri.parse(it) } ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        runCatching { RingtoneManager.getRingtone(ctx, u).getTitle(ctx) }.getOrDefault("—")
    }
    val appLocale = AppCompatDelegate.getApplicationLocales().toLanguageTags()
    val vibLabels = stringArrayResource(R.array.vibration_patterns)
    val bioAvailable = remember { biometricAvailable(ctx) }

    var page by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(page) { ro.tnote.app.ui.common.Chrome.hideNav = page != null }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { ro.tnote.app.ui.common.Chrome.hideNav = false } }
    if (page != null) androidx.activity.compose.BackHandler { page = null }
    val navInset = ro.tnote.app.ui.navigation.LocalNavInset.current
    val tc = ro.tnote.app.ui.theme.T.colors
    val backupVm: ro.tnote.app.ui.backup.BackupViewModel = hiltViewModel()
    val bs by backupVm.settings.collectAsState()
    var tick by remember { mutableStateOf(0) }
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    androidx.compose.runtime.DisposableEffect(lifecycle) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) tick++ }
        lifecycle.addObserver(obs); onDispose { lifecycle.removeObserver(obs) }
    }
    val issues = remember(tick) {
        listOf(OemSettings.canScheduleExact(ctx), OemSettings.notificationsEnabled(ctx), OemSettings.ignoringBatteryOptimizations(ctx), OemSettings.canFullScreen(ctx)).count { !it }
    }
    val langLabel = when {
        appLocale.startsWith("ro") -> stringResource(R.string.language_ro)
        appLocale.startsWith("en") -> stringResource(R.string.language_en)
        else -> stringResource(R.string.language_system)
    }

    when (page) {
        null -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            ro.tnote.app.ui.common.ScreenHeader(stringResource(R.string.tab_settings))
            Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = navInset + 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                ro.tnote.app.ui.common.TCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        ro.tnote.app.ui.common.SectionLabel(stringResource(R.string.appearance))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ThemeVariant.entries.forEach { v ->
                                val sel = s.theme == v
                                Box(
                                    Modifier.weight(1f).height(60.dp).clip(RoundedCornerShape(14.dp)).background(v.bg)
                                        .border(if (sel) 2.dp else 1.dp, if (sel) MaterialTheme.colorScheme.primary else tc.border, RoundedCornerShape(14.dp))
                                        .clickable { vm.setTheme(v) }.padding(bottom = 6.dp),
                                    contentAlignment = Alignment.BottomCenter,
                                ) {
                                    Box(Modifier.align(Alignment.TopCenter).padding(top = 8.dp).size(width = 26.dp, height = 8.dp).clip(RoundedCornerShape(4.dp)).background(v.surfaceHigh))
                                    Text(stringResource(v.label).substringBefore(" "), fontSize = 10.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, color = if (sel) MaterialTheme.colorScheme.onSurface else tc.muted)
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            AccentColor.entries.forEach { a ->
                                val sel = s.accent == a
                                Box(
                                    Modifier.size(34.dp).clip(CircleShape)
                                        .then(if (sel) Modifier.border(2.dp, a.color, CircleShape).padding(4.dp) else Modifier)
                                        .clip(CircleShape).background(a.color).clickable { vm.setAccent(a) },
                                )
                            }
                        }
                    }
                }
                ro.tnote.app.ui.common.TCard(Modifier.fillMaxWidth()) {
                    Column {
                        NavRow(Icons.Filled.Lock, MaterialTheme.colorScheme.primary, R.string.security,
                            if (s.lockEnabled) stringResource(R.string.app_lock) + (if (s.biometricEnabled) " · " + stringResource(R.string.biometric) else "") else stringResource(R.string.off)) { page = "security" }
                        ro.tnote.app.ui.common.InsetDivider(66.dp)
                        NavRow(Icons.Filled.Language, Color(0xFF64B5F6), R.string.language, langLabel) { page = "language" }
                    }
                }
                ro.tnote.app.ui.common.TCard(Modifier.fillMaxWidth()) {
                    Column {
                        NavRow(Icons.Filled.Alarm, Color(0xFFFFB74D), R.string.alarm_defaults, ringtoneName + " · " + vibLabels.getOrElse(s.defaultVibration) { "" }) { page = "alarms" }
                        ro.tnote.app.ui.common.InsetDivider(66.dp)
                        NavRow(Icons.Filled.Label, Color(0xFFB39DDB), R.string.categories,
                            if (categories.isEmpty()) stringResource(R.string.categories_summary, 0) else categories.joinToString(", ") { it.name }) { page = "categories" }
                        ro.tnote.app.ui.common.InsetDivider(66.dp)
                        NavRow(Icons.Filled.Backup, Color(0xFF81C784), R.string.backup_section,
                            if (bs.lastBackupAt > 0) stringResource(R.string.last_backup_short, ro.tnote.app.ui.common.formatDateTime(bs.lastBackupAt))
                            else stringResource(R.string.no_backup_yet),
                            subColor = if (bs.lastBackupAt > 0) Color(0xFF81C784) else tc.muted) { page = "backup" }
                        ro.tnote.app.ui.common.InsetDivider(66.dp)
                        NavRow(Icons.Filled.Shield, Color(0xFFFF8A80), R.string.reliable_alarms,
                            if (issues > 0) stringResource(R.string.fix_count, issues) else stringResource(R.string.all_good),
                            subColor = if (issues > 0) Color(0xFFFF8A80) else tc.muted) { page = "reliable" }
                    }
                }
                val version = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull().orEmpty() }
                Text("TNote $version", fontSize = 12.sp, color = tc.faint, modifier = Modifier.align(Alignment.CenterHorizontally))
            }
        }
        else -> Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton({ page = null }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
                Text(
                    stringResource(when (page) {
                        "security" -> R.string.security; "language" -> R.string.language; "alarms" -> R.string.alarm_defaults
                        "categories" -> R.string.categories; "backup" -> R.string.backup_section; else -> R.string.reliable_alarms
                    }),
                    style = MaterialTheme.typography.headlineSmall,
                )
            }
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                when (page) {
                    "security" -> Section {
                        SwitchRow(R.string.app_lock, s.lockEnabled) { on -> dialog = if (on) "pin_setup" else "pin_off" }
                        if (s.lockEnabled) {
                            TextButton({ dialog = "pin_change" }) { Text(stringResource(R.string.change_pin)) }
                            if (bioAvailable) SwitchRow(R.string.use_biometric, s.biometricEnabled) { on ->
                                if (on) showBiometric(ctx, ctx.getString(R.string.unlock_title), ctx.getString(R.string.cancel)) { vm.setBiometric(true) }
                                else vm.setBiometric(false)
                            }
                            Text(stringResource(R.string.lock_info), fontSize = 13.sp, color = tc.muted)
                        }
                        SwitchRow(R.string.hide_recents, s.hideRecents, vm::setHideRecents)
                    }
                    "language" -> Section {
                        listOf("" to R.string.language_system, "ro" to R.string.language_ro, "en" to R.string.language_en).forEach { (tag, label) ->
                            val sel = if (tag.isEmpty()) appLocale.isEmpty() else appLocale.startsWith(tag)
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable {
                                    AppCompatDelegate.setApplicationLocales(
                                        if (tag.isEmpty()) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(tag),
                                    )
                                }.padding(vertical = 12.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(stringResource(label), Modifier.weight(1f), fontSize = 16.sp)
                                if (sel) Icon(Icons.Filled.Check, null, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    "alarms" -> {
                        Section {
                            SwitchRow(R.string.settings_calendar_notify, s.calendarNotifyDefault, vm::setCalendarNotify)
                        }
                        Section {
                            OutlinedButton(
                                onClick = {
                                    ringtonePicker.launch(
                                        Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                                            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                                            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                                            putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, s.defaultRingtone?.let { Uri.parse(it) })
                                        },
                                    )
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Icon(Icons.Filled.MusicNote, null); Text(ringtoneName, Modifier.padding(start = 8.dp), maxLines = 1) }
                            Text(stringResource(R.string.vibration), fontSize = 13.sp, color = tc.muted)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                vibLabels.forEachIndexed { i, l -> ro.tnote.app.ui.common.Pill(l, s.defaultVibration == i) { vm.setDefaultVibration(i) } }
                            }
                        }
                    }
                    "categories" -> Section {
                        categories.forEach { c ->
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(16.dp).clip(CircleShape).background(Color(c.colorArgb)))
                                Text(c.name, Modifier.weight(1f).padding(start = 12.dp), fontSize = 16.sp)
                                IconButton({ editCat = c }) { Icon(Icons.Filled.Edit, stringResource(R.string.rename), tint = tc.muted) }
                                IconButton({ deleteCat = c }) { Icon(Icons.Filled.Delete, stringResource(R.string.delete), tint = MaterialTheme.colorScheme.error) }
                            }
                        }
                        AssistChip({ editCat = CategoryEntity(name = "", colorArgb = EditorPalette[5]) }, label = { Text(stringResource(R.string.new_category)) }, leadingIcon = { Icon(Icons.Filled.Add, null) })
                    }
                    "backup" -> Section { ro.tnote.app.ui.backup.BackupSettingsContent(backupVm) }
                    else -> ReliabilitySection()
                }
            }
        }
    }

    when (dialog) {
        "pin_setup" -> PinDialog(R.string.set_pin, askOld = false, vm = vm, onDone = { vm.setPin(it); dialog = null }, onDismiss = { dialog = null })
        "pin_change" -> PinDialog(R.string.change_pin, askOld = true, vm = vm, onDone = { vm.setPin(it); dialog = null }, onDismiss = { dialog = null })
        "pin_off" -> VerifyPinDialog(vm, onOk = { vm.disableLock(); dialog = null }, onDismiss = { dialog = null })
    }

    editCat?.let { c ->
        var name by remember(c) { mutableStateOf(c.name) }
        var color by remember(c) { mutableStateOf(c.colorArgb) }
        AlertDialog(
            onDismissRequest = { editCat = null },
            title = { Text(stringResource(if (c.id == 0L) R.string.new_category else R.string.rename)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(name, { name = it }, singleLine = true, label = { Text(stringResource(R.string.category_name)) })
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        EditorPalette.take(8).forEach { p ->
                            Box(Modifier.size(32.dp).clip(CircleShape).background(Color(p)).clickable { color = p }, contentAlignment = Alignment.Center) {
                                if (p == color) Text("✓", color = Color.Black)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { vm.saveCategory(c.copy(name = name, colorArgb = color)); editCat = null }) { Text(stringResource(R.string.save)) } },
            dismissButton = { TextButton({ editCat = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    deleteCat?.let { c ->
        AlertDialog(
            onDismissRequest = { deleteCat = null },
            title = { Text(stringResource(R.string.delete_category)) },
            text = { Text(stringResource(R.string.delete_category_msg, c.name)) },
            confirmButton = { TextButton({ vm.deleteCategory(c.id); deleteCat = null }) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton({ deleteCat = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun Section(content: @Composable () -> Unit) {
    ro.tnote.app.ui.common.TCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
    }
}

@Composable
private fun NavRow(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, title: Int, subtitle: String, subColor: Color = Color.Unspecified, onClick: () -> Unit) {
    val tc = ro.tnote.app.ui.theme.T.colors
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(tint.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(18.dp), tint = tint)
        }
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(stringResource(title), fontSize = 15.sp)
            Text(subtitle, fontSize = 12.sp, color = if (subColor == Color.Unspecified) tc.muted else subColor, maxLines = 1)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = tc.faint)
    }
}

@Composable
private fun SwitchRow(label: Int, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(label), Modifier.weight(1f))
        Switch(checked, onChange)
    }
}

@Composable
private fun PinField(value: String, onChange: (String) -> Unit, label: Int) {
    OutlinedTextField(
        value, { onChange(it.filter(Char::isDigit).take(8)) }, singleLine = true, label = { Text(stringResource(label)) },
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
    )
}

@Composable
private fun PinDialog(title: Int, askOld: Boolean, vm: SettingsViewModel, onDone: (String) -> Unit, onDismiss: () -> Unit) {
    var old by remember { mutableStateOf("") }
    var a by remember { mutableStateOf("") }
    var b by remember { mutableStateOf("") }
    var oldWrong by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (askOld) PinField(old, { old = it; oldWrong = false }, R.string.current_pin)
                if (oldWrong) Text(stringResource(R.string.pin_wrong), color = MaterialTheme.colorScheme.error)
                PinField(a, { a = it }, R.string.new_pin)
                PinField(b, { b = it }, R.string.confirm_pin)
                Text(stringResource(R.string.pin_warning), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            TextButton(enabled = a.length >= 4 && a == b, onClick = {
                if (askOld && !vm.verifyPin(old)) oldWrong = true else onDone(a)
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun VerifyPinDialog(vm: SettingsViewModel, onOk: () -> Unit, onDismiss: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.disable_lock)) },
        text = {
            Column {
                PinField(pin, { pin = it; wrong = false }, R.string.current_pin)
                if (wrong) Text(stringResource(R.string.pin_wrong), color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = { TextButton({ if (vm.verifyPin(pin)) onOk() else wrong = true }) { Text(stringResource(R.string.ok)) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun ReliabilitySection() {
    val ctx = LocalContext.current
    var tick by remember { mutableStateOf(0) }
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    androidx.compose.runtime.DisposableEffect(lifecycle) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) tick++ }
        lifecycle.addObserver(obs); onDispose { lifecycle.removeObserver(obs) }
    }
    val exact = remember(tick) { OemSettings.canScheduleExact(ctx) }
    val notif = remember(tick) { OemSettings.notificationsEnabled(ctx) }
    val battery = remember(tick) { OemSettings.ignoringBatteryOptimizations(ctx) }
    val fullScreen = remember(tick) { OemSettings.canFullScreen(ctx) }
    Section {
        Text(stringResource(R.string.reliable_info), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        StatusRow(R.string.status_notifications, notif) { OemSettings.openNotificationSettings(ctx) }
        StatusRow(R.string.status_exact_alarms, exact) { OemSettings.requestExactAlarm(ctx) }
        StatusRow(R.string.status_battery, battery) { OemSettings.requestIgnoreBatteryOptimizations(ctx) }
        StatusRow(R.string.status_full_screen, fullScreen) { OemSettings.requestFullScreen(ctx) }
        OutlinedButton({ OemSettings.openAutostart(ctx) }, Modifier.fillMaxWidth()) {
            Text(stringResource(if (OemSettings.isAggressive()) R.string.open_autostart_oem else R.string.open_app_settings))
        }
    }
}

@Composable
private fun StatusRow(label: Int, ok: Boolean, onFix: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(if (ok) "✓" else "!", color = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error, modifier = Modifier.widthIn(min = 24.dp))
        Text(stringResource(label), Modifier.weight(1f))
        if (!ok) TextButton(onFix) { Text(stringResource(R.string.fix)) }
    }
}

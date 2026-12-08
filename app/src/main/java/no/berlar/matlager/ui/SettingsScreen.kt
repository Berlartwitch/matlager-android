package no.berlar.matlager.ui

import no.berlar.matlager.language.*

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import no.berlar.matlager.data.Inventory
import no.berlar.matlager.data.LookupChoice
import androidx.compose.foundation.text.selection.SelectionContainer
import no.berlar.matlager.reminders.ReminderWorker
import java.time.LocalDate

@Composable fun SettingsScreen(model: MatlagerViewModel, data: Inventory) {
    val context = LocalContext.current
    var days by rememberSaveable(data.settings.warningDays) { mutableStateOf(data.settings.warningDays.toString()) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        model.settings(data.settings.copy(reminders = allowed))
        if (!allowed) model.notify(Words.NOTIFICATIONS_ARE_BLOCKED_ENABLE_THEM_IN())
    }
    val csvExport = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) model.run(Words.CSV_SAVED()) { model.app.backup.exportCsv(uri) }
    }
    val csvImport = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) model.readCsv(uri) }
    val backup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) model.run(Words.BACKUP_SAVED()) { model.app.backup.backup(uri) }
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) model.prepareRestore(uri) }
    LazyColumn(Modifier.fillMaxSize().imePadding(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        item {
            val activity = androidx.activity.compose.LocalActivity.current
            val selected = AppLanguage.choice(context)
            SelectField(Words.LANGUAGE() + " / Language", selected,
                listOf("system" to Words.FOLLOW_PHONE()) + Language.entries.map { it.tag to it.nativeName }
            ) { next ->
                if (next != selected) {
                    AppLanguage.select(context, next)
                    activity?.recreate()
                }
            }
            Text(Words.LANGUAGE_HELP(), style = MaterialTheme.typography.bodySmall)
        }
        item { PrivacyInfo() }
        item {
            var lookup by remember { mutableStateOf(LookupChoice.read(context)) }
            SelectField(Words.LOOKUP(), lookup.name, listOf(
                LookupChoice.ASK.name to Words.LOOKUP_ASK(),
                LookupChoice.LOCAL.name to Words.LOOKUP_LOCAL(),
                LookupChoice.ONLINE.name to Words.LOOKUP_ALLOW()
            )) { value ->
                lookup = LookupChoice.valueOf(value)
                lookup.save(context)
            }
            Text(Words.LOOKUP_INFO(), style = MaterialTheme.typography.bodySmall)
        }
        item { SharingSettings(model) }
        item { Text(Words.APPEARANCE(), style = MaterialTheme.typography.titleLarge) }
        item { SelectField(Words.THEME(), data.settings.theme, listOf("SYSTEM" to Words.FOLLOW_PHONE(), "LIGHT" to Words.LIGHT_MODE(), "DARK" to Words.DARK_MODE())) {
            model.settings(data.settings.copy(theme = it))
        } }
        item { HorizontalDivider(); Spacer(Modifier.height(16.dp)); Text(Words.EXPIRY_NOTIFICATIONS(), style = MaterialTheme.typography.titleLarge) }
        item { Row(verticalAlignment = Alignment.CenterVertically) {
            Text(Words.DATE_REMINDERS(), Modifier.weight(1f))
            Switch(data.settings.reminders, { enabled ->
                if (enabled && Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
                    permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                else model.settings(data.settings.copy(reminders = enabled))
            })
        } }
        item { SelectField(Words.HOW_OFTEN(), data.settings.intervalDays.toString(),
            listOf("1" to Words.DAILY(), "3" to Words.EVERY_THREE_DAYS(), "7" to Words.WEEKLY())) {
                model.settings(data.settings.copy(intervalDays = it.toInt()))
        } }
        item {
            ReminderToggle(Words.BEST_BEFORE(), data.settings.notifyBestBefore, !model.busy) { model.settings(data.settings.copy(notifyBestBefore = it)) }
            ReminderToggle(Words.USE_BY(), data.settings.notifyUseBy, !model.busy) { model.settings(data.settings.copy(notifyUseBy = it)) }
            ReminderToggle(Words.INCLUDE_ITEMS_PAST_THEIR_DATE(), data.settings.notifyExpired, !model.busy) { model.settings(data.settings.copy(notifyExpired = it)) }
        }
        item { OutlinedTextField(days, { if (it.length <= 3 && it.all(Char::isDigit)) days = it }, Modifier.fillMaxWidth(),
            label = { Text(Words.DAYS_OF_ADVANCE_NOTICE()) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            supportingText = { Text(Words.DAYS_1_365_DAYS()) }) }
        item { Button({ model.settings(data.settings.copy(warningDays = requireNotNull(days.toIntOrNull()))) },
            enabled = (days.toIntOrNull() ?: 0) in 1..365 && days.toIntOrNull() != data.settings.warningDays) { Text(Words.SAVE_REMINDER_WINDOW()) } }
        item {
            Text(Words.YOUR_PHONE_CHOOSES_THE_EXACT_TIME(), style = MaterialTheme.typography.bodySmall)
            TextButton({
                ReminderWorker.checkNow(context)
                model.notify(Words.CHECKING_NOW_REMINDERS_MUST_BE_ON())
            }, enabled = data.settings.reminders) { Text(Words.CHECK_REMINDERS_NOW()) }
            TextButton({ context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)) }) {
                Text(Words.PHONE_NOTIFICATION_SETTINGS())
            }
        }
        item { HorizontalDivider(); Spacer(Modifier.height(16.dp)); Text(Words.BACKUP(), style = MaterialTheme.typography.titleLarge) }
        item { LocalCopies(model) }
        item { Text(Words.TRANSFER_STOCK_PRODUCTS_PHOTOS_SHELVES_AND()) }
        item { Button({ backup.launch("Matlager-backup-${LocalDate.now()}.zip") }, Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text(Words.SAVE_BACKUP()) } }
        item { OutlinedButton({ restore.launch(arrayOf("application/zip", "application/octet-stream")) }, Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text(Words.RESTORE_BACKUP()) } }
        item { Text(Words.UNINSTALLING_REMOVES_LOCAL_DATA_SAVE_A(), style = MaterialTheme.typography.bodySmall) }
        item { HorizontalDivider(); Spacer(Modifier.height(16.dp)); Text("Excel / CSV", style = MaterialTheme.typography.titleLarge) }
        item { Text(Words.EXPORT_STOCK_TO_EXCEL_CSV_OMITS()) }
        item { OutlinedButton({ csvExport.launch("Matlager-${LocalDate.now()}.csv") }, Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text(Words.EXPORT_CSV()) } }
        item { OutlinedButton({ csvImport.launch(arrayOf("text/*", "application/vnd.ms-excel", "application/octet-stream")) }, Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text(Words.IMPORT_CSV()) } }
        item { Text(Words.IMPORT_USES_MATLAGER_COLUMNS_EXISTING_BATCH(), style = MaterialTheme.typography.bodySmall) }
        item { EraseStock(model,data) }
        item { Text(Words.ABOUT(), style = MaterialTheme.typography.labelLarge) }
    }
}

@Composable private fun ReminderToggle(label: String, checked: Boolean, enabled: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked, change, enabled = enabled)
    }
}


@Composable private fun LocalCopies(model: MatlagerViewModel) {
    val copies by model.app.backup.copies.collectAsState()
    val notice by model.app.backup.notice.collectAsState()
    var expanded by rememberSaveable { mutableStateOf(false) }
    Text(Words.AUTOMATIC_BACKUPS(),style=MaterialTheme.typography.titleMedium)
    Text(Words.CHANGES_UPDATE_TODAY_S_BACKUP_ON())
    if (notice.key != null) Text(notice.render(),color=MaterialTheme.colorScheme.error)
    if (copies.isNotEmpty()) {
        TextButton({ expanded=!expanded }) { Text(if (expanded) Words.HIDE_BACKUPS() else Words.SHOW_LOCAL_BACKUPS(copies.size)) }
        if (expanded) copies.forEach { file ->
            val date=java.text.SimpleDateFormat("dd.MM.yyyy HH:mm",java.util.Locale.ROOT).format(java.util.Date(file.lastModified()))
            TextButton({ model.prepareRestore(android.net.Uri.fromFile(file)) },enabled=!model.busy) {
                Text((if (file.name.startsWith("Før")) Words.BEFORE_DELETION() else Words.RESTORE())+" · "+date)
            }
        }
    }
}

@Composable private fun EraseStock(model: MatlagerViewModel,data: Inventory) {
    var show by remember { mutableStateOf(false) }
    var keep by remember { mutableStateOf(true) }
    var answer by remember { mutableStateOf("") }
    OutlinedButton({ keep=true; answer=""; show=true },Modifier.fillMaxWidth(),enabled=!model.busy) {
        Text(Words.DELETE_INVENTORY(),color=MaterialTheme.colorScheme.error)
    }
    if (show) AlertDialog(onDismissRequest={ if (!model.busy) show=false },
        title={ Text(Words.DELETE_INVENTORY_ON_THIS_PHONE()) },text={
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text(Words.DELETE_WARNING(data.products.size))
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Checkbox(keep,{ keep=it },enabled=!model.busy)
                    Text(Words.KEEP_LOCAL_BACKUPS_AND_MAKE_ONE())
                }
                if (!keep) Text(Words.ALL_AUTOMATIC_BACKUPS_IN_THE_APP(),color=MaterialTheme.colorScheme.error)
                Text(Words.EXPORTED_FILES_ARE_KEPT())
                OutlinedTextField(answer,{ answer=it },label={ Text(Words.DELETE_PROMPT()) },singleLine=true)
            }
        },confirmButton={ TextButton({
            val backup=keep
            model.run(Words.INVENTORY_DELETED_ON_THIS_PHONE(),after={ show=false; model.home() }) { model.app.backup.eraseLocal(backup) }
        },enabled=!model.busy && answer.trim()==Words.DELETE_WORD()) { Text(Words.DELETE_INVENTORY(),color=MaterialTheme.colorScheme.error) } },
        dismissButton={ TextButton({ show=false },enabled=!model.busy) { Text(Words.CANCEL()) } })
}

@Composable private fun PrivacyInfo() {
    var open by rememberSaveable { mutableStateOf(false) }
    val context=LocalContext.current
    Column {
        TextButton({ open = !open }) {
            Text(if (open) Words.HIDE_PRIVACY_INFORMATION() else Words.POLICY())
        }
        if (open) {
            val policy = remember { context.assets.open(AppLanguage.privacyFile()).bufferedReader().use { it.readText() } }
            val online = "https://raw.githubusercontent.com/Berlartwitch/matlager-android/refs/heads/beta/1.9/PRIVACY.txt"
            var showUrl by remember { mutableStateOf(false) }
            TextButton({
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(online)))
                } catch (_: android.content.ActivityNotFoundException) { showUrl = true }
            }) { Text(Words.ONLINE_POLICY()) }
            SelectionContainer { Text(if (showUrl) online + "\n\n" + policy else policy) }
        }
    }
}

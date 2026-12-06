package no.berlar.matlager.ui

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
import no.berlar.matlager.reminders.ReminderWorker
import java.time.LocalDate

@Composable fun SettingsScreen(model: MatlagerViewModel, data: Inventory) {
    val context = LocalContext.current
    var days by rememberSaveable(data.settings.warningDays) { mutableStateOf(data.settings.warningDays.toString()) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        model.settings(data.settings.copy(reminders = allowed))
        if (!allowed) model.notify("Varsling er ikke tillatt. Du kan aktivere det i telefonens innstillinger.")
    }
    val csvExport = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) model.run("CSV-filen er lagret") { model.app.backup.exportCsv(uri) }
    }
    val csvImport = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) model.readCsv(uri) }
    val backup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) model.run("Sikkerhetskopien er lagret") { model.app.backup.backup(uri) }
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) model.prepareRestore(uri) }
    LazyColumn(Modifier.fillMaxSize().imePadding(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        item { SharingSettings(model) }
        item { Text("Utseende", style = MaterialTheme.typography.titleLarge) }
        item { SelectField("Fargetema", data.settings.theme, listOf("SYSTEM" to "Følg telefonen", "LIGHT" to "Lys modus", "DARK" to "Mørk modus")) {
            model.settings(data.settings.copy(theme = it))
        } }
        item { HorizontalDivider(); Spacer(Modifier.height(16.dp)); Text("Varsler om holdbarhet", style = MaterialTheme.typography.titleLarge) }
        item { Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Påminnelser om dato", Modifier.weight(1f))
            Switch(data.settings.reminders, { enabled ->
                if (enabled && Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
                    permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                else model.settings(data.settings.copy(reminders = enabled))
            })
        } }
        item { SelectField("Hvor ofte", data.settings.intervalDays.toString(),
            listOf("1" to "Hver dag", "3" to "Hver tredje dag", "7" to "Hver uke")) {
                model.settings(data.settings.copy(intervalDays = it.toInt()))
        } }
        item {
            ReminderToggle("Best før", data.settings.notifyBestBefore, !model.busy) { model.settings(data.settings.copy(notifyBestBefore = it)) }
            ReminderToggle("Siste forbruksdag", data.settings.notifyUseBy, !model.busy) { model.settings(data.settings.copy(notifyUseBy = it)) }
            ReminderToggle("Ta med varer med passert dato", data.settings.notifyExpired, !model.busy) { model.settings(data.settings.copy(notifyExpired = it)) }
        }
        item { OutlinedTextField(days, { if (it.length <= 3 && it.all(Char::isDigit)) days = it }, Modifier.fillMaxWidth(),
            label = { Text("Varsle antall dager før dato") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            supportingText = { Text("1–365 dager.") }) }
        item { Button({ model.settings(data.settings.copy(warningDays = requireNotNull(days.toIntOrNull()))) },
            enabled = (days.toIntOrNull() ?: 0) in 1..365 && days.toIntOrNull() != data.settings.warningDays) { Text("Lagre varslingsgrense") } }
        item {
            Text("Telefonen bestemmer nøyaktig tidspunkt. Batterisparing kan forsinke varsler.", style = MaterialTheme.typography.bodySmall)
            TextButton({
                ReminderWorker.checkNow(context)
                model.notify("Varselsjekk startet. Varsler må være på, og lageret må ha varer innen grensen.")
            }, enabled = data.settings.reminders) { Text("Kontroller varsler nå") }
            TextButton({ context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)) }) {
                Text("Telefonens varslingsinnstillinger")
            }
        }
        item { HorizontalDivider(); Spacer(Modifier.height(16.dp)); Text("Sikkerhetskopi", style = MaterialTheme.typography.titleLarge) }
        item { LocalCopies(model) }
        item { Text("Ta med hele lageret, produktregisteret, bildene, hyllene og innstillingene til en annen telefon.") }
        item { Button({ backup.launch("Matlager-backup-${LocalDate.now()}.zip") }, Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Lagre sikkerhetskopi") } }
        item { OutlinedButton({ restore.launch(arrayOf("application/zip", "application/octet-stream")) }, Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Gjenopprett sikkerhetskopi") } }
        item { Text("Avinstallering fjerner lokale data. Lagre sikkerhetskopien utenfor appen før telefonbytte.", style = MaterialTheme.typography.bodySmall) }
        item { HorizontalDivider(); Spacer(Modifier.height(16.dp)); Text("Excel / CSV", style = MaterialTheme.typography.titleLarge) }
        item { Text("Eksporter beholdningen til Excel. CSV har ikke bilder og erstatter ikke en full sikkerhetskopi.") }
        item { OutlinedButton({ csvExport.launch("Matlager-${LocalDate.now()}.csv") }, Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Eksporter CSV") } }
        item { OutlinedButton({ csvImport.launch(arrayOf("text/*", "application/vnd.ms-excel", "application/octet-stream")) }, Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Importer CSV") } }
        item { Text("Import bruker Matlagers kolonner. Eksisterende varegruppe-ID-er hoppes over. Bruk redigering i appen for å endre eksisterende antall.", style = MaterialTheme.typography.bodySmall) }
        item { PrivacyInfo() }
        item { EraseStock(model,data) }
        item { Text("Matlager 1.6 familiebeta · Produktnavn fra Open Food Facts (ODbL)", style = MaterialTheme.typography.labelLarge) }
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
    Text("Automatiske kopier",style=MaterialTheme.typography.titleMedium)
    Text("Ved endringer oppdateres dagens kopi på telefonen. Appen beholder de siste sju dagene med kopier. Lagre også en ZIP utenfor appen før avinstallering eller telefonbytte.")
    if (notice.isNotBlank()) Text(notice,color=MaterialTheme.colorScheme.error)
    if (copies.isNotEmpty()) {
        TextButton({ expanded=!expanded }) { Text(if (expanded) "Skjul kopier" else "Vis lokale kopier (${copies.size})") }
        if (expanded) copies.forEach { file ->
            val date=java.text.SimpleDateFormat("dd.MM.yyyy HH:mm",java.util.Locale.ROOT).format(java.util.Date(file.lastModified()))
            TextButton({ model.prepareRestore(android.net.Uri.fromFile(file)) },enabled=!model.busy) {
                Text((if (file.name.startsWith("Før")) "Før sletting" else "Gjenopprett")+" · "+date)
            }
        }
    }
}

@Composable private fun EraseStock(model: MatlagerViewModel,data: Inventory) {
    var show by remember { mutableStateOf(false) }
    var keep by remember { mutableStateOf(true) }
    var answer by remember { mutableStateOf("") }
    OutlinedButton({ keep=true; answer=""; show=true },Modifier.fillMaxWidth(),enabled=!model.busy) {
        Text("Slett lager",color=MaterialTheme.colorScheme.error)
    }
    if (show) AlertDialog(onDismissRequest={ if (!model.busy) show=false },
        title={ Text("Slette lageret på denne telefonen?") },text={
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text("Du fjerner ${data.products.size} produkter, bilder, hyller og angrehistorikk. Deling avsluttes. Hvis du eier gruppen, stopper synk for alle. Andre beholder sine kopier.")
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Checkbox(keep,{ keep=it },enabled=!model.busy)
                    Text("Behold lokale kopier og ta en kopi før sletting")
                }
                if (!keep) Text("Alle automatiske kopier i appen slettes også.",color=MaterialTheme.colorScheme.error)
                Text("Eksporterte filer beholdes.")
                OutlinedTextField(answer,{ answer=it },label={ Text("Skriv SLETT") },singleLine=true)
            }
        },confirmButton={ TextButton({
            val backup=keep
            model.run("Lageret på telefonen er slettet",after={ show=false; model.home() }) { model.app.backup.eraseLocal(backup) }
        },enabled=!model.busy && answer.trim()=="SLETT") { Text("Slett lager",color=MaterialTheme.colorScheme.error) } },
        dismissButton={ TextButton({ show=false },enabled=!model.busy) { Text("Avbryt") } })
}

@Composable private fun PrivacyInfo() {
    var open by rememberSaveable { mutableStateOf(false) }
    val context=LocalContext.current
    TextButton({ open=!open }) { Text(if (open) "Skjul personvern" else "Personvern og deling") }
    if (open) Text(remember { context.assets.open("privacy.txt").bufferedReader().use { it.readText() } })
}

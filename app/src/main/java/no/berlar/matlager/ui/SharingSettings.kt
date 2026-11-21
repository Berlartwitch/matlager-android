package no.berlar.matlager.ui

import android.content.ClipData
import android.content.Intent
import android.content.ClipboardManager
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import no.berlar.matlager.sync.StockSharing

@Composable fun SharingSettings(model: MatlagerViewModel) {
    val sharing = model.sharing
    val session by sharing.sessions.collectAsState(null)
    val status by sharing.status.collectAsState()
    val context = LocalContext.current
    val clipboard = context.getSystemService(ClipboardManager::class.java)
    var joining by rememberSaveable { mutableStateOf(false) }
    var input by rememberSaveable { mutableStateOf("") }
    var stop by rememberSaveable { mutableStateOf(false) }
    val current = session
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Del lager", style = MaterialTheme.typography.titleLarge)
        Text("Begge kan legge til og ta ut varer. Lageret synkroniseres når begge har appen åpen og er på nett.")
        if (current == null) {
            Button({ model.run { sharing.start(StockSharing.newCode(),true) } },enabled = !model.busy) { Text("Opprett delingskode") }
            if (!joining) OutlinedButton({ joining = true }) { Text("Bruk en kode") }
            else {
                OutlinedTextField(input,{ input = it.take(80) },label = { Text("Delingskode") },singleLine = true)
                Text("Ved tilkobling deles og slås begge lagrene sammen, inkludert bilder.")
                Button({ model.run(after = { input = ""; joining = false }) { sharing.start(input,false) } },
                    enabled = !model.busy && StockSharing.cleanCode(input).matches(Regex("[a-f0-9]{32}"))) { Text("Koble sammen lagrene") }
            }
        } else {
            if (current.host) {
                Text(current.code.uppercase().chunked(4).joinToString("-"),fontFamily = FontFamily.Monospace)
                TextButton({
                    clipboard.setPrimaryClip(ClipData.newPlainText("Matlager",current.code))
                    model.notify("Koden er kopiert")
                }) { Text("Kopier kode") }
                OutlinedButton({
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,current.code)
                    context.startActivity(Intent.createChooser(send,"Send delingskoden"))
                }) { Text("Send kode") }
            }
            Text(status)
            TextButton({ stop = true }) { Text("Avslutt deling") }
        }
    }
    if (stop) AlertDialog(onDismissRequest = { stop = false },title = { Text("Avslutte delingen?") },
        text = { Text("Begge beholder sitt lokale lager. Ventende endringer blir ikke sendt etter frakobling.") },
        confirmButton = { TextButton({ model.run(after = { stop = false }) { sharing.stop(); sharing.prune() } }) { Text("Avslutt deling") } },
        dismissButton = { TextButton({ stop = false }) { Text("Avbryt") } })
}

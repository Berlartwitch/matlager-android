package no.berlar.matlager.ui

import android.content.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import no.berlar.matlager.sync.*

@Composable fun SharingSettings(model: MatlagerViewModel) {
    val sharing = model.sharing
    val session by sharing.sessions.collectAsState(null)
    val status by sharing.status.collectAsState()
    val profile by remember { model.repo.dao.observeProfile() }.collectAsState(null)
    val members by remember { sharing.access.map { GroupAccess.members(it) }.distinctUntilChanged() }.collectAsState(emptyList())
    val context = LocalContext.current
    var mode by rememberSaveable { mutableStateOf("") }
    var input by rememberSaveable { mutableStateOf("") }
    var relay by rememberSaveable { mutableStateOf("") }
    var custom by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable(profile?.name) { mutableStateOf(profile?.name.orEmpty()) }
    var stop by remember { mutableStateOf(false) }
    var decision by remember { mutableStateOf<Pair<Member,Boolean>?>(null) }
    val current = session
    Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Text("Navnet ditt",style=MaterialTheme.typography.titleLarge)
        OutlinedTextField(name,{ name=it.take(40) },Modifier.fillMaxWidth(),singleLine=true,label={ Text("Visningsnavn") })
        Text("Navnet vises i gruppen og på nye varer. Gamle registreringer beholder navnet.",style=MaterialTheme.typography.bodySmall)
        if (name.trim()!=profile?.name) Button({
            val value=name
            model.run("Navnet er lagret") { model.repo.rename(value); sharing.changes.value++ }
        },enabled=name.isNotBlank() && !model.busy) { Text("Lagre navn") }
        HorizontalDivider()
        Text("Del lager",style=MaterialTheme.typography.titleLarge)
        Text("Eieren godkjenner hver telefon. Åpne appen hos eieren og på telefonen som skal synke. Uten nett lagres endringene til neste gang.")
        if (current==null) {
            if (status.startsWith("Tilgangen")) Text(status)
            Text("Når du deler, kan alle godkjente medlemmer se og endre hele lageret, inkludert egne varer du allerede har lagt inn.")
            Text("Meldinger krypteres før de går via to offentlige testservere eller gruppens egen server.",style=MaterialTheme.typography.bodySmall)
            val ready=!model.busy && profile!=null && name.trim()==profile?.name
            if (mode=="") {
                Button({ mode="create" },enabled=ready) { Text("Opprett gruppe") }
                OutlinedButton({ mode="join" },enabled=ready) { Text("Bruk en kode") }
            } else {
                if (mode=="create") {
                    Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
                        Text("Bruk egen server",Modifier.weight(1f)); Switch(custom,{ custom=it })
                    }
                    if (custom) OutlinedTextField(relay,{ relay=it.take(480) },label={ Text("Serveradresse (wss://)") })
                    Button({
                        val url=if (custom) relay.trim() else ""
                        model.run(after={ mode=""; relay="" }) { sharing.start(host=true,relay=url) }
                    },enabled=ready && (!custom || relay.isNotBlank())) { Text("Opprett delingskode") }
                } else {
                    OutlinedTextField(input,{ input=it.take(920) },Modifier.fillMaxWidth(),label={ Text("Lim inn delingskoden") },maxLines=3)
                    val code=remember(input) { runCatching { GroupAccess.validate(input.trim()) }.getOrNull() }
                    if (code!=null) Text(GroupAccess.relay(code).takeIf { it.isNotEmpty() }?.let {
                        "Egen server hos ${java.net.URI(it).host}. Bli bare med hvis du stoler på eieren."
                    } ?: "Gruppen bruker de offentlige testserverne.")
                    else if (input.isNotBlank()) Text("Bruk hele koden fra versjon 1.6.")
                    Button({
                        model.run(after={ input=""; mode="" }) { sharing.start(requireNotNull(code),false) }
                    },enabled=ready && code!=null) { Text("Be om tilgang") }
                }
                TextButton({ mode=""; input=""; relay="" }) { Text("Avbryt") }
            }
        } else {
            val own=Member(current.device,profile?.name.orEmpty(),"")
            Text(status,style=MaterialTheme.typography.titleMedium)
            Text("Din kontrollkode · ${own.fingerprint}")
            if (current.host) {
                Text("Du eier lageret. Send delingskoden privat og sammenlign kontrollkoden med den andre telefonen før du godkjenner.")
                Row {
                    TextButton({
                        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Matlager",current.code))
                        model.notify("Koden er kopiert")
                    }) { Text("Kopier kode") }
                    OutlinedButton({
                        val send=Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,current.code)
                        context.startActivity(Intent.createChooser(send,"Send delingskoden"))
                    }) { Text("Send kode") }
                }
            } else Text("Vis kontrollkoden til eieren. Du kan fortsette å bruke lageret mens du venter.")
            Text("Medlemmer",style=MaterialTheme.typography.titleMedium)
            if (current.host) Text("${own.name} · Du er eier")
            for (member in members) {
                val pending=member.state=="pending"
                OutlinedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        val role=when {
                            pending -> "Ber om tilgang"
                            member.id==current.device -> "Deg"
                            member.state=="owner" || member.state=="waiting" -> "Eier"
                            else -> "Medlem"
                        }
                        Text("${member.name} · $role",style=MaterialTheme.typography.titleMedium)
                        Text(member.fingerprint,style=MaterialTheme.typography.bodySmall)
                        if (current.host) Row {
                            if (pending) TextButton({ decision=member to true }) { Text("Godkjenn") }
                            TextButton({ decision=member to false }) { Text(if (pending) "Avvis" else "Fjern",color=MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }
            TextButton({ stop=true }) { Text(if (current.host) "Avslutt deling for alle" else "Forlat gruppen") }
        }
    }
    decision?.let { (member,approve) ->
        ConfirmDialog(if (approve) "Gi ${member.name} tilgang?" else "Fjerne ${member.name}?",
            if (approve) "Kontroller at ${member.fingerprint} stemmer på telefonen. Denne personen får lese og endre hele lageret."
            else "Telefonen får ingen nye oppdateringer. Den beholder det den allerede har mottatt. Ny tilgang krever ny godkjenning.",
            if (approve) "Gi tilgang" else "Fjern tilgang",{ decision=null }) {
            model.run(after={ decision=null }) { sharing.decide(member.id,approve) }
        }
    }
    if (stop) ConfirmDialog("Avslutte deling?",
        if (current?.host==true) "Hele gruppen slutter å synke. Alle beholder hver sin kopi." else "Du beholder lageret på telefonen. Eieren kan fjerne deg fra listen.",
        "Avslutt deling",{ stop=false }) { model.run(after={ stop=false }) { sharing.stop(); sharing.prune() } }
}

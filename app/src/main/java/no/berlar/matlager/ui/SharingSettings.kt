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
    var scannedAddress by rememberSaveable { mutableStateOf("") }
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
        SyncControls(model,current)
        HorizontalDivider()
        Text("Del lager",style=MaterialTheme.typography.titleLarge)
        Text("Eieren godkjenner hver telefon og sender endringer videre. Uten internett kan dere synke på samme lokalnett. Åpne begge appene for raskest kontakt.")
        if (current==null) {
            if (status.startsWith("Tilgangen")) Text(status)
            Text("Når du deler, kan alle godkjente medlemmer se og endre hele lageret, inkludert egne varer du allerede har lagt inn.")
            Text("Ved nettdeling går krypterte meldinger via offentlige testservere eller gruppens egen server. Du kan velge kun lokalnett ovenfor.",style=MaterialTheme.typography.bodySmall)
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
                    ScanInvitation { code,ip -> input=code; scannedAddress=ip }
                    if (scannedAddress.isNotBlank()) Text("Lokal adresse fra QR-koden · $scannedAddress")
                    OutlinedTextField(input,{ input=it.take(920); scannedAddress="" },Modifier.fillMaxWidth(),label={ Text("Lim inn delingskoden") },maxLines=3)
                    val code=remember(input) { runCatching { GroupAccess.validate(input.trim()) }.getOrNull() }
                    if (code!=null) Text(GroupAccess.relay(code).takeIf { it.isNotEmpty() }?.let {
                        "Egen server hos ${java.net.URI(it).host}. Bli bare med hvis du stoler på eieren."
                    } ?: "Gruppen bruker de offentlige testserverne.")
                    else if (input.isNotBlank()) Text("Bruk hele koden fra versjon 1.7.")
                    Button({
                        val runtime=model.app.sync
                        runtime.change(runtime.options.value.copy(address=scannedAddress))
                        model.run(after={ input=""; mode=""; scannedAddress="" }) { sharing.start(requireNotNull(code),false) }
                    },enabled=ready && code!=null) { Text("Be om tilgang") }
                }
                TextButton({ mode=""; input=""; relay=""; scannedAddress="" }) { Text("Avbryt") }
            }
        } else {
            val own=Member(current.device,profile?.name.orEmpty(),"")
            Text(status,style=MaterialTheme.typography.titleMedium)
            Text("Din kontrollkode · ${own.fingerprint}")
            if (current.host) {
                Text("Du eier lageret. Send delingskoden privat og sammenlign kontrollkoden med den andre telefonen før du godkjenner.")
                val localAddress by model.app.sync.localAddress.collectAsState()
                ShowInvitation(current.code,localAddress)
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


@Composable private fun SyncControls(model: MatlagerViewModel, session:no.berlar.matlager.data.SyncSession?) {
    val runtime=model.app.sync
    val o by runtime.options.collectAsState()
    val lan by runtime.lan.collectAsState()
    val internet by runtime.internet.collectAsState()
    val last by runtime.lastRun.collectAsState()
    var address by rememberSaveable(o.address) { mutableStateOf(o.address) }
    var advanced by rememberSaveable { mutableStateOf(false) }
    Text("Synkronisering",style=MaterialTheme.typography.titleLarge)
    SelectField("Når skal appen synke?",o.minutes.toString(),listOf(
        "0" to "Kun når appen er åpen","15" to "Også i bakgrunnen · 15 min",
        "30" to "Også i bakgrunnen · 30 min","60" to "Også i bakgrunnen · 60 min"
    )) { runtime.change(o.copy(minutes=it.toInt())) }
    if (o.minutes>0) {
        Text("Android kan utsette bakgrunnssynk for å spare batteri. Velg bakgrunnssynk på hver telefon, også hos eieren.",style=MaterialTheme.typography.bodySmall)
        if (last>0) Text("Siste bakgrunnsforsøk · "+java.text.SimpleDateFormat("dd.MM HH:mm",java.util.Locale.ROOT).format(java.util.Date(last)),style=MaterialTheme.typography.bodySmall)
    }
    Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
        Text("Kun lokalnett",Modifier.weight(1f))
        Switch(o.lanOnly,{ runtime.change(o.copy(lanOnly=it)) })
    }
    if (o.lanOnly) Text("Ingen lagersynk via server. Telefonene må nå hverandre på lokalnettet samtidig.",style=MaterialTheme.typography.bodySmall)
    else {
        Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
            Text("Kun Wi-Fi for synk over internett",Modifier.weight(1f))
            Switch(o.wifiOnly,{ runtime.change(o.copy(wifiOnly=it)) })
        }
        Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
            Text("Mellomlagre krypterte oppdateringer",Modifier.weight(1f))
            Switch(o.mailbox,{ runtime.change(o.copy(mailbox=it)) })
        }
        Text(if (o.mailbox) "Serveren bes om å beholde oppdateringer i opptil 24 timer. Da kan dere synke på ulike tidspunkt. Aktiver på begge telefonene. Eieren må fortsatt synke innimellom."
            else "Denne telefonen sender bare direkte. Allerede sendte meldinger og meldinger andre har mellomlagret, kan fortsatt komme fram.",style=MaterialTheme.typography.bodySmall)
    }
    if (session!=null) {
        Text(lan.ifBlank { "Ser etter lokalnett …" },style=MaterialTheme.typography.bodyMedium)
        if (!o.lanOnly) Text(internet,style=MaterialTheme.typography.bodyMedium)
        OutlinedButton({ runtime.now(); model.notify("Prøver å synke nå") }) { Text("Synk nå") }
        if (!session.host) {
            TextButton({ advanced=!advanced }) { Text("Finner du ikke eieren på lokalnettet?") }
            if (advanced) {
                Text("Skriv adressen som vises hos eieren, for eksempel 192.168.1.45:41737. Tøm feltet for automatisk søk.")
                OutlinedTextField(address,{ address=it.take(32) },label={ Text("Eierens lokale adresse") },singleLine=true)
                Button({ runtime.change(o.copy(address=address.trim())) },enabled=address!=o.address &&
                    (address.isBlank() || runCatching { LocalLink.address(address) }.isSuccess)) { Text("Lagre adresse") }
            }
        }
    }
}

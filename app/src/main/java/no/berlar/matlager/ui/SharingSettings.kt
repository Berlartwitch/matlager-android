package no.berlar.matlager.ui

import no.berlar.matlager.language.*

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
        Text(Words.YOUR_NAME(),style=MaterialTheme.typography.titleLarge)
        OutlinedTextField(name,{ name=it.take(40) },Modifier.fillMaxWidth(),singleLine=true,label={ Text(Words.DISPLAY_NAME()) })
        Text(Words.YOUR_NAME_APPEARS_IN_THE_GROUP(),style=MaterialTheme.typography.bodySmall)
        if (name.trim()!=profile?.name) Button({
            val value=name
            model.run(Words.NAME_SAVED()) { model.repo.rename(value); sharing.changes.value++ }
        },enabled=name.isNotBlank() && !model.busy) { Text(Words.SAVE_NAME()) }
        HorizontalDivider()
        SyncControls(model,current)
        HorizontalDivider()
        Text(Words.SHARE_INVENTORY(),style=MaterialTheme.typography.titleLarge)
        Text(Words.THE_OWNER_APPROVES_EACH_PHONE_AND())
        if (current==null) {
            if (status.key == Words.ACCESS_ENDED || status.key == Words.ACCESS_REMOVED) Text(status.render())
            Text(Words.ALL_APPROVED_MEMBERS_CAN_VIEW_AND())
            Text(Words.INTERNET_SHARING_SENDS_ENCRYPTED_MESSAGES_VIA(),style=MaterialTheme.typography.bodySmall)
            val ready=!model.busy && profile!=null && name.trim()==profile?.name
            if (mode=="") {
                Button({ mode="create" },enabled=ready) { Text(Words.CREATE_GROUP()) }
                OutlinedButton({ mode="join" },enabled=ready) { Text(Words.USE_A_CODE()) }
            } else {
                if (mode=="create") {
                    Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
                        Text(Words.USE_OWN_SERVER(),Modifier.weight(1f)); Switch(custom,{ custom=it })
                    }
                    if (custom) OutlinedTextField(relay,{ relay=it.take(480) },label={ Text(Words.SERVER_ADDRESS_WSS()) })
                    Button({
                        val url=if (custom) relay.trim() else ""
                        model.run(after={ mode=""; relay="" }) { sharing.start(host=true,relay=url) }
                    },enabled=ready && (!custom || relay.isNotBlank())) { Text(Words.CREATE_SHARING_CODE()) }
                } else {
                    ScanInvitation { code,ip -> input=code; scannedAddress=ip }
                    if (scannedAddress.isNotBlank()) Text(Words.LOCAL_ADDRESS_FROM_QR_CODE(scannedAddress))
                    OutlinedTextField(input,{ input=it.take(920); scannedAddress="" },Modifier.fillMaxWidth(),label={ Text(Words.PASTE_SHARING_CODE()) },maxLines=3)
                    val code=remember(input) { runCatching { GroupAccess.validate(input.trim()) }.getOrNull() }
                    if (code!=null) Text(GroupAccess.relay(code).takeIf { it.isNotEmpty() }?.let {
                        Words.CUSTOM_SERVER_AT_ONLY_JOIN_IF(java.net.URI(it).host)
                    } ?: Words.THIS_GROUP_USES_PUBLIC_TEST_SERVERS())
                    else if (input.isNotBlank()) Text(Words.USE_THE_FULL_CODE_FROM_VERSION())
                    Button({
                        val runtime=model.app.sync
                        runtime.change(runtime.options.value.copy(address=scannedAddress))
                        model.run(after={ input=""; mode=""; scannedAddress="" }) { sharing.start(requireNotNull(code),false) }
                    },enabled=ready && code!=null) { Text(Words.REQUEST_ACCESS()) }
                }
                TextButton({ mode=""; input=""; relay=""; scannedAddress="" }) { Text(Words.CANCEL()) }
            }
        } else {
            val own=Member(current.device,profile?.name.orEmpty(),"")
            Text(status.render(),style=MaterialTheme.typography.titleMedium)
            Text(Words.YOUR_VERIFICATION_CODE(own.fingerprint))
            if (current.host) {
                Text(Words.YOU_OWN_THIS_INVENTORY_SEND_THE())
                val localAddress by model.app.sync.localAddress.collectAsState()
                ShowInvitation(current.code,localAddress)
                Row {
                    TextButton({
                        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Matlager",current.code))
                        model.notify(Words.CODE_COPIED())
                    }) { Text(Words.COPY_CODE()) }
                    OutlinedButton({
                        val send=Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,current.code)
                        context.startActivity(Intent.createChooser(send,Words.SEND_SHARING_CODE()))
                    }) { Text(Words.SEND_CODE()) }
                }
            } else Text(Words.SHOW_YOUR_VERIFICATION_CODE_TO_THE())
            Text(Words.MEMBERS(),style=MaterialTheme.typography.titleMedium)
            if (current.host) Text(Words.OWNER_NAME(own.name))
            for (member in members) {
                val pending=member.state=="pending"
                OutlinedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        val role=when {
                            pending -> Words.REQUESTING_ACCESS()
                            member.id==current.device -> Words.YOU()
                            member.state=="owner" || member.state=="waiting" -> Words.OWNER()
                            else -> Words.MEMBER()
                        }
                        val displayName = if (member.state == "waiting") Words.OWNER() else member.name
                        Text("$displayName · $role",style=MaterialTheme.typography.titleMedium)
                        Text(member.fingerprint,style=MaterialTheme.typography.bodySmall)
                        if (current.host) Row {
                            if (pending) TextButton({ decision=member to true }) { Text(Words.APPROVE()) }
                            TextButton({ decision=member to false }) { Text(if (pending) Words.DECLINE() else Words.REMOVE(),color=MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }
            TextButton({ stop=true }) { Text(if (current.host) Words.STOP_SHARING_FOR_EVERYONE() else Words.LEAVE_GROUP()) }
        }
    }
    decision?.let { (member,approve) ->
        ConfirmDialog(if (approve) Words.APPROVE_QUESTION(member.name) else Words.REMOVE_QUESTION(member.name),
            if (approve) Words.VERIFY_MEMBER(member.fingerprint)
            else Words.THIS_PHONE_WILL_STOP_RECEIVING_UPDATES(),
            if (approve) Words.GRANT_ACCESS() else Words.REMOVE_ACCESS(),{ decision=null }) {
            model.run(after={ decision=null }) { sharing.decide(member.id,approve) }
        }
    }
    if (stop) ConfirmDialog(Words.STOP_SHARING_QUESTION(),
        if (current?.host==true) Words.SYNC_STOPS_FOR_THE_WHOLE_GROUP() else Words.YOUR_INVENTORY_STAYS_ON_THIS_PHONE(),
        Words.STOP_SHARING(),{ stop=false }) { model.run(after={ stop=false }) { sharing.stop(); sharing.prune() } }
}


@Composable private fun SyncControls(model: MatlagerViewModel, session:no.berlar.matlager.data.SyncSession?) {
    val runtime=model.app.sync
    val o by runtime.options.collectAsState()
    val lan by runtime.lan.collectAsState()
    val internet by runtime.internet.collectAsState()
    val last by runtime.lastRun.collectAsState()
    var address by rememberSaveable(o.address) { mutableStateOf(o.address) }
    var advanced by rememberSaveable { mutableStateOf(false) }
    Text(Words.SYNC(),style=MaterialTheme.typography.titleLarge)
    SelectField(Words.WHEN_SHOULD_THE_APP_SYNC(),o.minutes.toString(),listOf(
        "0" to Words.ONLY_WHEN_THE_APP_IS_OPEN(),"15" to Words.ALSO_IN_BACKGROUND_15_MIN(),
        "30" to Words.ALSO_IN_BACKGROUND_30_MIN(),"60" to Words.ALSO_IN_BACKGROUND_60_MIN()
    )) { runtime.change(o.copy(minutes=it.toInt())) }
    if (o.minutes>0) {
        Text(Words.BACKGROUND_HELP(),style=MaterialTheme.typography.bodySmall)
        if (last>0) Text(Words.LAST_BACKGROUND_ATTEMPT()+java.text.SimpleDateFormat("dd.MM HH:mm",java.util.Locale.ROOT).format(java.util.Date(last)),style=MaterialTheme.typography.bodySmall)
    }
    Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
        Text(Words.LOCAL_NETWORK_ONLY(),Modifier.weight(1f))
        Switch(o.lanOnly,{ runtime.change(o.copy(lanOnly=it)) })
    }
    if (o.lanOnly) Text(Words.SERVER_SYNC_IS_OFF_BOTH_PHONES(),style=MaterialTheme.typography.bodySmall)
    else {
        Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
            Text(Words.WI_FI_ONLY_FOR_INTERNET_SYNC(),Modifier.weight(1f))
            Switch(o.wifiOnly,{ runtime.change(o.copy(wifiOnly=it)) })
        }
        Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
            Text(Words.TEMPORARILY_STORE_ENCRYPTED_UPDATES(),Modifier.weight(1f))
            Switch(o.mailbox,{ runtime.change(o.copy(mailbox=it)) })
        }
        Text(if (o.mailbox) Words.MAILBOX_HELP()
            else Words.DIRECT_HELP(),style=MaterialTheme.typography.bodySmall)
    }
    if (session!=null) {
        Text(lan.render().ifBlank { Words.LOOKING_FOR_A_LOCAL_NETWORK() },style=MaterialTheme.typography.bodyMedium)
        if (!o.lanOnly) Text(internet.render(),style=MaterialTheme.typography.bodyMedium)
        OutlinedButton({ runtime.now(); model.notify(Words.TRYING_TO_SYNC_NOW()) }) { Text(Words.SYNC_NOW()) }
        if (!session.host) {
            TextButton({ advanced=!advanced }) { Text(Words.CAN_T_FIND_THE_OWNER_ON()) }
            if (advanced) {
                Text(Words.ENTER_THE_ADDRESS_ON_THE_OWNER())
                OutlinedTextField(address,{ address=it.take(32) },label={ Text(Words.OWNER_S_LOCAL_ADDRESS()) },singleLine=true)
                Button({ runtime.change(o.copy(address=address.trim())) },enabled=address!=o.address &&
                    (address.isBlank() || runCatching { LocalLink.address(address) }.isSuccess)) { Text(Words.SAVE_ADDRESS()) }
            }
        }
    }
}

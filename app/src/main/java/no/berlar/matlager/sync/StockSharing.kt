package no.berlar.matlager.sync

import no.berlar.matlager.language.*

import android.os.SystemClock
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import no.berlar.matlager.MatlagerApplication
import no.berlar.matlager.data.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest


class StockSharing(private val repo: InventoryRepository, private val photos: PhotoStore, private val folder: File) {
    constructor(app: MatlagerApplication) : this(app.repository, app.photos, File(app.filesDir,"sync-checkpoints"))
    private val dao = repo.dao
    val sessions = dao.observeSync()
    val status = MutableStateFlow(Words.WAITING_FOR_THE_GROUP.notice())
    private val photoHashes = mutableMapOf<String,String>()
    private data class Contact(val at: Long,val digest: String)
    private val contacts = mutableMapOf<String,Contact>()
    private val requestedPhotos = mutableMapOf<String,Set<String>>()

    companion object {
        private fun ByteArray.hex() = joinToString("") { "%02x".format(it) }
        private fun hash(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).hex()
    }

    val access = dao.observeAccess()
    val changes = MutableStateFlow(0L)
    private var advertised=""
    private var advertisedAt=0L
    private fun reset() { advertised=""; requestedPhotos.clear(); contacts.clear(); photoHashes.clear() }

    suspend fun start(raw: String = "", host: Boolean, relay: String = "") = repo.write {
        require(dao.syncSession() == null) { Words.STOP_EXISTING_SHARING_FIRST() }
        val keys = GroupAccess.generate()
        val code = if (host) GroupAccess.invite(keys,relay) else GroupAccess.validate(raw.trim())
        val device = GroupAccess.id(keys.getString("pub"))
        if (!host) {
            val owner = GroupAccess.owner(code)
            GroupAccess.peers(keys).put(GroupAccess.id(owner),JSONObject().put("pub",owner)
                .put("name","Eier").put("state","waiting"))
        }
        repo.profileName()
        reset()
        dao.saveAccess(AccessKeys(payload=keys.toString()))
        dao.putSync(SyncSession(code=code,host=host,device=device))
        status.value = if (host) Words.WAITING_FOR_MEMBERS.notice() else Words.WAITING_FOR_OWNER_APPROVAL.notice()
        code
    }

    suspend fun decide(id: String, approve: Boolean) {
        repo.write {
            require(dao.syncSession()?.host == true) { Words.ONLY_THE_OWNER_CAN_CHANGE_ACCESS() }
            val k = JSONObject(requireNotNull(dao.access()).payload)
            val peer = GroupAccess.peers(k).getJSONObject(id)
            require(peer.getString("state") in (if (approve) listOf("pending") else listOf("pending","active")))
            peer.put("state",if (approve) "active" else "removed")
            if (!approve) {
                contacts.remove(id); requestedPhotos.remove(id)
                peer.put("name","Fjernet").put("notify",true)
            }
            dao.saveAccess(AccessKeys(payload=k.toString()))
            status.value = if (approve) Words.MEMBER_APPROVED.notice() else Words.ACCESS_REMOVED.notice()
        }
        changes.value++
    }

    suspend fun stop() = repo.write {
        dao.unlinkSync(); dao.clearAccess(); reset(); status.value = Words.SHARING_STOPPED.notice()
    }

    // Only the owner forwards stock. Check the current access list inside the same
    // transaction as each read, merge and encryption, including retries and photos.
    suspend fun exchange(code: String, input: String?, mailbox:Boolean=false, force:Boolean=false): List<String> = repo.write {
        val session = dao.syncSession()?.takeIf { it.code==code } ?: return@write emptyList()
        val k = JSONObject(requireNotNull(dao.access()).payload)
        val peers = GroupAccess.peers(k)
        val name = repo.profileName()
        val results = mutableListOf<String>()
        fun send(peer: JSONObject,kind: String,body: JSONObject? = null) {
            val packet = JSONObject().put("kind",kind).put("name",if (kind=="removed") "Eier" else name)
            if (kind=="data") {
                packet.put("body",requireNotNull(body))
                if (session.host) packet.put("list",GroupAccess.roster(k,name))
            }
            results.add(GroupAccess.seal(k,code,peer.getString("pub"),packet))
        }
        fun deliver(messages: List<String>) {
            for (msg in messages) {
                val body = JSONObject(msg)
                for (id in peers.keys()) {
                    val peer = peers.getJSONObject(id)
                    if (peer.getString("state")!="active") continue
                    if (body.optString("to").let { it.isEmpty() || it==id }) send(peer,"data",body)
                }
            }
        }
        if (input == null) {
            if (!session.host && peers.getJSONObject(GroupAccess.id(GroupAccess.owner(code))).getString("state")=="waiting") {
                send(peers.getJSONObject(GroupAccess.id(GroupAccess.owner(code))),"join")
                status.value = Words.WAITING_FOR_OWNER_APPROVAL.notice()
            } else {
                val hello=exchangeStock(code,null)
                val digest=JSONObject(hello.single()).getString("digest")
                val stamp=digest+name+(if (session.host) GroupAccess.roster(k,name).toString() else "")
                val now=SystemClock.elapsedRealtime()
                if (mailbox && (force || advertised!=stamp || now-advertisedAt>6*60*60*1000L)) {
                    // Send an independently usable snapshot even when the recipient is asleep.
                    val state=readState(digest)
                    val stock=JSONObject(hello.single()).put("type","stock").put("rows",state.encode())
                    val files=JSONObject()
                    var budget=512L*1024
                    for (key in pictureFiles(state.inventory())) {
                        val file=photos.file(key) ?: continue
                        if (file.isFile && file.length()<=budget) {
                            files.put(key,Base64.encodeToString(file.readBytes(),Base64.NO_WRAP))
                            budget-=file.length()
                        }
                    }
                    stock.put("inline",files)
                    // Once a peer has the same stock, a small receipt is enough to
                    // convey membership updates. Re-send full state if it falls behind.
                    for (id in peers.keys()) {
                        val peer=peers.getJSONObject(id)
                        if (peer.getString("state")!="active") continue
                        if (peer.optString("seenDigest")==digest)
                            send(peer,"data",JSONObject(hello.single()).put("type","ack").put("to",id))
                        else send(peer,"data",stock)
                    }
                    advertised=stamp; advertisedAt=now
                } else deliver(hello)
                if (session.host) for (id in peers.keys()) {
                    val p = peers.getJSONObject(id)
                    if (p.optBoolean("notify") || (mailbox && force && p.optString("state")=="removed")) { send(p,"removed"); p.remove("notify") }
                }
            }
        } else {
            val wire = JSONObject(input)
            if (wire.optString("to")!=session.device) return@write emptyList()
            val pub = wire.getString("pub")
            if (!session.host && pub!=GroupAccess.owner(code)) return@write emptyList()
            val msg = GroupAccess.open(k,code,wire)
            val sender = wire.getString("device")
            val kind = msg.getString("kind")
            val alias = GroupAccess.name(msg.getString("name"))
            val peer = peers.optJSONObject(sender) ?: run {
                if (!session.host || kind!="join" || peers.keys().asSequence().count {
                        peers.getJSONObject(it).getString("state")=="pending"
                    } >= 64) return@write emptyList()
                JSONObject().put("pub",pub).put("state","pending").also { peers.put(sender,it) }
            }
            require(peer.getString("pub")==pub)
            val seq = msg.getLong("seq")
            // Retained snapshots, receipts and photo replies can arrive out of order.
            // Use the authenticated inner type, never the untrusted routing hint.
            val lane=if (kind=="data") msg.getJSONObject("body").getString("type") else kind
            require(lane in setOf("join","removed","hello","ack","request","need","photos","stock"))
            if (seq<=peer.optLong("last_"+lane,0)) return@write emptyList()
            peer.put("last_"+lane,seq)
            val newest=seq>peer.optLong("last",0)
            if (newest) {
                peer.put("last",seq)
                if (peer.getString("state")!="removed") peer.put("name",alias)
            }
            when {
                session.host && peer.getString("state")=="removed" -> send(peer,"removed")
                session.host && peer.getString("state")=="pending" -> status.value = Words.NEW_REQUEST_UNDER_SHARE_INVENTORY.notice()
                !session.host && kind=="removed" -> {
                    dao.unlinkSync(); dao.clearAccess(); reset()
                    status.value = Words.ACCESS_ENDED.notice()
                    return@write emptyList()
                }
                session.host && kind=="join" -> deliver(exchangeStock(code,null))
                kind=="data" -> {
                    if (!session.host) {
                        val list = msg.getJSONObject("list")
                        require(list.has(session.device) && list.has(sender))
                        for (id in list.keys()) {
                            GroupAccess.name(list.getJSONObject(id).getString("name"))
                            require(list.getJSONObject(id).getString("state") in setOf("active","owner"))
                        }
                        if (newest || !k.has("list")) k.put("list",list)
                        peer.put("state","active")
                    }
                    require(peer.getString("state")=="active")
                    val body = msg.getJSONObject("body")
                    require(body.getString("device")==sender)
                    if (newest) peer.put("seenDigest",body.getString("digest"))
                    // Keep photo requests across worker shutdowns and process restarts.
                    peer.optJSONArray("wanted")?.let { a ->
                        requestedPhotos[sender]=(0 until a.length()).map { a.getString(it) }.toSet()
                    }
                    deliver(exchangeStock(code,body.toString()))
                    val wanted=requestedPhotos[sender]
                    if (wanted==null) peer.remove("wanted") else peer.put("wanted",JSONArray(wanted.toList()))
                }
            }
        }
        dao.saveAccess(AccessKeys(payload=k.toString()))
        results
    }

    private fun putFile(file: File, bytes: ByteArray) {
        if (file.isFile) return
        file.parentFile?.mkdirs()
        val temp = File.createTempFile("stock-", ".part", file.parentFile)
        try {
            FileOutputStream(temp).use { it.write(bytes); it.fd.sync() }
            check(temp.renameTo(file) || file.isFile) { Words.COULD_NOT_SAVE_SYNC_DATA() }
        } finally { temp.delete() }
    }

    private suspend fun current(): Inventory {
        val i = dao.snapshot()
        val p = i.products.map { product ->
            val name = product.imageFile ?: return@map product
            val hashed = photoHashes.getOrPut(name) {
                val bytes = requireNotNull(photos.file(name)).readBytes()
                val target = hash(bytes) + ".jpg"
                putFile(requireNotNull(photos.file(target)), bytes)
                target
            }
            product.copy(imageFile = hashed)
        }
        return GroupStock.shared(i.copy(products = p))
    }

    private suspend fun replace(old: Inventory, next: Inventory) {
        if (old == next) return
        InventoryJson.validate(next)
        dao.clearBatches(); dao.clearProducts(); dao.clearLocations(); dao.clearAreas(); dao.clearSeen()
        next.areas.forEach { dao.insertArea(it) }; next.locations.forEach { dao.insertLocation(it) }
        next.products.forEach { dao.insertProduct(it) }; next.batches.forEach { dao.insertBatch(it) }
        next.seenBatchIds.forEach { dao.markSeen(SeenBatch(it)) }
    }

    private fun readState(key: String?): GroupStock {
        if (key == null) return GroupStock()
        val file = File(folder,key)
        return GroupStock.decode(JSONArray(file.readText()))
    }

    private suspend fun saveState(session: SyncSession, state: GroupStock): String {
        val bytes = state.encode().toString().toByteArray()
        require(bytes.size < 30 * 1024 * 1024) { Words.INVENTORY_TOO_LARGE_FOR_GROUP_SYNC() }
        val digest = hash(bytes)
        if (digest != session.base) {
            putFile(File(folder,digest),bytes)
            dao.putSync(session.copy(base = digest))
        }
        return digest
    }

    private fun pictureFiles(stock: Inventory) = stock.products.mapNotNull { it.imageFile }.toSet().also { names ->
        require(names.all { it.matches(Regex("[0-9a-f]{64}\\.jpg")) })
    }

    private fun sendPhotos(request: JSONObject, allowed: Set<String>): JSONObject {
        val names = request.getJSONArray("names")
        require(names.length() in 1..12)
        val files = JSONObject()
        var size = 0L
        for (i in 0 until names.length()) {
            val name = names.getString(i)
            require(name in allowed)
            val file = requireNotNull(photos.file(name))
            if (i > 0 && size + file.length() > 2L * 1024 * 1024) break
            require(file.length() <= 20L * 1024 * 1024) { Words.PHOTO_TOO_LARGE_TO_SYNC() }
            size += file.length()
            files.put(name,Base64.encodeToString(file.readBytes(),Base64.NO_WRAP))
        }
        return files
    }

    private fun receivePhotos(sender: String, files: JSONObject) {
        val wanted = requestedPhotos[sender] ?: return
        require(files.length() in 1..12)
        for (name in files.keys()) {
            if (name !in wanted) continue
            val bytes = Base64.decode(files.getString(name),Base64.DEFAULT)
            require(hash(bytes) + ".jpg" == name)
            putFile(requireNotNull(photos.file(name)),bytes)
        }
    }

    // Each digest acknowledges the complete saved state. A missed message is retried
    // on the next announcement, including any newer edits. The owner forwards it only to approved devices.
    private suspend fun exchangeStock(code: String, input: String?): List<String> {
        val session = dao.syncSession()?.takeIf { it.code == code } ?: return emptyList()
        val message = input?.let { JSONObject(it) }
        val sender = message?.getString("device").orEmpty()
        if (message != null) {
            require(message.getInt("v") == 2 && sender.matches(Regex("[0-9a-f-]{36}")))
            val target = message.optString("to")
            if (sender == session.device || (target.isNotEmpty() && target != session.device)) return emptyList()
        }
        val state = readState(session.base)
        val local = current()
        state.record(state.inventory(),local,session.device)
        var digest = saveState(session,state)
        val out = mutableListOf<String>()
        fun packet(type: String, to: String = sender) = JSONObject().put("v",2).put("type",type)
            .put("device",session.device).put("to",to).put("digest",digest)
        fun sendStock() { out.add(packet("stock").put("rows",state.encode()).toString()) }
        val now = SystemClock.elapsedRealtime()
        contacts.entries.removeAll { now - it.value.at > 65000L }
        if (message == null) {
            out.add(packet("hello","").toString())
        } else {
            val remote = message.getString("digest")
            require(remote.matches(Regex("[0-9a-f]{64}")))
            contacts[sender] = Contact(now,remote)
            when (message.getString("type")) {
                "hello" -> if (remote == digest) out.add(packet("ack").toString()) else sendStock()
                "ack" -> if (remote != digest) sendStock()
                "request" -> sendStock()
                "need" -> out.add(packet("photos").put("files",sendPhotos(message,pictureFiles(local))).toString())
                "photos" -> {
                    receivePhotos(sender,message.getJSONObject("files"))
                    out.add(packet("request").toString())
                }
                "stock" -> {
                    val other = GroupStock.decode(message.getJSONArray("rows"))
                    require(hash(other.encode().toString().toByteArray()) == remote)
                    state.merge(other)
                    val merged = state.inventory()
                    val allowed=pictureFiles(merged)
                    message.optJSONObject("inline")?.let { files ->
                        for (name in files.keys()) {
                            if (name !in allowed || photos.file(name)?.isFile==true) continue
                            val bytes=Base64.decode(files.getString(name),Base64.DEFAULT)
                            require(hash(bytes)+".jpg"==name)
                            putFile(requireNotNull(photos.file(name)),bytes)
                        }
                    }
                    val missing = allowed.filter { photos.file(it)?.isFile != true }.take(12)
                    if (missing.isNotEmpty()) {
                        requestedPhotos[sender] = missing.toSet()
                        out.add(packet("need").put("names",JSONArray(missing)).toString())
                    } else {
                        requestedPhotos.remove(sender)
                        val previous = digest
                        replace(local,merged)
                        digest = saveState(session,state)
                        if (digest == remote) out.add(packet("ack").toString()) else sendStock()
                        if (digest != previous) out.add(packet("hello","").toString())
                    }
                }
            }
        }
        val count = contacts.size
        val confirmed = contacts.values.count { it.digest == digest }
        status.value = when {
            count == 0 -> if (session.host) Words.WAITING_FOR_MEMBERS_TO_CONFIRM.notice() else Words.WAITING_FOR_OWNER_CHANGES_SAVED_ON.notice()
            requestedPhotos.keys.any { it in contacts } -> Words.FETCHING_PHOTOS.notice()
            confirmed < count -> Words.SYNC_PROGRESS.notice(confirmed, count)
            count == 1 -> Words.ONE_PHONE_CONFIRMED_THE_SAME_INVENTORY.notice()
            else -> Words.PHONES_CONFIRMED_THE_SAME_INVENTORY.notice(count)
        }
        return out
    }

    suspend fun prune() = repo.write {
        val active = dao.syncSession()?.base
        folder.listFiles()?.filterNot { it.name == active }?.forEach { it.delete() }
    }
}

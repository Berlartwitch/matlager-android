package no.berlar.matlager.sync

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
import java.security.SecureRandom

class StockSharing(private val repo: InventoryRepository, private val photos: PhotoStore, private val folder: File) {
    constructor(app: MatlagerApplication) : this(app.repository, app.photos, File(app.filesDir,"sync-checkpoints"))
    private val dao = repo.dao
    val sessions = dao.observeSync()
    val status = MutableStateFlow("Venter på andre i gruppen")
    private val photoHashes = mutableMapOf<String,String>()
    private data class Contact(val at: Long,val digest: String)
    private val contacts = mutableMapOf<String,Contact>()
    private val requestedPhotos = mutableMapOf<String,Set<String>>()

    companion object {
        private const val MAX_PACKET = 48 * 1024 * 1024
        fun newCode(): String = ByteArray(16).also { SecureRandom().nextBytes(it) }.hex()
        fun cleanCode(raw: String) = raw.filterNot { it.isWhitespace() || it == '-' }.lowercase()
        private fun ByteArray.hex() = joinToString("") { "%02x".format(it) }
        private fun hash(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).hex()
    }

    suspend fun start(raw: String, host: Boolean) = repo.write {
        val code = cleanCode(raw)
        require(code.matches(Regex("[0-9a-f]{32}"))) { "Koden skal inneholde 32 tegn. Kopier hele koden." }
        require(dao.syncSession() == null) { "Avslutt eksisterende deling først." }
        requestedPhotos.clear()
        contacts.clear()
        dao.putSync(SyncSession(code = code, host = host))
        status.value = "Venter på den andre telefonen"
    }

    suspend fun stop() = repo.write { dao.unlinkSync(); contacts.clear(); requestedPhotos.clear(); status.value = "Deling avsluttet" }

    private fun putFile(file: File, bytes: ByteArray) {
        if (file.isFile) return
        file.parentFile?.mkdirs()
        val temp = File.createTempFile("stock-", ".part", file.parentFile)
        try {
            FileOutputStream(temp).use { it.write(bytes); it.fd.sync() }
            check(temp.renameTo(file) || file.isFile) { "Kunne ikke lagre synkdata." }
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
        require(bytes.size < MAX_PACKET - 1024) { "Lageret er for stort for gruppesynk." }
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
            require(file.length() <= 24L * 1024 * 1024) { "Bildet er for stort for synk." }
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
    // on the next announcement, including any newer edits. Any member can forward it.
    suspend fun exchange(code: String, input: String?): List<String> = repo.write {
        val session = dao.syncSession()?.takeIf { it.code == code } ?: return@write emptyList()
        val message = input?.let { JSONObject(it) }
        val sender = message?.getString("device").orEmpty()
        if (message != null) {
            require(message.getInt("v") == 2 && sender.matches(Regex("[0-9a-f-]{36}")))
            val target = message.optString("to")
            if (sender == session.device || (target.isNotEmpty() && target != session.device)) return@write emptyList()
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
                    val missing = pictureFiles(merged).filter { photos.file(it)?.isFile != true }.take(12)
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
            count == 0 -> "Tilkoblet nettet. Venter på andre i gruppen."
            requestedPhotos.keys.any { it in contacts } -> "Henter bilder …"
            confirmed < count -> "Synkroniserer med gruppen · $confirmed av $count har bekreftet"
            count == 1 -> "Synkronisert med 1 annen telefon"
            else -> "Synkronisert med $count andre telefoner"
        }
        out
    }

    suspend fun prune() = repo.write {
        val active = dao.syncSession()?.base
        folder.listFiles()?.filterNot { it.name == active }?.forEach { it.delete() }
    }
}

package no.berlar.matlager.sync

import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import no.berlar.matlager.MatlagerApplication
import no.berlar.matlager.data.*
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.security.SecureRandom

class StockSharing(private val repo: InventoryRepository, private val photos: PhotoStore, private val folder: File) {
    constructor(app: MatlagerApplication) : this(app.repository, app.photos, File(app.filesDir,"sync-checkpoints"))
    private val dao = repo.dao
    val sessions = dao.observeSync()
    val status = MutableStateFlow("Venter på den andre telefonen")
    private val photoHashes = mutableMapOf<String,String>()
    private var requestedPhotos = emptySet<String>()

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
        requestedPhotos = emptySet()
        dao.putSync(SyncSession(code = code, host = host))
        status.value = "Venter på den andre telefonen"
    }

    suspend fun stop() = repo.write { dao.unlinkSync(); status.value = "Deling avsluttet" }

    private fun putFile(file: File, bytes: ByteArray) {
        if (file.isFile) return
        file.parentFile?.mkdirs()
        val temp = File.createTempFile("stock-", ".part", file.parentFile)
        try {
            FileOutputStream(temp).use { it.write(bytes); it.fd.sync() }
            check(temp.renameTo(file) || file.isFile) { "Kunne ikke lagre synkdata." }
        } finally { temp.delete() }
    }

    private fun remember(stock: Inventory): String {
        val bytes = InventoryJson.encode(stock).toByteArray()
        val key = hash(bytes)
        putFile(File(folder,key), bytes)
        return key
    }

    private fun load(key: String?) = if (key == null) Inventory() else InventoryJson.decode(File(folder,key).readText())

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
        return StockMerge.shared(i.copy(products = p))
    }

    private fun envelope(type: String, s: SyncSession, n: Long = s.sequence) =
        JSONObject().put("v",1).put("type",type).put("device",s.device).put("n",n)

    private fun attach(message: JSONObject, stock: Inventory, known: Inventory): String {
        val knownPhotos = known.products.mapNotNull { it.imageFile }.toSet()
        val images = JSONObject()
        var size = 0L
        for (name in stock.products.mapNotNull { it.imageFile }.distinct().filterNot { it in knownPhotos }) {
            val file = requireNotNull(photos.file(name))
            if (size + file.length() > 2L * 1024 * 1024) continue
            size += file.length()
            images.put(name, Base64.encodeToString(file.readBytes(), Base64.NO_WRAP))
        }
        val result = message.put("stock",JSONObject(InventoryJson.encode(stock))).put("images",images).toString()
        require(result.length <= MAX_PACKET) { "Oppdateringen er for stor." }
        return result
    }

    private fun unpack(message: JSONObject): Inventory {
        val stock = StockMerge.shared(InventoryJson.decode(message.getJSONObject("stock").toString()))
        val images = message.getJSONObject("images")
        for (name in stock.products.mapNotNull { it.imageFile }.distinct()) {
            require(name.matches(Regex("[a-f0-9]{64}\\.jpg")))
            val target = requireNotNull(photos.file(name))
            if (target.isFile) continue
            if (!images.has(name)) continue
            val bytes = Base64.decode(images.getString(name),Base64.DEFAULT)
            require(hash(bytes) + ".jpg" == name) { "Bildet kunne ikke bekreftes." }
            putFile(target,bytes)
        }
        return stock
    }

    private suspend fun replace(old: Inventory, next: Inventory) {
        if (old == next) return
        InventoryJson.validate(next)
        dao.clearBatches(); dao.clearProducts(); dao.clearLocations(); dao.clearAreas(); dao.clearSeen()
        next.areas.forEach { dao.insertArea(it) }; next.locations.forEach { dao.insertLocation(it) }
        next.products.forEach { dao.insertProduct(it) }; next.batches.forEach { dao.insertBatch(it) }
        next.seenBatchIds.forEach { dao.markSeen(SeenBatch(it)) }
    }

    /** The stock and its send/receive cursor commit together. Reply bytes only leave after commit. */
    suspend fun exchange(code: String, input: String?, heartbeat: Boolean = false): List<String> = repo.write {
        val s = dao.syncSession()?.takeIf { it.code == code } ?: return@write emptyList()
        val msg = input?.let { JSONObject(it) }
        if (msg != null) {
            require(msg.getInt("v") == 1 && msg.getString("device").matches(Regex("[0-9a-f-]{36}")))
            if (s.partner != null && s.partner != msg.getString("device")) {
                status.value = "Koden er allerede knyttet til en annen telefon"
                return@write emptyList()
            }
        }
        val base = load(s.base)
        val local = current()
        val n = msg?.getLong("n") ?: s.sequence
        val type = msg?.getString("type")
        if (type == "need") {
            val names = requireNotNull(msg).getJSONArray("names")
            require(names.length() in 1..12)
            val allowed = (local.products + base.products + load(s.flight).products).mapNotNull { it.imageFile }.toSet()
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
            return@write listOf(envelope("photos",s,n).put("files",files).toString())
        }
        if (type == "photos") {
            val receivedPhotos = requireNotNull(msg).getJSONObject("files")
            require(receivedPhotos.length() in 1..12)
            receivedPhotos.keys().forEach { name ->
                if (name !in requestedPhotos) return@forEach
                require(name.matches(Regex("[a-f0-9]{64}\\.jpg")))
                val bytes = Base64.decode(receivedPhotos.getString(name),Base64.DEFAULT)
                require(hash(bytes) + ".jpg" == name)
                putFile(requireNotNull(photos.file(name)),bytes)
            }
            return@write if (s.host) listOf(envelope("wake",s).toString()) else listOf(push(s,local,base))
        }
        fun missing(stock: Inventory): String? {
            val missingNames = stock.products.mapNotNull { it.imageFile }.distinct()
                .filter { photos.file(it)?.isFile != true }.take(12)
            requestedPhotos = missingNames.toSet()
            return if (missingNames.isEmpty()) null else envelope("need",s,n)
                .put("names",org.json.JSONArray(missingNames)).toString()
        }
        if (s.host) {
            when (type) {
                "push" -> {
                    if (n < s.sequence || n <= 0) return@write emptyList()
                    val parent = requireNotNull(msg).getLong("parent")
                    if (parent !in 0 until n) return@write emptyList()
                    if (n > s.sequence && parent != s.sequence && (parent != s.acknowledged || s.flight == null))
                        return@write emptyList()
                    val guest = unpack(requireNotNull(msg))
                    missing(guest)?.let { return@write listOf(it) }
                    val result = when {
                        n == s.sequence -> base
                        parent == s.sequence -> StockMerge.merge(base,local,guest)
                        // An ACK was lost. Only apply the difference since the sender's last applied proposal.
                        else -> StockMerge.merge(load(s.flight),local,guest)
                    }
                    if (n != s.sequence) {
                        replace(local,result)
                        dao.putSync(s.copy(sequence = n, acknowledged = parent, base = remember(result), flight = remember(guest),
                            partner = msg.getString("device"), confirmed = false))
                    }
                    status.value = "Venter på mottaksbekreftelse"
                    listOf(attach(envelope("reply",s,n),result,guest))
                }
                "ack" -> {
                    if (n == s.sequence && !s.confirmed) dao.putSync(s.copy(confirmed = true))
                    if (local == base && n == s.sequence) {
                        status.value = "Synkronisert"; emptyList()
                    } else listOf(envelope("wake",s).toString())
                }
                "hello", null -> {
                    if (local != base || !s.confirmed || s.partner == null || n != s.sequence) {
                        status.value = "Venter på mottaksbekreftelse"
                        listOf(envelope("wake",s).toString())
                    } else {
                        status.value = "Synkronisert"
                        emptyList()
                    }
                }
                else -> emptyList()
            }
        } else {
            when (type) {
                "reply" -> {
                    if (n != s.sequence) return@write emptyList()
                    val out = mutableListOf<String>()
                    if (s.flight != null) {
                        val reply = unpack(requireNotNull(msg))
                        missing(reply)?.let { return@write listOf(it) }
                        val sent = load(s.flight)
                        val merged = StockMerge.merge(sent,reply,local)
                        replace(local,merged)
                        val saved = s.copy(acknowledged = n, base = remember(reply), flight = null, partner = msg.getString("device"), confirmed = true)
                        dao.putSync(saved)
                        out.add(envelope("ack",saved).toString())
                        if (merged != reply) out.add(push(saved,merged,reply))
                        else status.value = "Synkronisert"
                    } else out.add(envelope("ack",s).toString())
                    out
                }
                "wake", null -> {
                    if (s.flight != null || local != base || type == "wake" || s.base == null)
                        listOf(push(s,local,base))
                    else if (heartbeat) {
                        // Re-ACK on reconnect even if the final receipt was lost.
                        listOf(envelope("ack",s).toString(), envelope("hello",s).toString())
                    } else emptyList()
                }
                else -> emptyList()
            }
        }
    }

    private suspend fun push(s: SyncSession, local: Inventory, base: Inventory): String {
        // A newer proposal includes every unacknowledged change since the same parent.
        val key = remember(local)
        val seq = if (key == s.flight) s.sequence else s.sequence + 1
        val packet = attach(envelope("push",s,seq).put("parent",s.acknowledged),local,base)
        if (key != s.flight) dao.putSync(s.copy(sequence = seq, flight = key, confirmed = false))
        status.value = "Venter på mottaksbekreftelse"
        return packet
    }

    suspend fun prune() = repo.write {
        val session = dao.syncSession()
        val keep = setOfNotNull(session?.base, session?.flight)
        folder.listFiles()?.filterNot { it.name in keep }?.forEach { it.delete() }
    }
}

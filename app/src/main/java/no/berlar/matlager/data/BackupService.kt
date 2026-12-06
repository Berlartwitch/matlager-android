package no.berlar.matlager.data

import androidx.room.withTransaction
import android.content.Context
import android.net.Uri
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.InputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class ImportResult(val added: Int, val skipped: Int)
data class PreparedRestore(val directory: File, val inventory: Inventory)

class BackupService(private val context: Context, private val repository: InventoryRepository, private val photos: PhotoStore) {
    private val resolver get() = context.contentResolver

    suspend fun exportCsv(uri: Uri) = repository.mutex.withLock {
        val content = CsvCodec.encode(repository.dao.snapshot())
        requireNotNull(resolver.openOutputStream(uri, "wt")) { "Kunne ikke åpne filen." }.use { it.write(content.toByteArray(Charsets.UTF_8)) }
    }

    fun readCsv(uri: Uri): List<CsvStock> = requireNotNull(resolver.openInputStream(uri)).use {
        CsvCodec.decode(readLimited(it, 10_000_000).toString(Charsets.UTF_8))
    }

    suspend fun importCsv(rows: List<CsvStock>): ImportResult = repository.write {
        var added = 0; var skipped = 0
        val dao = repository.dao
        for (row in rows) {
            val id = row.batchId.ifBlank {
                UUID.nameUUIDFromBytes(listOf(row.barcode ?: row.productId, row.date, row.kind.name, row.area, row.shelf,
                    row.quantity, row.notes, row.createdAt).joinToString("\u0000").toByteArray(Charsets.UTF_8)).toString()
            }
            if (dao.hasSeen(id)) {
                val old = dao.batch(id)
                val oldProduct = old?.let { dao.product(it.productId) }
                require(old == null || if (row.barcode != null) oldProduct?.barcode == row.barcode
                    else oldProduct?.id == row.productId && oldProduct?.barcode == null) { "En varegruppe-ID tilhører et annet produkt. Importen ble avbrutt." }
                skipped++
                continue
            }
            val area = dao.areas().firstOrNull { it.name.equals(row.area, true) }
                ?: Area(name = row.area).also { dao.insertArea(it) }
            val location = dao.locations().firstOrNull { it.areaId == area.id && it.name.equals(row.shelf, true) }
                ?: Location(areaId = area.id, name = row.shelf).also { dao.insertLocation(it) }
            val existing = if (row.barcode != null) dao.productByBarcode(row.barcode) else row.productId?.let { dao.product(it) }
            require(existing == null || existing.barcode == row.barcode) { "Produkt-ID-en tilhører en annen strekkode." }
            val product = existing ?: Product(id = row.productId ?: newId(), barcode = row.barcode, name = row.name, defaultDateKind = row.kind.name,
                preferredLocationId = location.id).also { dao.insertProduct(it) }
            // Same exported stock under a changed/missing ID must not be counted a second time.
            val same = dao.stock(product.id).any { it.locationId == location.id && it.dateEpochDay == row.date &&
                it.dateKind == row.kind.name && it.quantity == row.quantity && it.notes == row.notes && it.createdAt == row.createdAt }
            if (same) { dao.markSeen(SeenBatch(id)); skipped++; continue }
            dao.insertBatch(Batch(id, product.id, row.quantity, row.kind.name, row.date, location.id, row.notes, row.createdAt, row.addedBy))
            dao.updateProduct(product.copy(preferredLocationId = location.id, defaultDateKind = row.kind.name))
            added++
        }
        ImportResult(added, skipped)
    }

    suspend fun backup(uri: Uri) = repository.mutex.withLock {
        val inventory = repository.dao.snapshot()
        writeZip(inventory,requireNotNull(resolver.openOutputStream(uri, "wt")))
    }

    private fun writeZip(inventory: Inventory, output: java.io.OutputStream) {
            ZipOutputStream(output).use { zip ->
                zip.putNextEntry(ZipEntry("inventory.json"))
                zip.write(InventoryJson.encode(inventory).toByteArray(Charsets.UTF_8)); zip.closeEntry()
                val undoProducts = inventory.undo?.let { InventoryJson.decode(it.payload).products }.orEmpty()
                (inventory.products + undoProducts).mapNotNull { it.imageFile }.distinct().forEach { name ->
                    val file = requireNotNull(photos.file(name))
                    require(file.isFile) { "Produktbildet $name mangler. Sikkerhetskopien ble ikke fullført." }
                    zip.putNextEntry(ZipEntry("images/$name")); file.inputStream().use { it.copyTo(zip) }; zip.closeEntry()
                }
            }
    }

    fun prepareRestore(uri: Uri): PreparedRestore {
        val directory = File(context.cacheDir, "restore-${newId()}").apply { mkdirs() }
        try {
            var total = 0L; val names = mutableSetOf<String>()
            requireNotNull(resolver.openInputStream(uri)).use { input -> ZipInputStream(input).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    val name = entry.name
                    require(!entry.isDirectory && names.add(name) && names.size <= 15000) { "Ugyldig sikkerhetskopi." }
                    require(name == "inventory.json" || name.matches(Regex("images/[a-zA-Z0-9_-]{1,100}\\.jpg"))) { "Ugyldig fil i sikkerhetskopien." }
                    val bytes = readLimited(zip, if (name == "inventory.json") 20_000_000 else 8_000_000)
                    total += bytes.size
                    require(total <= 300_000_000L) { "Sikkerhetskopien er for stor (maks 300 MB utpakket)." }
                    val destination = File(directory, name)
                    destination.parentFile?.mkdirs(); destination.writeBytes(bytes)
                    zip.closeEntry()
                }
            } }
            val data = InventoryJson.decode(File(directory, "inventory.json").readText(Charsets.UTF_8))
            val undoProducts = data.undo?.let { InventoryJson.decode(it.payload).products }.orEmpty()
            (data.products + undoProducts).mapNotNull { it.imageFile }.forEach {
                require(File(directory, "images/$it").isFile) { "Sikkerhetskopien mangler et produktbilde." }
            }
            return PreparedRestore(directory, data)
        } catch (e: Exception) { directory.deleteRecursively(); throw e }
    }

    suspend fun restore(prepared: PreparedRestore) {
        val copied = mutableListOf<File>()
        try {
            repository.write {
                require(repository.dao.syncSession() == null) { "Avslutt deling før du gjenoppretter. Det beskytter de andres lager." }
                val mapping = mutableMapOf<String, String>()
                File(prepared.directory, "images").listFiles().orEmpty().forEach { source ->
                    val name = "${newId()}.jpg"; mapping[source.name] = name
                    val target = requireNotNull(photos.file(name)); copied.add(target); source.copyTo(target)
                }
                fun remap(data: Inventory) = data.copy(products = data.products.map { p -> p.copy(imageFile = p.imageFile?.let { requireNotNull(mapping[it]) }) })
                val data = remap(prepared.inventory)
                val undo = data.undo?.let { UndoWithdrawal(payload = InventoryJson.encode(remap(InventoryJson.decode(it.payload)))) }
                val dao = repository.dao
                dao.clearUndo(); dao.clearBatches(); dao.clearSeen(); dao.clearProducts(); dao.clearLocations(); dao.clearAreas()
                data.areas.forEach { dao.insertArea(it) }; data.locations.forEach { dao.insertLocation(it) }
                data.products.forEach { dao.insertProduct(it) }; data.batches.forEach { dao.insertBatch(it) }
                data.seenBatchIds.forEach { dao.markSeen(SeenBatch(it)) }
                dao.setSettings(data.settings); if (undo != null) dao.setUndo(undo)
            }
        } catch (e: Exception) { copied.forEach { it.delete() }; throw e }
        finally { prepared.directory.deleteRecursively() }
    }

    private val folder get() = File(context.filesDir,"automatic")
    val notice = kotlinx.coroutines.flow.MutableStateFlow("")
    val copies = kotlinx.coroutines.flow.MutableStateFlow<List<File>>(emptyList())
    private fun saved() = folder.listFiles().orEmpty().filter { it.isFile && it.extension=="zip" }.sortedByDescending { it.lastModified() }
    fun refresh() { copies.value = saved() }

    // Write to a sibling first. A failed or interrupted backup leaves the previous ZIP usable.
    private fun saveLocal(data: Inventory, label: String) {
        folder.mkdirs()
        val temp = File(folder,"next.part")
        try {
            temp.outputStream().buffered().use { writeZip(data,it) }
            check(temp.renameTo(File(folder,"$label.zip"))) { "Kunne ikke lagre lokal kopi." }
            saved().filter { it.name.startsWith("Dag-") }.drop(7).forEach { it.delete() }
            refresh()
            notice.value = ""
        } finally { temp.delete() }
    }
    suspend fun automatic() = repository.mutex.withLock {
        val data = repository.dao.snapshot()
        if (data.products.isNotEmpty() || data.areas.isNotEmpty() || data.undo!=null)
            saveLocal(data,"Dag-"+java.time.LocalDate.now())
        refresh()
    }

    // Never broadcast a wipe as a stock change. Disconnect and clear the local
    // inventory atomically before removing images or obsolete checkpoints.
    suspend fun eraseLocal(keepBackup: Boolean) = repository.mutex.withLock {
        val dao = repository.dao
        if (keepBackup) saveLocal(dao.snapshot(),"Før-sletting")
        repository.database.withTransaction {
            dao.unlinkSync(); dao.clearAccess()
            dao.clearUndo(); dao.clearBatches(); dao.clearSeen()
            dao.clearProducts(); dao.clearLocations(); dao.clearAreas()
            dao.setSettings((dao.settings() ?: AppSettings()).copy(lastLocationId=null))
        }
        context.getSystemService(android.app.NotificationManager::class.java).cancel(110)
        val targets = listOf(photos.directory,File(context.filesDir,"sync-checkpoints")) +
            (if (keepBackup) emptyList() else listOf(folder))
        val failed = targets.filter { it.exists() && !it.deleteRecursively() }
        photos.directory.mkdirs()
        refresh()
        notice.value = if (failed.isEmpty()) "" else "Lageret er tømt, men enkelte lokale filer kunne ikke fjernes."
    }

    private fun readLimited(input: InputStream, limit: Int): ByteArray {
        val output = java.io.ByteArrayOutputStream(); val buffer = ByteArray(8192); var total = 0
        while (true) {
            val size = input.read(buffer); if (size < 0) break
            total += size; require(total <= limit) { "Filen er større enn tillatt." }; output.write(buffer, 0, size)
        }
        return output.toByteArray()
    }
}

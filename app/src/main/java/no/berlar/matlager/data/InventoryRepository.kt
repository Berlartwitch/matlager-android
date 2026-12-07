package no.berlar.matlager.data

import no.berlar.matlager.language.*

import androidx.room.withTransaction
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class InventoryRepository(val database: MatlagerDatabase) {
    val dao = database.dao()
    // Backup snapshots, imports and foreground writes all use the same lock.
    val mutex = Mutex()
    val inventory = database.observe()

    suspend fun settings(settings: AppSettings) = write {
        require(settings.theme in setOf("SYSTEM", "LIGHT", "DARK"))
        require(settings.warningDays in 1..365) { Words.CHOOSE_1_TO_365_DAYS() }
        require(settings.intervalDays in listOf(1, 3, 7))
        dao.setSettings(settings)
    }

    suspend fun <T> write(action: suspend () -> T): T = mutex.withLock { database.withTransaction { action() } }

    suspend fun profileName(): String = dao.profile()?.name ?: Words.DEFAULT_PROFILE(newId().take(6)).also {
        dao.saveProfile(Profile(name = it))
    }

    suspend fun rename(value: String) = write { setName(value) }

    private suspend fun setName(value: String) {
        val name = value.trim()
        require(name.length in 1..40 && name.none { it.isISOControl() }) { Words.USE_A_NAME_WITH_1_40() }
        dao.saveProfile(Profile(name = name))
    }

    suspend fun saveProductAndBatch(
        code: String?, name: String, image: String?, kind: DateKind, locationId: String,
        date: Long?, count: Int, notes: String, productId: String? = null, author: String? = null
    ): String = write {
        StockRules.quantity(count)
        StockRules.date(date)
        require(notes.length <= 4000) { Words.NOTE_TOO_LONG() }
        requireNotNull(dao.location(locationId)) { Words.CHOOSE_A_STORAGE_LOCATION() }
        val barcode = code?.let(StockRules::barcode)
        val existing = if (productId != null) requireNotNull(dao.product(productId)) { Words.THIS_PRODUCT_NO_LONGER_EXISTS() }
            else barcode?.let { dao.productByBarcode(it) }
        require(existing == null || existing.barcode == barcode) { Words.THIS_BARCODE_BELONGS_TO_ANOTHER_PRODUCT() }
        val product = (existing ?: Product(barcode = barcode, name = name)).copy(
            name = StockRules.name(name), imageFile = image, defaultDateKind = kind.name, preferredLocationId = locationId
        )
        if (existing == null) dao.insertProduct(product) else dao.updateProduct(product)
        if (author!=null) setName(author)
        dao.insertBatch(Batch(productId = product.id, quantity = count, dateKind = kind.name,
            dateEpochDay = date, locationId = locationId, notes = notes.trim(), addedBy = profileName()))
        dao.setSettings((dao.settings() ?: AppSettings()).copy(lastLocationId = locationId))
        product.id
    }

    suspend fun editProduct(product: Product) = write {
        requireNotNull(dao.product(product.id)) { Words.THIS_PRODUCT_NO_LONGER_EXISTS() }
        DateKind.parse(product.defaultDateKind)
        dao.updateProduct(product.copy(name = StockRules.name(product.name)))
    }

    suspend fun editBatch(batch: Batch) = write {
        val original = requireNotNull(dao.batch(batch.id)) { Words.THIS_BATCH_NO_LONGER_EXISTS() }
        StockRules.quantity(batch.quantity)
        StockRules.date(batch.dateEpochDay)
        DateKind.parse(batch.dateKind)
        require(batch.notes.length <= 4000) { Words.NOTE_TOO_LONG() }
        requireNotNull(dao.location(batch.locationId)) { Words.THIS_LOCATION_NO_LONGER_EXISTS() }
        require(original.productId == batch.productId) { Words.INVALID_PRODUCT() }
        dao.updateBatch(batch.copy(addedBy = original.addedBy, createdAt = original.createdAt))
        dao.product(batch.productId)?.let { dao.updateProduct(it.copy(preferredLocationId = batch.locationId)) }
    }

    suspend fun withdraw(productId: String, count: Int, batchId: String? = null) = write {
        val candidates = dao.stock(productId).filter { batchId == null || it.id == batchId }
        val parts = StockRules.withdrawal(candidates, count)
        for (part in parts) {
            val current = requireNotNull(dao.batch(part.id))
            if (current.quantity == part.quantity) dao.deleteBatch(current.id)
            else dao.updateBatch(current.copy(quantity = current.quantity - part.quantity))
        }
        // Store only the removed units, plus the original areas/locations for robust undo.
        val snapshot = dao.snapshot()
        dao.setUndo(UndoWithdrawal(payload = InventoryJson.encode(snapshot.copy(batches = parts, undo = null))))
    }

    suspend fun undoWithdrawal() = write {
        val entry = requireNotNull(dao.undo()) { Words.NOTHING_TO_UNDO() }
        val removed = InventoryJson.decode(entry.payload)
        for (part in removed.batches) {
            val oldLocation = removed.locations.first { it.id == part.locationId }
            val oldArea = removed.areas.first { it.id == oldLocation.areaId }
            val area = dao.area(oldArea.id) ?: dao.areas().firstOrNull { it.name == oldArea.name }
                ?: oldArea.also { dao.insertArea(it) }
            val location = dao.location(oldLocation.id) ?: dao.locations().firstOrNull { it.areaId == area.id && it.name == oldLocation.name }
                ?: oldLocation.copy(areaId = area.id).also { dao.insertLocation(it) }
            if (dao.product(part.productId) == null) {
                val oldProduct = removed.products.first { it.id == part.productId }
                require(oldProduct.barcode == null || dao.productByBarcode(oldProduct.barcode) == null) { Words.THE_BARCODE_CHANGED_CANNOT_UNDO_REMOVAL() }
                dao.insertProduct(oldProduct.copy(preferredLocationId = location.id))
            }
            val current = dao.batch(part.id)
            val restored = part.copy(locationId = location.id)
            if (current != null && current.copy(quantity = restored.quantity) == restored) {
                dao.updateBatch(current.copy(quantity = StockRules.checkedAdd(current.quantity, part.quantity)))
            } else {
                dao.insertBatch(restored.copy(id = if (current == null) part.id else newId()))
            }
        }
        dao.clearUndo()
    }

    suspend fun removeBatch(id: String) = write { dao.deleteBatch(id) }

    suspend fun removeProduct(id: String) = write {
        require(dao.stock(id).isEmpty()) { Words.REMOVE_ALL_STOCK_BEFORE_DELETING_THE() }
        dao.deleteProduct(id)
    }

    suspend fun saveArea(name: String, id: String? = null) = write {
        val clean = StockRules.name(name)
        require(dao.areas().none { it.id != id && it.name.equals(clean, true) }) { Words.AREA_ALREADY_EXISTS() }
        if (id == null) dao.insertArea(Area(name = clean))
        else { requireNotNull(dao.area(id)); dao.updateArea(Area(id, clean)) }
    }

    suspend fun quickLocation(areaName: String, shelfName: String): String = write {
        val areaText = StockRules.name(areaName); val shelfText = StockRules.name(shelfName)
        val area = dao.areas().firstOrNull { it.name.equals(areaText, true) }
            ?: Area(name = areaText).also { dao.insertArea(it) }
        require(dao.locations().none { it.areaId == area.id && it.name.equals(shelfText, true) }) { Words.SHELF_ALREADY_EXISTS() }
        Location(areaId = area.id, name = shelfText).also { dao.insertLocation(it) }.id
    }

    suspend fun saveLocation(areaId: String, name: String, id: String? = null) = write {
        val clean = StockRules.name(name)
        requireNotNull(dao.area(areaId)) { Words.THIS_AREA_NO_LONGER_EXISTS() }
        require(dao.locations().none { it.id != id && it.areaId == areaId && it.name.equals(clean, true) }) { Words.SHELF_ALREADY_EXISTS() }
        if (id == null) dao.insertLocation(Location(areaId = areaId, name = clean))
        else { requireNotNull(dao.location(id)); dao.updateLocation(Location(id, areaId, clean)) }
    }

    suspend fun removeLocation(id: String) = write {
        require(dao.batches().none { it.locationId == id }) { Words.MOVE_THE_ITEMS_FIRST_ONLY_EMPTY() }
        dao.deleteLocation(id)
    }

    suspend fun removeArea(id: String) = write {
        require(dao.locations().none { it.areaId == id }) { Words.DELETE_THE_EMPTY_SHELVES_FIRST() }
        dao.deleteArea(id)
    }
}

package no.berlar.matlager

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.*
import no.berlar.matlager.data.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(AndroidJUnit4::class)
class InventoryIntegrationTest {
    private lateinit var context: Context
    private lateinit var database: MatlagerDatabase
    private lateinit var repo: InventoryRepository
    private lateinit var shelf: String
    private val day = LocalDate.of(2027, 6, 15).toEpochDay()
    private val code = "0701234567890"

    @Before fun prepare() = runBlocking<Unit> {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, MatlagerDatabase::class.java).build()
        repo = InventoryRepository(database)
        shelf = repo.quickLocation("Matbod", "Hylle 1")
    }
    @After fun close() { database.close() }
    private suspend fun add(count: Int = 3, date: Long = day): String = repo.saveProductAndBatch(code, "Makrell", null,
        DateKind.BEST_BEFORE, shelf, date, count, "")

    @Test fun sameBarcodeReusesProductAndStoresNewDate() = runBlocking<Unit> {
        val first = add(3); val second = add(5, day + 400)
        assertEquals(first, second)
        val snapshot = repo.dao.snapshot()
        assertEquals(1, snapshot.products.size); assertEquals(2, snapshot.batches.size); assertEquals(8L, snapshot.total(first))
        assertEquals(shelf, snapshot.products.single().preferredLocationId)
        assertEquals(DateKind.BEST_BEFORE.name, snapshot.products.single().defaultDateKind)
    }
    @Test fun takeTwoThenUndoRestoresExactly() = runBlocking<Unit> {
        val id = add(); add(5, day + 400)
        repo.withdraw(id, 2)
        assertEquals(listOf(1, 5), repo.dao.stock(id).map { it.quantity })
        repo.undoWithdrawal()
        assertEquals(listOf(3, 5), repo.dao.stock(id).map { it.quantity })
        assertNull(repo.dao.undo())
    }
    @Test fun takingLastUnitKeepsProductRegistry() = runBlocking<Unit> {
        val id = add(1); repo.withdraw(id, 1)
        assertTrue(repo.dao.stock(id).isEmpty()); assertNotNull(repo.dao.productByBarcode(code))
        repo.undoWithdrawal(); assertEquals(1, repo.dao.stock(id).single().quantity)
    }
    @Test fun oversellRollsBackAndDoesNotReplaceUndo() = runBlocking<Unit> {
        val id = add()
        val before = repo.dao.snapshot()
        assertTrue(runCatching { repo.withdraw(id, 4) }.isFailure)
        assertEquals(before, repo.dao.snapshot())
    }
    @Test fun simultaneousWithdrawalsCannotCreateNegativeStock() = runBlocking<Unit> {
        val id = add(1)
        val outcomes = listOf(async(Dispatchers.IO) { runCatching { repo.withdraw(id, 1) } }, async(Dispatchers.IO) { runCatching { repo.withdraw(id, 1) } }).awaitAll()
        assertEquals(1, outcomes.count { it.isSuccess }); assertTrue(repo.dao.stock(id).isEmpty())
    }
    @Test fun moveUpdatesDefaultAndOccupiedShelfCannotBeDeleted() = runBlocking<Unit> {
        val id = add(); val target = repo.quickLocation("Kjøkken", "Skap 1")
        assertTrue(runCatching { repo.removeLocation(shelf) }.isFailure)
        repo.editBatch(repo.dao.stock(id).single().copy(locationId = target))
        assertEquals(target, repo.dao.stock(id).single().locationId)
        assertEquals(target, repo.dao.product(id)?.preferredLocationId)
        repo.removeLocation(shelf); assertNull(repo.dao.location(shelf))
    }
    @Test fun undoCanRestoreAnEmptyShelfThatWasDeleted() = runBlocking<Unit> {
        val id = add(1); repo.withdraw(id, 1); repo.removeLocation(shelf)
        repo.undoWithdrawal()
        assertEquals(1, repo.dao.stock(id).single().quantity); assertNotNull(repo.dao.location(shelf))
    }
    @Test fun importIsIdempotentAndReusesTheProduct() = runBlocking<Unit> {
        val id = add()
        val csv = CsvCodec.decode(CsvCodec.encode(repo.dao.snapshot()))
        val service = BackupService(context, repo, PhotoStore(context))
        val first = service.importCsv(csv); val second = service.importCsv(csv)
        assertEquals(0, first.added); assertEquals(1, first.skipped); assertEquals(0, second.added)
        assertEquals(3L, repo.dao.snapshot().total(id))
    }
    @Test fun oldCsvCannotResurrectAlreadyConsumedStock() = runBlocking<Unit> {
        val id = add(1)
        val rows = CsvCodec.decode(CsvCodec.encode(repo.dao.snapshot()))
        repo.withdraw(id, 1)
        val result = BackupService(context, repo, PhotoStore(context)).importCsv(rows)
        assertEquals(0, result.added); assertEquals(1, result.skipped); assertTrue(repo.dao.stock(id).isEmpty())
    }
    @Test fun backupRestoresRegistryStockSettingsAndImages() = runBlocking<Unit> {
        val id = add(); val photos = PhotoStore(context)
        val pictureName = "test-${newId()}.jpg"; val imageBytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 1, 2, 0xFF.toByte(), 0xD9.toByte())
        val picture = requireNotNull(photos.file(pictureName)); picture.writeBytes(imageBytes)
        repo.editProduct(requireNotNull(repo.dao.product(id)).copy(imageFile = pictureName))
        repo.settings(AppSettings(theme = "DARK", reminders = true, warningDays = 30))
        val service = BackupService(context, repo, photos)
        val file = File(context.cacheDir, "backup-test-${newId()}.zip")
        try {
            service.backup(Uri.fromFile(file))
            repo.withdraw(id, 3)
            service.restore(service.prepareRestore(Uri.fromFile(file)))
            val restored = repo.dao.snapshot()
            assertEquals(3L, restored.total(id)); assertEquals("DARK", restored.settings.theme)
            val newPicture = requireNotNull(photos.file(restored.products.single().imageFile))
            assertArrayEquals(imageBytes, newPicture.readBytes()); newPicture.delete()
        } finally { file.delete(); picture.delete() }
    }
    @Test fun versionOneBackupRestoresOnFreshInstall() = runBlocking<Unit> {
        val legacy = """{
            "format":"matlager","version":1,
            "areas":[{"id":"old-area","name":"Matbod"}],
            "locations":[{"id":"old-shelf","areaId":"old-area","name":"Hylle 1"}],
            "products":[{"id":"old-product","barcode":"0701234567890","name":"Makrell",
                "imageFile":"old-photo.jpg","defaultDateKind":"BEST_BEFORE","preferredLocationId":"old-shelf"}],
            "batches":[{"id":"old-batch","productId":"old-product","quantity":3,"dateKind":"BEST_BEFORE",
                "dateEpochDay":20984,"locationId":"old-shelf","notes":"Fra første app","createdAt":123}],
            "undo":null,"seenBatchIds":["old-batch","used-batch"],
            "settings":{"theme":"DARK","reminders":true,"warningDays":30}
        }"""
        val imageBytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 1, 2, 0xFF.toByte(), 0xD9.toByte())
        val file = File(context.cacheDir, "legacy-backup-${newId()}.zip")
        val photos = PhotoStore(context)
        var restoredPicture: File? = null
        try {
            ZipOutputStream(file.outputStream()).use { zip ->
                zip.putNextEntry(ZipEntry("inventory.json")); zip.write(legacy.toByteArray()); zip.closeEntry()
                zip.putNextEntry(ZipEntry("images/old-photo.jpg")); zip.write(imageBytes); zip.closeEntry()
            }
            val service = BackupService(context, repo, photos)
            service.restore(service.prepareRestore(Uri.fromFile(file)))
            val restored = repo.dao.snapshot()
            assertEquals(3L, restored.total("old-product"))
            assertEquals(20984L, restored.batches.single().dateEpochDay)
            assertEquals("Matbod / Hylle 1", restored.locationName("old-shelf"))
            assertEquals(AppSettings(theme = "DARK", reminders = true, warningDays = 30), restored.settings)
            assertTrue("used-batch" in restored.seenBatchIds)
            restoredPicture = requireNotNull(photos.file(restored.products.single().imageFile))
            assertArrayEquals(imageBytes, restoredPicture.readBytes())
        } finally { file.delete(); restoredPicture?.delete() }
    }
    @Test fun corruptBackupDoesNotChangeLiveDatabase() = runBlocking<Unit> {
        add(); val before = repo.dao.snapshot()
        val file = File(context.cacheDir, "bad-backup-${newId()}.zip").apply { writeText("not a backup") }
        try {
            val service = BackupService(context, repo, PhotoStore(context))
            assertTrue(runCatching { service.prepareRestore(Uri.fromFile(file)) }.isFailure)
            assertEquals(before, repo.dao.snapshot())
        } finally { file.delete() }
    }
    @Test fun fileDatabaseSurvivesCloseAndReopen() = runBlocking<Unit> {
        val name = "persistence-test-${newId()}.db"
        var disk = Room.databaseBuilder(context, MatlagerDatabase::class.java, name).build()
        try {
            val first = InventoryRepository(disk)
            val place = first.quickLocation("Bod", "Hylle")
            val id = first.saveProductAndBatch(code, "Makrell", null, DateKind.BEST_BEFORE, place, day, 7, "")
            disk.close(); disk = Room.databaseBuilder(context, MatlagerDatabase::class.java, name).build()
            assertEquals(7L, disk.dao().snapshot().total(id))
        } finally { disk.close(); context.deleteDatabase(name) }
    }
    @Test fun manualProductsStaySeparateAndCanBeReplenishedById() = runBlocking<Unit> {
        val first = repo.saveProductAndBatch(null, "Ris", null, DateKind.BEST_BEFORE, shelf, null, 2, "")
        val second = repo.saveProductAndBatch(null, "Ris", null, DateKind.BEST_BEFORE, shelf, null, 3, "")
        assertNotEquals(first, second)
        val again = repo.saveProductAndBatch(null, "Ris", null, DateKind.BEST_BEFORE, shelf, day, 1, "", first)
        assertEquals(first, again); assertEquals(2, repo.dao.products().size)
        assertEquals(3L, repo.dao.snapshot().total(first)); assertEquals(3L, repo.dao.snapshot().total(second))
        assertEquals(listOf(day, null), repo.dao.stock(first).map { it.dateEpochDay })
    }
    @Test fun undatedStockCanBeEditedConsumedAndUndone() = runBlocking<Unit> {
        val id = add()
        repo.editBatch(repo.dao.stock(id).single().copy(dateEpochDay = null))
        repo.withdraw(id, 3); assertTrue(repo.dao.stock(id).isEmpty())
        repo.undoWithdrawal(); assertNull(repo.dao.stock(id).single().dateEpochDay)
        assertEquals(3, repo.dao.stock(id).single().quantity)
    }
    @Test fun noBarcodeCsvKeepsSeparateIdentitiesAndIsIdempotent() = runBlocking<Unit> {
        val first = repo.saveProductAndBatch(null, "Ris", null, DateKind.BEST_BEFORE, shelf, null, 2, "")
        val second = repo.saveProductAndBatch(null, "Ris", null, DateKind.BEST_BEFORE, shelf, null, 3, "")
        val rows = CsvCodec.decode(CsvCodec.encode(repo.dao.snapshot()))
        val target = Room.inMemoryDatabaseBuilder(context, MatlagerDatabase::class.java).build()
        try {
            val service = BackupService(context, InventoryRepository(target), PhotoStore(context))
            assertEquals(2, service.importCsv(rows).added); assertEquals(2, service.importCsv(rows).skipped)
            val data = target.dao().snapshot()
            assertEquals(2, data.products.size); assertEquals(2L, data.total(first)); assertEquals(3L, data.total(second))
            val targetRepo = InventoryRepository(target)
            targetRepo.withdraw(first, 2)
            assertEquals(0, service.importCsv(rows).added); assertTrue(target.dao().stock(first).isEmpty())
        } finally { target.close() }
    }
    @Test fun backupRestoresNoBarcodeAndNoDate() = runBlocking<Unit> {
        val id = repo.saveProductAndBatch(null, "Hjemmelaget syltetøy", null, DateKind.BEST_BEFORE, shelf, null, 2, "")
        val service = BackupService(context, repo, PhotoStore(context))
        val file = File(context.cacheDir, "manual-backup-${newId()}.zip")
        try {
            service.backup(Uri.fromFile(file)); repo.withdraw(id, 2)
            service.restore(service.prepareRestore(Uri.fromFile(file)))
            assertNull(repo.dao.product(id)?.barcode); assertNull(repo.dao.stock(id).single().dateEpochDay)
            assertEquals(2L, repo.dao.snapshot().total(id))
        } finally { file.delete() }
    }
}

package no.berlar.matlager

import no.berlar.matlager.data.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class CodecTest {
    private fun fixture(): Inventory {
        val area = Area("area", "Matbod")
        val location = Location("shelf", "area", "Hylle 1")
        val product = Product("product", "00123456", "Makrell; \"mild\"", defaultDateKind = DateKind.USE_BY.name, preferredLocationId = location.id)
        val batch = Batch("batch", product.id, 3, DateKind.USE_BY.name, LocalDate.of(2027, 6, 15).toEpochDay(), location.id, "Linje 1\nLinje 2", 123)
        return Inventory(listOf(area), listOf(location), listOf(product), listOf(batch))
    }
    @Test fun csvRoundTripPreservesQuotesNewlinesLeadingZeroesAndDateKind() {
        val data = fixture(); val text = CsvCodec.encode(data); val row = CsvCodec.decode(text).single()
        assertTrue(text.startsWith("\uFEFF"))
        assertEquals("00123456", row.barcode)
        assertEquals(data.products.single().name, row.name)
        assertEquals(data.batches.single().notes, row.notes)
        assertEquals(DateKind.USE_BY, row.kind)
        assertEquals(3, row.quantity)
        assertEquals("batch", row.batchId)
    }
    @Test fun spreadsheetFormulasAreEscapedAndRoundTrip() {
        val original = fixture(); val data = original.copy(products = original.products.map { it.copy(name = "=2+3") },
            batches = original.batches.map { it.copy(notes = "@SUM(A1)") })
        val encoded = CsvCodec.encode(data)
        assertTrue(encoded.contains("'=2+3")); assertTrue(encoded.contains("'@SUM(A1)"))
        assertEquals("=2+3", CsvCodec.decode(encoded).single().name)
        assertEquals("@SUM(A1)", CsvCodec.decode(encoded).single().notes)
    }
    @Test fun apostrophesRoundTrip() {
        val data = fixture().let { it.copy(products = it.products.map { p -> p.copy(name = "'Navn") }) }
        assertEquals("'Navn", CsvCodec.decode(CsvCodec.encode(data)).single().name)
    }
    @Test(expected = IllegalArgumentException::class) fun malformedQuotedCsvIsRejected() { CsvCodec.parse("\"uavsluttet") }
    @Test(expected = IllegalArgumentException::class) fun missingColumnsAreRejected() { CsvCodec.decode("produkt;antall\nMakrell;4") }
    @Test(expected = IllegalArgumentException::class) fun duplicateIdsInsideCsvAreRejected() {
        val data = fixture(); CsvCodec.decode(CsvCodec.encode(data.copy(batches = data.batches + data.batches)))
    }
    @Test fun emptyInventoryCsvIsValid() { assertTrue(CsvCodec.decode(CsvCodec.encode(Inventory())).isEmpty()) }
    @Test fun jsonRoundTripPreservesAllState() {
        val data = fixture().copy(settings = AppSettings(theme = "DARK", reminders = true, warningDays = 30))
        assertEquals(data, InventoryJson.decode(InventoryJson.encode(data)))
    }
    @Test fun jsonPreservesUndo() {
        val snapshot = fixture(); val data = snapshot.copy(undo = UndoWithdrawal(payload = InventoryJson.encode(snapshot)))
        assertEquals(data, InventoryJson.decode(InventoryJson.encode(data)))
    }
    @Test(expected = IllegalArgumentException::class) fun negativeQuantityBackupIsRejected() {
        val data = fixture().let { it.copy(batches = it.batches.map { b -> b.copy(quantity = -1) }) }
        InventoryJson.decode(InventoryJson.encode(data))
    }
    @Test(expected = IllegalArgumentException::class) fun missingParentBackupIsRejected() { InventoryJson.validate(fixture().copy(locations = emptyList())) }
    @Test(expected = IllegalArgumentException::class) fun pathTraversalImageIsRejected() {
        val data = fixture().let { it.copy(products = it.products.map { p -> p.copy(imageFile = "../outside.jpg") }) }
        InventoryJson.validate(data)
    }
    @Test(expected = IllegalArgumentException::class) fun unsupportedVersionIsRejected() {
        InventoryJson.decode(InventoryJson.encode(fixture()).replace("\"version\":2", "\"version\":999"))
    }
    @Test fun jsonSupportsMissingCodesAndDatesForMultipleProducts() {
        val first = fixture()
        val products = listOf(first.products.single().copy(barcode = null), first.products.single().copy(id = "another", barcode = null))
        val data = first.copy(products = products, batches = first.batches.map { it.copy(dateEpochDay = null) })
        assertEquals(data, InventoryJson.decode(InventoryJson.encode(data)))
    }
    @Test fun oldBackupsRemainReadable() {
        val data = fixture()
        assertEquals(data, InventoryJson.decode(InventoryJson.encode(data).replace("\"version\":2", "\"version\":1")))
    }
    @Test fun csvKeepsIdentityWithoutBarcodeOrDate() {
        val data = fixture().let { it.copy(products = it.products.map { p -> p.copy(barcode = null) }, batches = it.batches.map { b -> b.copy(dateEpochDay = null) }) }
        val row = CsvCodec.decode(CsvCodec.encode(data)).single()
        assertNull(row.barcode); assertNull(row.date); assertEquals("product", row.productId)
    }
    @Test fun oldTenColumnCsvRemainsReadable() {
        val rows = CsvCodec.parse(CsvCodec.encode(fixture()).removePrefix("\uFEFF")).map { it.dropLast(2) }
        val oldCsv = rows.joinToString("\r\n") { row -> row.joinToString(";") { "\"${it.replace("\"", "\"\"")}\"" } }
        val row = CsvCodec.decode(oldCsv).single()
        assertEquals("00123456", row.barcode); assertNull(row.productId); assertNotNull(row.date)
    }
}

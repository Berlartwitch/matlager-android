package no.berlar.matlager

import no.berlar.matlager.data.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class StockRulesTest {
    private fun batch(id: String, count: Int, date: String, shelf: String = "shelf") = Batch(id, "product", count,
        DateKind.BEST_BEFORE.name, LocalDate.parse(date).toEpochDay(), shelf, createdAt = 1)

    @Test fun twoDatesHaveEightUnitsAndRemainSeparate() {
        val early = batch("early", 3, "2027-06-15")
        val late = batch("late", 5, "2028-09-09")
        val inventory = Inventory(batches = listOf(early, late))
        assertEquals(8L, inventory.total("product"))
        assertEquals(2, inventory.stock("product").size)
    }
    @Test fun withdrawalUsesEarliestDateEvenWhenInputIsReversed() {
        val early = batch("early", 3, "2027-06-15")
        val late = batch("late", 5, "2028-09-09")
        assertEquals(listOf(early.copy(quantity = 2)), StockRules.withdrawal(listOf(late, early), 2))
    }
    @Test fun withdrawalCanSpanDatesAndShelves() {
        val early = batch("early", 3, "2027-06-15", "a")
        val late = batch("late", 5, "2028-09-09", "b")
        assertEquals(listOf(early, late.copy(quantity = 1)), StockRules.withdrawal(listOf(late, early), 4))
    }
    @Test(expected = IllegalArgumentException::class) fun oversellIsRejected() { StockRules.withdrawal(listOf(batch("a", 3, "2027-01-01")), 4) }
    @Test(expected = IllegalArgumentException::class) fun negativeWithdrawalIsRejected() { StockRules.withdrawal(listOf(batch("a", 3, "2027-01-01")), -1) }
    @Test(expected = IllegalArgumentException::class) fun zeroIsNotAnActiveBatch() { StockRules.quantity(0) }
    @Test(expected = IllegalArgumentException::class) fun quantityLimitIsEnforced() { StockRules.checkedAdd(1_000_000, 1) }
    @Test fun upcAndEan13ResolveToTheSameProduct() { assertEquals(StockRules.barcode("123456789012"), StockRules.barcode("0123456789012")) }
    @Test fun leadingZeroesArePreserved() { assertEquals("00123456", StockRules.barcode("00123456")) }
    @Test(expected = IllegalArgumentException::class) fun emptyBarcodeIsRejected() { StockRules.barcode("  ") }
    @Test(expected = IllegalArgumentException::class) fun controlCharactersAreRejected() { StockRules.barcode("12\n34") }
    @Test fun datedStockIsUsedBeforeUnknownDates() {
        val dated = batch("dated", 2, "2027-06-15")
        val undated = dated.copy(id = "undated", quantity = 5, dateEpochDay = null, createdAt = 0)
        assertEquals(listOf(dated, undated.copy(quantity = 1)), StockRules.withdrawal(listOf(undated, dated), 3))
    }
    @Test fun unknownDatesUseRegistrationOrder() {
        val first = batch("first", 2, "2027-06-15").copy(dateEpochDay = null, createdAt = 1)
        val second = first.copy(id = "second", createdAt = 2)
        assertEquals(listOf(first.copy(quantity = 1)), StockRules.withdrawal(listOf(second, first), 1))
    }
}

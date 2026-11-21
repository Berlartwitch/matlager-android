package no.berlar.matlager

import no.berlar.matlager.data.*
import org.junit.Assert.*
import org.junit.Test

class BetaRegistrationTest {
    @Test fun lookupPrefersNorwegianAndLeavesUnknownCodesEditable() {
        assertTrue(ProductLookup.supports("0701234567890"))
        assertFalse(ProductLookup.supports("min-hylle"))
        assertEquals("Melk", ProductLookup.readName("""{"status":1,"product":{"product_name":"Milk","product_name_no":" Melk "}}"""))
        assertNull(ProductLookup.readName("""{"status":0}"""))
        assertNull(ProductLookup.readName("""{"status":1,"product":{"product_name":null}}"""))
    }

    @Test fun remindersFilterDateTypeWindowAndExpiredStock() {
        val settings = AppSettings(warningDays = 3, notifyBestBefore = false, notifyExpired = false)
        val batch = Batch(productId = "p", quantity = 1, dateKind = "USE_BY", dateEpochDay = 100, locationId = "b")
        assertTrue(settings.shouldNotify(batch, 100))
        assertTrue(settings.shouldNotify(batch.copy(dateEpochDay = 103), 100))
        assertFalse(settings.shouldNotify(batch.copy(dateEpochDay = 104), 100))
        assertFalse(settings.shouldNotify(batch.copy(dateEpochDay = 99), 100))
        assertTrue(settings.copy(notifyExpired = true).shouldNotify(batch.copy(dateEpochDay = 99), 100))
        assertFalse(settings.shouldNotify(batch.copy(dateKind = "BEST_BEFORE"), 100))
        assertFalse(settings.shouldNotify(batch.copy(dateEpochDay = null), 100))
    }

    @Test fun rememberedShelfWinsForEveryProductAndSurvivesBackup() {
        val settings = AppSettings(lastLocationId = "b", intervalDays = 7, notifyExpired = false)
        val stock = Inventory(areas = listOf(Area("area", "Bod")),
            locations = listOf(Location("a", "area", "A"), Location("b", "area", "B")), settings = settings)
        val other = Product(barcode = null, name = "Lys", preferredLocationId = "a")
        assertEquals("b", stock.registrationLocation(other))
        assertEquals("b", stock.registrationLocation(null))
        assertEquals("a", stock.copy(locations = stock.locations.take(1)).registrationLocation(other))
        assertEquals(settings, InventoryJson.decode(InventoryJson.encode(stock)).settings)
    }
}

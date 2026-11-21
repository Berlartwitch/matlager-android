package no.berlar.matlager

import kotlinx.coroutines.runBlocking
import no.berlar.matlager.data.ProductLookup
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class ProductLookupLiveTest {
    @Test fun scannedBarcodeReturnsANameFromTheLiveCatalogue() {
        // Local builds and offline test runs must never depend on the catalogue.
        assumeTrue(System.getenv("MATLAGER_LIVE_LOOKUP") == "1")
        val name = runBlocking { ProductLookup.findName("3017620422003") }
        assertTrue("Expected Nutella for the reference barcode, received: $name",
            name?.contains("Nutella", ignoreCase = true) == true)
        println("Oppslag 3017620422003: $name")
    }
}

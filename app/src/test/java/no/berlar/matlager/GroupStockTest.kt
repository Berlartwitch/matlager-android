package no.berlar.matlager

import no.berlar.matlager.data.*
import no.berlar.matlager.sync.GroupStock
import org.junit.Assert.*
import org.junit.Test

class GroupStockTest {
    private fun stock(key: String) = Inventory(
        areas = listOf(Area(key,"Bod")),
        locations = listOf(Location(key,key,"Hylle")),
        products = listOf(Product(key,"0700000000001","Ris")),
        batches = listOf(Batch(key,key,10,"BEST_BEFORE",null,key)),
        seenBatchIds = listOf(key)
    )

    @Test fun independentShelvesAndBarcodesStayMergedAfterRenameAndDelete() {
        val a = GroupStock().apply { record(Inventory(),stock("a"),"a") }
        val b = GroupStock().apply { record(Inventory(),stock("b"),"b") }
        a.merge(b)
        val first = a.inventory()
        assertEquals(20L,first.total(first.products.single().id))
        a.record(first,first.copy(locations = listOf(first.locations.single().copy(name = "Ny"))),"a")
        b.merge(a)
        assertEquals("Ny",b.inventory().locations.single().name)
        val current = b.inventory()
        b.record(current,Inventory(seenBatchIds = current.seenBatchIds),"b")
        a.merge(b)
        assertTrue(a.inventory().products.isEmpty())
        assertTrue(a.inventory().locations.isEmpty())
    }

    @Test fun concurrentWithdrawalsAndForwardedReplaysConvergeInAnyOrder() {
        val initial = GroupStock().apply { record(Inventory(),stock("a"),"a") }
        val edits = (1..3).map { n ->
            GroupStock.decode(initial.encode()).apply {
                val old = inventory()
                record(old,old.copy(batches = listOf(old.batches.single().copy(quantity = 10-n))),"phone" + n)
            }
        }
        val forward = GroupStock(); val reverse = GroupStock()
        edits.forEach { forward.merge(it); forward.merge(it) }
        edits.reversed().forEach { reverse.merge(it) }
        assertEquals(4,forward.inventory().batches.single().quantity)
        assertEquals(forward.encode().toString(),reverse.encode().toString())
    }
}

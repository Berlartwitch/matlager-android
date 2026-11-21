package no.berlar.matlager

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import no.berlar.matlager.data.*
import no.berlar.matlager.sync.StockSharing
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class SharingIntegrationTest {
    @Test fun largePhotoIsAcknowledgedOnlyAfterItIsStored() = runBlocking<Unit> {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val root = File(ctx.cacheDir,newId())
        fun photosFor(name: String) = PhotoStore(object : android.content.ContextWrapper(ctx) {
            override fun getFilesDir() = File(root,name)
        })
        val dbA = Room.inMemoryDatabaseBuilder(ctx,MatlagerDatabase::class.java).build()
        val dbB = Room.inMemoryDatabaseBuilder(ctx,MatlagerDatabase::class.java).build()
        try {
            val a = InventoryRepository(dbA); val b = InventoryRepository(dbB)
            val imagesA = photosFor("A"); val imagesB = photosFor("B")
            val owner = StockSharing(a,imagesA,File(root,"ca")); val guest = StockSharing(b,imagesB,File(root,"cb"))
            val bytes = ByteArray(2 * 1024 * 1024 + 16) { (it % 251).toByte() }
            requireNotNull(imagesA.file("sample.jpg")).writeBytes(bytes)
            val shelf = a.quickLocation("Bod","A")
            a.saveProductAndBatch(null,"Bilde", "sample.jpg",DateKind.BEST_BEFORE,shelf,null,1,"")
            val code = StockSharing.newCode()
            owner.start(code,true); guest.start(code,false)
            val first = guest.exchange(code,null,true).single()
            val reply = owner.exchange(code,first).single()
            val need = guest.exchange(code,reply).single()
            assertEquals("need",JSONObject(need).getString("type"))
            assertTrue(b.dao.products().isEmpty())
            val parts = owner.exchange(code,need).single()
            val retry = guest.exchange(code,parts).single()
            val ack = guest.exchange(code,owner.exchange(code,retry).single()).single()
            owner.exchange(code,ack)
            val saved = requireNotNull(imagesB.file(b.dao.products().single().imageFile))
            assertArrayEquals(bytes,saved.readBytes())
            assertTrue(a.dao.syncSession()!!.confirmed)
        } finally { dbA.close(); dbB.close(); root.deleteRecursively() }
    }

    @Test fun lostAckRestartAndConcurrentWithdrawalsConvergeOnce() = runBlocking<Unit> {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val first = Room.inMemoryDatabaseBuilder(ctx,MatlagerDatabase::class.java).build()
        val second = Room.inMemoryDatabaseBuilder(ctx,MatlagerDatabase::class.java).build()
        val root = File(ctx.cacheDir,newId())
        try {
            val a = InventoryRepository(first); val b = InventoryRepository(second)
            val owner = StockSharing(a,PhotoStore(ctx),File(root,"owner"))
            fun guest() = StockSharing(b,PhotoStore(ctx),File(root,"guest"))
            val code = StockSharing.newCode()
            val shelf = a.quickLocation("Bod","Hylle 1")
            val product = a.saveProductAndBatch("0700000000001","Ris",null,DateKind.BEST_BEFORE,shelf,null,10,"")
            owner.start(code,true); guest().start(code,false)
            // Drop the first proposal entirely, then add a second offline change.
            guest().exchange(code,null,true)
            b.quickLocation("Kjeller","Hylle 2")
            val push = guest().exchange(code,null,true).single()
            val reply = owner.exchange(code,push).single()
            // Drop the reply. A recreated client must retry the same proposal.
            assertEquals(JSONObject(push).getLong("n"),JSONObject(guest().exchange(code,null,true).single()).getLong("n"))
            val again = owner.exchange(code,push).single()
            val ack = guest().exchange(code,again).single()
            assertEquals("ack",JSONObject(ack).getString("type"))
            assertEquals(10L,b.dao.snapshot().total(product))
            guest().exchange(code,reply)
            owner.exchange(code,ack)
            a.withdraw(product,2); b.withdraw(product,3)
            val pending = guest().exchange(code,null).single()
            val result = owner.exchange(code,pending).single()
            // More stock is added while the receipt for the withdrawal is missing.
            b.saveProductAndBatch("0700000000001","Ris",null,DateKind.BEST_BEFORE,shelf,null,4,"")
            val retry = guest().exchange(code,null).single()
            assertTrue(JSONObject(retry).getLong("n") > JSONObject(pending).getLong("n"))
            assertEquals(JSONObject(pending).getLong("parent"),JSONObject(retry).getLong("parent"))
            assertTrue(guest().exchange(code,result).isEmpty())
            val latest = owner.exchange(code,retry).single()
            assertEquals(9L,a.dao.snapshot().total(product))
            val finalAck = guest().exchange(code,owner.exchange(code,retry).single()).single()
            assertEquals(JSONObject(latest).getLong("n"),JSONObject(finalAck).getLong("n"))
            owner.exchange(code,finalAck)
            guest().exchange(code,result)
            assertEquals(9L,a.dao.snapshot().total(product))
            assertEquals(9L,b.dao.snapshot().total(product))
            assertEquals(a.dao.batches(),b.dao.batches())
            assertTrue(a.dao.syncSession()!!.confirmed)
        } finally { first.close(); second.close(); root.deleteRecursively() }
    }
}

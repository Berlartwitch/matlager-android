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
            assertEquals(pending,retry)
            val replies = guest().exchange(code,owner.exchange(code,retry).single())
            assertEquals(2,replies.size)
            owner.exchange(code,replies.first())
            val finalAck = guest().exchange(code,owner.exchange(code,replies.last()).single()).single()
            owner.exchange(code,finalAck)
            guest().exchange(code,result)
            assertEquals(9L,a.dao.snapshot().total(product))
            assertEquals(9L,b.dao.snapshot().total(product))
            assertEquals(a.dao.batches(),b.dao.batches())
            assertTrue(a.dao.syncSession()!!.confirmed)
        } finally { first.close(); second.close(); root.deleteRecursively() }
    }
}

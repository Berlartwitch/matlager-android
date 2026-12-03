package no.berlar.matlager

import android.content.Context
import android.content.ContextWrapper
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
    @Test fun offlineMembersForwardPhotosAndWithdrawalsWithoutTheCreator() = runBlocking<Unit> {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val root = File(ctx.cacheDir,newId())
        val databases = List(3) { Room.inMemoryDatabaseBuilder(ctx,MatlagerDatabase::class.java).build() }
        val repos = databases.map { InventoryRepository(it) }
        val stores = List(3) { index -> PhotoStore(object : ContextWrapper(ctx) {
            override fun getFilesDir() = File(root,"images-" + index)
        }) }
        fun client(i: Int) = StockSharing(repos[i],stores[i],File(root,"state-" + i))
        val clients = MutableList(3) { client(it) }
        val code = StockSharing.newCode()
        suspend fun sync(a: Int,b: Int) {
            val queue = ArrayDeque<Pair<Int,String>>()
            clients[a].exchange(code,null).forEach { queue.add(b to it) }
            var count = 0
            while (queue.isNotEmpty()) {
                check(++count < 60) { "Meldinger gikk i løkke" }
                val (to,text) = queue.removeFirst()
                val from = if (to == a) b else a
                clients[to].exchange(code,text).forEach { queue.add(from to it) }
            }
        }
        try {
            val a = repos[0]; val b = repos[1]; val c = repos[2]
            val shelf = a.quickLocation("Bod","Hylle")
            val bytes = ByteArray(2100000) { (it % 251).toByte() }
            requireNotNull(stores[0].file("test.jpg")).writeBytes(bytes)
            val item = a.saveProductAndBatch("0700000000001","Ris","test.jpg",DateKind.BEST_BEFORE,shelf,null,10,"")
            clients.forEachIndexed { i,client -> client.start(code,i==0) }
            sync(0,1)
            sync(1,2)
            assertArrayEquals(bytes,requireNotNull(stores[2].file(c.dao.product(item)!!.imageFile)).readBytes())
            b.withdraw(item,2); c.withdraw(item,3)
            // Simulate a missing receipt, another offline edit and a restart.
            val hello = clients[2].exchange(code,null).single()
            val lost = clients[1].exchange(code,hello).first { JSONObject(it).getString("type") == "stock" }
            clients[2].exchange(code,lost)
            clients[2].exchange(code,lost)
            clients[1] = client(1)
            b.saveProductAndBatch("0700000000001","Ris",b.dao.product(item)!!.imageFile,DateKind.BEST_BEFORE,shelf,null,4,"")
            sync(1,2); sync(2,0); sync(0,1)
            for (repo in repos) assertEquals(9L,repo.dao.snapshot().total(item))
            assertEquals(a.dao.batches(),b.dao.batches())
            c.removeBatch(c.dao.batches().first().id)
            sync(2,1); sync(1,0)
            clients[0].exchange(code,lost)
            assertEquals(c.dao.batches(),a.dao.batches())
            clients.forEach { it.prune() }
            sync(0,2)
            assertEquals(c.dao.batches(),a.dao.batches())
        } finally { databases.forEach { it.close() }; root.deleteRecursively() }
    }
}

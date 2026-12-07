package no.berlar.matlager

import android.content.Context
import android.content.ContextWrapper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import no.berlar.matlager.data.*
import no.berlar.matlager.sync.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class SharingIntegrationTest {
    @Test fun approvalOfflineEditsPhotosAndRemovalSurviveRestart() = runBlocking<Unit> {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val root = File(ctx.cacheDir,newId())
        val databases = List(3) { Room.inMemoryDatabaseBuilder(ctx,MatlagerDatabase::class.java).build() }
        val repos = databases.map { InventoryRepository(it) }
        val stores = List(3) { index -> PhotoStore(object : ContextWrapper(ctx) {
            override fun getFilesDir() = File(root,"images-" + index)
        }) }
        fun client(i: Int) = StockSharing(repos[i],stores[i],File(root,"state-" + i))
        val clients = MutableList(3) { client(it) }
        try {
            val a=repos[0]; val b=repos[1]; val c=repos[2]
            a.rename("Eier"); b.rename("Anne"); c.rename("Per")
            val code=clients[0].start(host=true)
            clients[1].start(code,false); clients[2].start(code,false)
            val ids=repos.map { requireNotNull(it.dao.syncSession()).device }
            suspend fun sync(i:Int) {
                val queue=ArrayDeque<String>()
                queue.addAll(clients[i].exchange(code,null))
                var n=0
                while (queue.isNotEmpty()) {
                    check(++n<100)
                    val packet=queue.removeFirst()
                    val to=ids.indexOf(JSONObject(packet).getString("to"))
                    if (to==0 || to==i) queue.addAll(clients[to].exchange(code,packet))
                }
            }
            val shelf=a.quickLocation("Bod","Hylle")
            val bytes=ByteArray(220000) { (it%251).toByte() }
            requireNotNull(stores[0].file("test.jpg")).writeBytes(bytes)
            val item=a.saveProductAndBatch("0700000000001","Ris","test.jpg",DateKind.BEST_BEFORE,shelf,null,10,"")
            sync(1); sync(2)
            assertEquals(2,GroupAccess.members(a.dao.access()).size)
            assertTrue(b.dao.batches().isEmpty())
            assertTrue(runCatching { clients[1].decide(ids[2],true) }.isFailure)
            clients[0].decide(ids[1],true); clients[0].decide(ids[2],true)
            sync(1); sync(2)
            assertArrayEquals(bytes,requireNotNull(stores[2].file(c.dao.product(item)!!.imageFile)).readBytes())
            assertEquals("Eier",b.dao.batches().single().addedBy)
            b.withdraw(item,2); c.withdraw(item,3)
            val lost=clients[1].exchange(code,null).single()
            clients[0].exchange(code,lost)
            assertTrue(clients[0].exchange(code,lost).isEmpty())
            clients[1]=client(1)
            b.saveProductAndBatch("0700000000001","Ris",b.dao.product(item)!!.imageFile,DateKind.BEST_BEFORE,shelf,null,4,"")
            sync(1); sync(2); sync(1)
            for (repo in repos) assertEquals(9L,repo.dao.snapshot().total(item))
            assertEquals(setOf("Anne","Eier"),a.dao.batches().map { it.addedBy }.toSet())
            val oldKeys=JSONObject(requireNotNull(b.dao.access()).payload)
            clients[0].decide(ids[1],false)
            clients[0]=client(0)
            a.withdraw(item,1); sync(2)
            assertEquals(8L,c.dao.snapshot().total(item))
            val packet=JSONObject(clients[0].exchange(code,null).first { JSONObject(it).getString("to")==ids[2] })
            packet.put("to",ids[1])
            assertTrue(runCatching { GroupAccess.open(oldKeys,code,packet) }.isFailure)
            sync(1)
            assertNull(b.dao.syncSession()); assertNull(b.dao.access())
            assertEquals(9L,b.dao.snapshot().total(item))
            clients[1].start(code,false); sync(1)
            assertEquals(9L,b.dao.snapshot().total(item))
            assertTrue(GroupAccess.members(a.dao.access()).any { it.name=="Anne" && it.state=="pending" })
            clients.forEach { it.prune() }
        } finally { databases.forEach { it.close() }; root.deleteRecursively() }
    }

    @Test fun delayedLargePhotoAndRevocationAcrossSeparateSessions() = runBlocking<Unit> {
        val ctx=ApplicationProvider.getApplicationContext<Context>()
        val root=File(ctx.cacheDir,newId())
        val db=List(2) { Room.inMemoryDatabaseBuilder(ctx,MatlagerDatabase::class.java).build() }
        val repos=db.map { InventoryRepository(it) }
        val images=List(2) { i -> PhotoStore(object:ContextWrapper(ctx) { override fun getFilesDir()=File(root,"images$i") }) }
        fun fresh(i:Int)=StockSharing(repos[i],images[i],File(root,"state$i"))
        try {
            val code=fresh(0).start(host=true)
            fresh(1).start(code,false)
            val id=repos[1].dao.syncSession()!!.device
            val join=fresh(1).exchange(code,null,true,true).single()
            assertTrue(fresh(0).exchange(code,join,true).isEmpty())
            fresh(0).decide(id,true)
            val shelf=repos[0].quickLocation("Loft","Hylle")
            val photo=ByteArray(640000) { (it%211).toByte() }
            images[0].file("stor.jpg")!!.writeBytes(photo)
            val item=repos[0].saveProductAndBatch(null,"Vann","stor.jpg",DateKind.BEST_BEFORE,shelf,null,3,"")
            // A new sharing object at every step mimics a process that dies between jobs.
            val snapshot=fresh(0).exchange(code,null,true,true).single()
            val need=fresh(1).exchange(code,snapshot,true).single()
            assertEquals("need",JSONObject(need).getString("lane"))
            val response=fresh(0).exchange(code,need,true).single()
            // A newer heartbeat must not invalidate an older photo reply.
            val hello=fresh(0).exchange(code,null).single()
            fresh(1).exchange(code,hello,true)
            val request=fresh(1).exchange(code,response,true).single()
            val finalStock=fresh(0).exchange(code,request,true).single()
            fresh(1).exchange(code,finalStock,true)
            assertEquals(3L,repos[1].dao.snapshot().total(item))
            assertArrayEquals(photo,images[1].file(repos[1].dao.product(item)!!.imageFile)!!.readBytes())
            fresh(0).decide(id,false)
            repos[0].withdraw(item,1)
            val removed=fresh(0).exchange(code,null,true,true).single()
            assertEquals("removed",JSONObject(removed).getString("lane"))
            fresh(1).exchange(code,removed,true)
            assertNull(repos[1].dao.syncSession())
            assertEquals(3L,repos[1].dao.snapshot().total(item))
        } finally { db.forEach { it.close() }; root.deleteRecursively() }
    }

    @Test fun localEraseDisconnectsAndBackupRestoresOnlyStock() = runBlocking<Unit> {
        val ctx=ApplicationProvider.getApplicationContext<Context>()
        val root=File(ctx.cacheDir,newId()).apply { mkdirs() }
        val isolated=object:ContextWrapper(ctx) { override fun getFilesDir()=root }
        val db=Room.inMemoryDatabaseBuilder(ctx,MatlagerDatabase::class.java).build()
        try {
            val r=InventoryRepository(db); val photos=PhotoStore(isolated)
            val backup=BackupService(isolated,r,photos)
            r.rename("Anne")
            val shelf=r.quickLocation("Bod","Hylle")
            photos.file("test.jpg")!!.writeBytes(byteArrayOf(1,2))
            r.saveProductAndBatch(null,"Ris","test.jpg",DateKind.BEST_BEFORE,shelf,null,2,"")
            val original=r.dao.batches().single()
            r.rename("Per")
            r.editBatch(original.copy(notes="Endring",addedBy="Feil",createdAt=0))
            assertEquals(original.copy(notes="Endring"),r.dao.batches().single())
            assertEquals("Anne",CsvCodec.decode(CsvCodec.encode(r.dao.snapshot())).single().addedBy)
            val sharing=StockSharing(r,photos,File(root,"sync-checkpoints"))
            sharing.start(host=true)
            backup.automatic()
            val file=backup.copies.value.single()
            backup.eraseLocal(true)
            assertNull(r.dao.syncSession()); assertNull(r.dao.access())
            assertTrue(r.dao.batches().isEmpty() && r.dao.areas().isEmpty() && r.dao.seenIds().isEmpty())
            assertFalse(photos.file("test.jpg")!!.exists())
            backup.restore(backup.prepareRestore(android.net.Uri.fromFile(file)))
            assertEquals("Anne",r.dao.batches().single().addedBy)
            assertEquals("Per",r.dao.profile()!!.name)
            assertNull(r.dao.access())
            backup.eraseLocal(false)
            assertTrue(backup.copies.value.isEmpty())
        } finally { db.close(); root.deleteRecursively() }
    }
}

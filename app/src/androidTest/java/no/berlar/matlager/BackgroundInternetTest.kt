package no.berlar.matlager

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import no.berlar.matlager.data.*
import no.berlar.matlager.sync.*
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class BackgroundInternetTest {
    @Test fun workerDeliversAfterItStopsAndLaterCollectsOfflineWithdrawal()=runBlocking<Unit> {
        assumeTrue(InstrumentationRegistry.getArguments().getString("matlagerLivePeer")=="true")
        val app=ApplicationProvider.getApplicationContext<MatlagerApplication>()
        val a=app.repository
        val db=Room.inMemoryDatabaseBuilder(app,MatlagerDatabase::class.java).build()
        val b=InventoryRepository(db)
        val dir=File(app.cacheDir,newId())
        val guest=StockSharing(b,app.photos,dir)
        val work=WorkManager.getInstance(app)
        suspend fun runWindow() {
            val request=OneTimeWorkRequestBuilder<BackgroundSync>().build()
            work.enqueue(request).result.get(10,TimeUnit.SECONDS)
            val info=withTimeout(220000) { work.getWorkInfoByIdFlow(request.id).first { it?.state?.isFinished==true } }
            assertEquals(WorkInfo.State.SUCCEEDED,info?.state)
        }
        // The instrumentation installation is disposable. Never replace real sharing.
        check(a.dao.syncSession()==null)
        val previous=app.sync.options.value
        try {
            val code=app.sharing.start(host=true)
            guest.start(code,false)
            val session=b.dao.syncSession()!!
            app.sharing.exchange(code,guest.exchange(code,null).single())
            app.sharing.decide(session.device,true)
            val shelf=a.quickLocation("Bakgrunn "+newId(),"Hylle")
            val item=a.saveProductAndBatch(null,"Havre",null,DateKind.BEST_BEFORE,shelf,null,5,"")
            app.sync.change(SyncOptions(minutes=15,mailbox=true))
            runWindow()
            delay(1500)
            // No activity, no LAN link, and the owner worker has already finished.
            withContext(Dispatchers.Main) {
                val link=PeerLink(app,session,guest,b.inventory,true)
                val job=launch { link.run() }
                try {
                    withTimeout(75000) { while (b.dao.snapshot().total(item)!=5L) delay(250) }
                    b.withdraw(item,2)
                    delay(6500)
                } finally { job.cancelAndJoin(); link.close() }
            }
            assertEquals(5L,a.dao.snapshot().total(item))
            runWindow()
            assertEquals(3L,a.dao.snapshot().total(item))
        } finally {
            app.sync.change(previous); app.sharing.stop(); db.close(); dir.deleteRecursively()
        }
    }
}

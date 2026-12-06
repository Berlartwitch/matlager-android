package no.berlar.matlager

import android.content.Context
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.*
import no.berlar.matlager.data.*
import no.berlar.matlager.sync.*
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class PeerInternetTest {
    @Test fun threePhonesExchangeStockThroughInternetRelay() = runBlocking<Unit> {
        assumeTrue(InstrumentationRegistry.getArguments().getString("matlagerLivePeer") == "true")
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val dbA = Room.inMemoryDatabaseBuilder(ctx,MatlagerDatabase::class.java).build()
        val dbB = Room.inMemoryDatabaseBuilder(ctx,MatlagerDatabase::class.java).build()
        val dbC = Room.inMemoryDatabaseBuilder(ctx,MatlagerDatabase::class.java).build()
        val third = InventoryRepository(dbC)
        val root = File(ctx.cacheDir,newId())
        val a = InventoryRepository(dbA); val b = InventoryRepository(dbB)
        val sa = StockSharing(a,PhotoStore(ctx),File(root,"host")); val sb = StockSharing(b,PhotoStore(ctx),File(root,"guest"))
        val sc = StockSharing(third,PhotoStore(ctx),File(root,"third"))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        val links = mutableListOf<PeerLink>()
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        try {
            a.rename("Eier"); b.rename("Anne"); third.rename("Per")
            val shelf = a.quickLocation("Prøve","Hylle")
            val item = a.saveProductAndBatch(null,"Synktest",null,DateKind.BEST_BEFORE,shelf,null,4,"")
            val code = sa.start(host=true); sb.start(code,false)
            sc.start(code,false)
            val another = requireNotNull(third.dao.syncSession())
            val owner = requireNotNull(a.dao.syncSession()); val member = requireNotNull(b.dao.syncSession())
            scenario.onActivity { activity ->
                val layout = FrameLayout(activity)
                activity.setContentView(layout)
                links.add(PeerLink(activity,owner,sa,a.inventory))
                links.add(PeerLink(activity,member,sb,b.inventory))
                links.add(PeerLink(activity,another,sc,third.inventory))
                for (link in links) { layout.addView(link.web,16,16); scope.launch { link.run() } }
            }
            withTimeout(90_000) { while (GroupAccess.members(a.dao.access()).count { it.state=="pending" }!=2) delay(300) }
            assertEquals(0L,b.dao.snapshot().total(item))
            sa.decide(member.device,true); sa.decide(another.device,true)
            withTimeout(100_000) { while (b.dao.snapshot().total(item) != 4L || third.dao.snapshot().total(item) != 4L) delay(500) }
            b.withdraw(item,1)
            withTimeout(60_000) { while (a.dao.snapshot().total(item) != 3L || third.dao.snapshot().total(item) != 3L) delay(500) }
            assertEquals(a.dao.batches(),b.dao.batches())
            assertEquals("Eier",b.dao.batches().single().addedBy)
            sa.decide(member.device,false)
            a.withdraw(item,1)
            withTimeout(75_000) { while (b.dao.syncSession()!=null || third.dao.snapshot().total(item)!=2L) delay(300) }
            assertEquals(3L,b.dao.snapshot().total(item))
            assertEquals(listOf("Per"),GroupAccess.members(a.dao.access()).map { it.name })
        } finally {
            scope.cancel()
            scenario.onActivity { links.forEach { (it.web.parent as? ViewGroup)?.removeView(it.web); it.close() } }
            scenario.close(); dbA.close(); dbB.close(); dbC.close(); root.deleteRecursively()
        }
    }
}

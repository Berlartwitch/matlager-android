package no.berlar.matlager

import android.content.Context
import android.content.ContextWrapper
import android.net.*
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import no.berlar.matlager.data.*
import no.berlar.matlager.sync.*
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.net.*

@RunWith(AndroidJUnit4::class)
class LocalSyncTest {
    @Test fun offlineQrRoundTripWithBundledScanner() {
        val code=GroupAccess.invite(GroupAccess.generate(),"")
        val address="192.168.1.40:41737"
        val image=no.berlar.matlager.ui.invitationBitmap(code,address)
        val scanner=com.google.mlkit.vision.barcode.BarcodeScanning.getClient()
        try {
            val frame=com.google.mlkit.vision.common.InputImage.fromBitmap(image,0)
            val found=com.google.android.gms.tasks.Tasks.await(scanner.process(frame),30,java.util.concurrent.TimeUnit.SECONDS)
            val value=requireNotNull(found.single().rawValue)
            assertEquals(code to address,no.berlar.matlager.ui.parseInvitation(value))
        } finally { scanner.close() }
    }
    @Test fun wifiOnlyAndLocalOnlyNeverSelectMobile() {
        assertFalse(SyncOptions(wifiOnly=true).allowInternet(false))
        assertTrue(SyncOptions(wifiOnly=true).allowInternet(true))
        assertFalse(SyncOptions(lanOnly=true).allowInternet(true))
        val lan=LocalNetwork(null,InetAddress.getByName("192.168.1.10") as Inet4Address,24)
        assertTrue(lan.contains(LocalLink.address("192.168.1.11:41737").address))
        assertFalse(lan.contains(LocalLink.address("192.168.2.11").address))
        assertTrue(runCatching { LocalLink.address("example.org") }.isFailure)
    }
    @Test fun noInternetPairingImagesEditsReconnectAndRemoval() = runBlocking<Unit> {
        assumeTrue(InstrumentationRegistry.getArguments().getString("offlineSockets")=="true")
        val ctx=ApplicationProvider.getApplicationContext<Context>()
        val cm=ctx.getSystemService(ConnectivityManager::class.java)
        check(cm.getNetworkCapabilities(cm.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)!=true)
        offlineQrRoundTripWithBundledScanner()
        exercise(ctx,LocalNetwork(null,InetAddress.getByName("127.0.0.1") as Inet4Address,8),false)
    }
    @Suppress("DEPRECATION")
    @Test fun directTransferOnLocalInterface() = runBlocking<Unit> {
        val ctx=ApplicationProvider.getApplicationContext<Context>()
        val cm=ctx.getSystemService(ConnectivityManager::class.java)
        val route=cm.allNetworks.firstNotNullOfOrNull { n ->
            val c=cm.getNetworkCapabilities(n) ?: return@firstNotNullOfOrNull null
            if (!c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) && !c.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) return@firstNotNullOfOrNull null
            val a=cm.getLinkProperties(n)?.linkAddresses?.firstOrNull { it.address is Inet4Address } ?: return@firstNotNullOfOrNull null
            LocalNetwork(n,a.address as Inet4Address,a.prefixLength)
        }
        exercise(ctx,requireNotNull(route),true)
    }
    private suspend fun exercise(ctx:Context,network:LocalNetwork,discover:Boolean)=coroutineScope {
        val dir=File(ctx.cacheDir,newId())
        val db=List(2) { Room.inMemoryDatabaseBuilder(ctx,MatlagerDatabase::class.java).build() }
        val r=db.map { InventoryRepository(it) }
        val photos=List(2) { i -> PhotoStore(object:ContextWrapper(ctx) { override fun getFilesDir()=File(dir,"p$i") }) }
        val sharing=List(2) { StockSharing(r[it],photos[it],File(dir,"s$it")) }
        val a=r[0]; val b=r[1]
        val jobs=mutableListOf<Job>()
        try {
            val code=sharing[0].start(host=true)
            sharing[1].start(code,false)
            val owner=a.dao.syncSession()!!; val guest=b.dao.syncSession()!!
            val shelf=a.quickLocation("Bod","Hylle")
            val image=ByteArray(130000) { (it%239).toByte() }
            photos[0].file("ris.jpg")!!.writeBytes(image)
            val item=a.saveProductAndBatch(null,"Ris","ris.jpg",DateKind.BEST_BEFORE,shelf,null,6,"")
            val host=LocalLink(ctx,network,owner,sharing[0],a.inventory,"",discover)
            jobs+=launch { host.run() }
            val address=withTimeout(10000) { host.endpoint.first { it.isNotBlank() } }
            fun connect()=launch { LocalLink(ctx,network,guest,sharing[1],b.inventory,address,discover).run() }
            val first=connect(); jobs+=first
            withTimeout(30000) { while (GroupAccess.members(a.dao.access()).isEmpty()) delay(200) }
            assertTrue(b.dao.batches().isEmpty())
            sharing[0].decide(guest.device,true)
            withTimeout(35000) { while (b.dao.snapshot().total(item)!=6L) delay(200) }
            assertArrayEquals(image,photos[1].file(b.dao.product(item)!!.imageFile)!!.readBytes())
            first.cancelAndJoin()
            a.withdraw(item,1); b.withdraw(item,2)
            jobs+=connect()
            withTimeout(35000) { while (a.dao.snapshot().total(item)!=3L || b.dao.snapshot().total(item)!=3L) delay(200) }
            sharing[0].decide(guest.device,false)
            a.withdraw(item,1)
            withTimeout(35000) { while (b.dao.syncSession()!=null) delay(200) }
            assertEquals(3L,b.dao.snapshot().total(item))
        } finally {
            jobs.forEach { it.cancel() }; jobs.joinAll()
            db.forEach { it.close() }; dir.deleteRecursively()
        }
    }
}

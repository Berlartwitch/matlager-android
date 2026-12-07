package no.berlar.matlager.sync

import no.berlar.matlager.language.*

import android.content.Context
import android.net.*
import android.os.SystemClock
import androidx.work.*
import java.net.Inet4Address
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import no.berlar.matlager.MatlagerApplication
import no.berlar.matlager.data.SyncSession

data class SyncOptions(val minutes:Int=0,val wifiOnly:Boolean=false,val lanOnly:Boolean=false,
                       val mailbox:Boolean=true,val address:String="") {
    fun allowInternet(defaultWifi:Boolean)=!lanOnly && (!wifiOnly || defaultWifi)
}

class BackgroundSync(context:Context,params:WorkerParameters):CoroutineWorker(context,params) {
    override suspend fun doWork():Result {
        val app=applicationContext as MatlagerApplication
        if (app.sync.options.value.minutes==0 || app.database.dao().syncSession()==null) return Result.success()
        app.sync.backgroundWindow()
        return Result.success()
    }
}

private data class Routes(val local:LocalNetwork?=null,val defaultWifi:Boolean=false,val online:Boolean=false)

class SyncRuntime(private val app:MatlagerApplication) {
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    private val prefs=app.getSharedPreferences("sync17",Context.MODE_PRIVATE)
    val options=MutableStateFlow(SyncOptions(prefs.getInt("minutes",0),prefs.getBoolean("wifi",false),
        prefs.getBoolean("lan",false),prefs.getBoolean("mail",true),prefs.getString("address","").orEmpty()))
    val localAddress=MutableStateFlow("")
    val lan=MutableStateFlow(Notice())
    val internet=MutableStateFlow(Notice())
    val lastRun=MutableStateFlow(prefs.getLong("lastRun",0L))
    private val foreground=MutableStateFlow(false)
    private val workers=MutableStateFlow(0)
    private val cm=app.getSystemService(ConnectivityManager::class.java)
    private val routes=MutableStateFlow(Routes())
    private var web:PeerLink?=null
    private var local:LocalLink?=null

    fun change(next:SyncOptions) {
        require(next.minutes in listOf(0,15,30,60))
        prefs.edit().putInt("minutes",next.minutes).putBoolean("wifi",next.wifiOnly)
            .putBoolean("lan",next.lanOnly).putBoolean("mail",next.mailbox).putString("address",next.address).apply()
        options.value=next
    }
    fun visible(value:Boolean) { foreground.value=value }
    fun now() { app.sharing.changes.update { it+1 }; web?.refresh() }

    // A worker and a visible activity share one connection and one database writer.
    suspend fun backgroundWindow()=withContext(Dispatchers.Main.immediate) {
        workers.update { it+1 }
        try {
            now()
            val start=SystemClock.elapsedRealtime()
            // Allow discovery and replies. Extend a busy window for large photos.
            do {
                delay(3000)
                val elapsed=SystemClock.elapsedRealtime()-start
                if (elapsed>=180000 || (elapsed>=45000 && web?.busy()!=true && local?.busy()!=true)) break
            } while (options.value.minutes>0 && !foreground.value)
            lastRun.value=System.currentTimeMillis()
            prefs.edit().putLong("lastRun",lastRun.value).apply()
        } finally { workers.update { it-1 } }
    }

    private fun schedule(minutes:Int) {
        val work=WorkManager.getInstance(app)
        val name="matlager-shared-inventory"
        if (minutes==0) { work.cancelUniqueWork(name); return }
        // CONNECTED can exclude Wi-Fi with no validated internet. Check actual
        // local interfaces inside the worker instead, including during outages.
        val request=PeriodicWorkRequestBuilder<BackgroundSync>(minutes.toLong(),TimeUnit.MINUTES)
            .setInitialDelay(minutes.toLong(),TimeUnit.MINUTES).build()
        work.enqueueUniquePeriodicWork(name,ExistingPeriodicWorkPolicy.UPDATE,request)
    }

    @Suppress("DEPRECATION")
    private fun refreshRoutes() {
        val caps=cm.getNetworkCapabilities(cm.activeNetwork)
        val wifi=caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)==true &&
            !caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
        val online=caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)==true
        val local=cm.allNetworks.firstNotNullOfOrNull { net ->
            val c=cm.getNetworkCapabilities(net) ?: return@firstNotNullOfOrNull null
            if (!c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
                !c.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) return@firstNotNullOfOrNull null
            val address=cm.getLinkProperties(net)?.linkAddresses?.firstOrNull { it.address is Inet4Address && !it.address.isLoopbackAddress }
                ?: return@firstNotNullOfOrNull null
            LocalNetwork(net,address.address as Inet4Address,address.prefixLength)
        }
        routes.value=Routes(local,wifi,online)
    }

    private suspend fun watchNetwork() {
        fun callback()=object:ConnectivityManager.NetworkCallback() {
            private fun changed() { scope.launch { refreshRoutes() } }
            override fun onAvailable(network:Network)=changed()
            override fun onLost(network:Network)=changed()
            override fun onCapabilitiesChanged(network:Network,caps:NetworkCapabilities)=changed()
            override fun onLinkPropertiesChanged(network:Network,properties:LinkProperties)=changed()
        }
        val default=callback(); val local=callback()
        try {
            runCatching { cm.registerDefaultNetworkCallback(default) }
            runCatching {
                cm.registerNetworkCallback(NetworkRequest.Builder()
                    .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                    .addTransportType(NetworkCapabilities.TRANSPORT_ETHERNET).build(),local)
            }
            while (true) { refreshRoutes(); delay(10000) }
        } finally {
            runCatching { cm.unregisterNetworkCallback(default) }
            runCatching { cm.unregisterNetworkCallback(local) }
            routes.value=Routes()
        }
    }
    fun start() {
        val sessions=app.sharing.sessions.distinctUntilChangedBy { it?.device }
        scope.launch {
            combine(sessions,options) { s,o -> if (s==null) 0 else o.minutes }.distinctUntilChanged().collect { schedule(it) }
        }
        scope.launch {
            combine(sessions,foreground,workers) { s,fg,w -> s.takeIf { fg || w>0 } }
                .distinctUntilChangedBy { it?.device }.collectLatest { s ->
                    if (s==null) return@collectLatest
                    supervisorScope {
                        launch { watchNetwork() }
                        launch { runLocal(s) }
                        launch { runInternet(s) }
                    }
                }
        }
    }
    private suspend fun runLocal(s:SyncSession) {
        combine(routes,options) { r,o -> r.local to o.address }.distinctUntilChanged().collectLatest { (network,address) ->
            if (network==null) { lan.value=Words.WAITING_FOR_WI_FI_OR_ETHERNET.notice(); return@collectLatest }
            while (currentCoroutineContext().isActive) {
                val link=LocalLink(app,network,s,app.sharing,app.repository.inventory,address)
                local=link
                try {
                    coroutineScope {
                        val display=launch {
                            combine(link.endpoint,link.connected) { ip,n ->
                                localAddress.value=ip
                                val state=if (n>0) Words.LOCAL_CONNECTIONS.notice(n) else Words.SEARCHING_LOCAL_NETWORK.notice()
                                if (ip.isBlank()) state else state.copy(suffix = " · $ip")
                            }.collect { lan.value=it }
                        }
                        try { link.run() } finally { display.cancel() }
                    }
                } catch (e:CancellationException) { throw e }
                catch (_:Exception) { lan.value=Words.RETRYING_LOCAL_NETWORK.notice() }
                finally { local=null; localAddress.value="" }
                delay(5000)
            }
        }
    }
    private suspend fun runInternet(s:SyncSession) {
        combine(routes,options) { r,o ->
            val blocked=when {
                o.lanOnly -> Words.SERVER_SHARING_IS_OFF.notice()
                !o.allowInternet(r.defaultWifi) -> Words.WAITING_FOR_WI_FI.notice()
                !r.online -> Words.NO_INTERNET_CONNECTION.notice()
                else -> null
            }
            blocked to o.mailbox
        }.distinctUntilChanged().collectLatest { (blocked,mail) ->
            if (blocked != null) { internet.value=blocked; return@collectLatest }
            while (currentCoroutineContext().isActive) {
                try {
                    val link=PeerLink(app,s,app.sharing,app.repository.inventory,mail,internet)
                    web=link
                    try { link.run() } finally { link.close(); web=null }
                } catch (e:CancellationException) { throw e }
                catch (_:Exception) { internet.value=Words.RETRYING_SERVER.notice() }
                delay(5000)
            }
        }
    }
}

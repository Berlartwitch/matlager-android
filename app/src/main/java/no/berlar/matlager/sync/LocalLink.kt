package no.berlar.matlager.sync

import android.content.Context
import android.net.Network
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import no.berlar.matlager.data.Inventory
import no.berlar.matlager.data.SyncSession
import org.json.JSONObject
import java.io.*
import java.net.*
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.atomic.AtomicInteger
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

internal data class LocalNetwork(val network: Network?, val address: Inet4Address, val prefix: Int) {
    fun contains(other: InetAddress): Boolean {
        if (other !is Inet4Address || other.isAnyLocalAddress || other.isMulticastAddress) return false
        val a=address.address; val b=other.address
        return (0 until prefix).all { bit ->
            (a[bit/8].toInt() xor b[bit/8].toInt()) and (128 shr (bit%8)) == 0
        }
    }
}

// DNS-SD only announces a short hash. No names, invitations or plaintext stock
// are sent. The same per-device approval checks protect both transports.
@Suppress("DEPRECATION")
internal class LocalLink(
    context: Context, private val local: LocalNetwork, private val session: SyncSession,
    private val sharing: StockSharing, private val inventory: Flow<Inventory>,
    private val manual: String, private val discover: Boolean = true
) {
    companion object {
        const val PORT=41737
        const val TYPE="_matlager._tcp."
        fun address(input: String): InetSocketAddress {
            val parts=input.trim().split(':')
            require(parts.size in 1..2)
            val octets=parts.first().split('.')
            require(octets.size==4 && octets.all { it.length in 1..3 && it.all(Char::isDigit) && (it.toIntOrNull() ?: -1) in 0..255 })
            val ip=InetAddress.getByAddress(octets.map { it.toInt().toByte() }.toByteArray())
            val port=parts.getOrNull(1)?.toInt() ?: PORT
            require(port in 1..65535)
            return InetSocketAddress(ip,port)
        }
    }
    private val nsd=context.getSystemService(NsdManager::class.java)
    private val wifi=context.applicationContext.getSystemService(WifiManager::class.java)
    private fun digest(label:String)=MessageDigest.getInstance("SHA-256").digest((label+session.code).toByteArray())
    private val service="ML7-"+digest("discover/").take(10).joinToString("") { "%02x".format(it) }
    private val key=SecretKeySpec(digest("lan/"),"AES")
    private val random=SecureRandom()
    @Volatile private var lastTransfer=0L
    fun busy()=android.os.SystemClock.elapsedRealtime()-lastTransfer<5000L
    val endpoint=MutableStateFlow("")
    val connected=MutableStateFlow(0)
    private fun crypt(mode:Int,iv:ByteArray,data:ByteArray)=Cipher.getInstance("AES/GCM/NoPadding").run {
        init(mode,key,GCMParameterSpec(128,iv)); doFinal(data)
    }
    private fun write(out:DataOutputStream,text:String) {
        val iv=ByteArray(12).also { random.nextBytes(it) }
        if (text.length>8000) lastTransfer=android.os.SystemClock.elapsedRealtime()
        val body=crypt(Cipher.ENCRYPT_MODE,iv,text.toByteArray())
        require(body.size<=48*1024*1024)
        out.writeInt(body.size); out.write(iv); out.write(body); out.flush()
    }
    private fun read(input:DataInputStream):String {
        val size=input.readInt()
        require(size in 17..(48*1024*1024))
        val iv=ByteArray(12); input.readFully(iv)
        // Read incrementally so a bogus length cannot immediately allocate 48 MB.
        val bytes=ByteArrayOutputStream(minOf(size,65536))
        val buf=ByteArray(32768)
        while (bytes.size()<size) {
            val n=input.read(buf,0,minOf(buf.size,size-bytes.size()))
            if (n<0) throw EOFException()
            if (size>8000) lastTransfer=android.os.SystemClock.elapsedRealtime()
            bytes.write(buf,0,n)
        }
        return String(crypt(Cipher.DECRYPT_MODE,iv,bytes.toByteArray()),Charsets.UTF_8)
    }

    private suspend fun talk(socket:Socket)=coroutineScope {
        socket.soTimeout=65000
        socket.tcpNoDelay=true
        val incoming=Channel<String>(4)
        val tick=Channel<Unit>(Channel.CONFLATED)
        val input=DataInputStream(BufferedInputStream(socket.getInputStream()))
        val output=DataOutputStream(BufferedOutputStream(socket.getOutputStream()))
        var remote=if (session.host) "" else GroupAccess.id(GroupAccess.owner(session.code))
        var counted=false
        val reader=launch(Dispatchers.IO) {
            try { while (isActive) incoming.send(read(input)) }
            catch (_: Exception) { /* reconnect on close, bad authentication or timeout */ }
            finally { incoming.close() }
        }
        val jobs=listOf(reader,
            launch { inventory.map { GroupStock.shared(it) }.distinctUntilChanged().collect { tick.trySend(Unit) } },
            launch { sharing.changes.collect { tick.trySend(Unit) } },
            launch { while (isActive) { delay(12000); tick.trySend(Unit) } })
        try {
            while (isActive) {
                val message=kotlinx.coroutines.selects.select<String?> {
                    incoming.onReceiveCatching { it.getOrNull() ?: "" }
                    tick.onReceive { null }
                }
                if (message=="") break
                if (message!=null) {
                    val packet=JSONObject(message)
                    require(packet.getString("to")==session.device)
                    val sender=packet.getString("device")
                    if (remote.isEmpty()) remote=sender
                    require(sender==remote)
                }
                if (remote.isEmpty()) continue
                val responses=sharing.exchange(session.code,message)
                if (message!=null && !counted) { counted=true; connected.update { it+1 } }
                for (text in responses) if (JSONObject(text).getString("to")==remote) write(output,text)
                sharing.prune()
            }
        } finally {
            if (counted) connected.update { it-1 }
            socket.close(); jobs.forEach { it.cancel() }
        }
    }

    // Closing the socket unblocks both blocking reads and writes on cancellation.
    private suspend fun connection(socket:Socket,target:InetSocketAddress?=null)=coroutineScope {
        val done=CompletableDeferred<Unit>()
        launch(Dispatchers.IO) {
            try {
                if (target!=null) socket.connect(target,4000)
                talk(socket)
            } catch (e:CancellationException) { throw e }
            catch (_:Exception) { /* next connection or heartbeat retries from durable state */ }
            finally { done.complete(Unit) }
        }
        try { done.await() } finally { socket.close() }
    }
    private suspend fun host()=coroutineScope {
        val server=ServerSocket()
        server.reuseAddress=true
        try { server.bind(InetSocketAddress(local.address,PORT)) }
        catch (_:BindException) { server.bind(InetSocketAddress(local.address,0)) }
        endpoint.value="${local.address.hostAddress}:${server.localPort}"
        val registration=object:NsdManager.RegistrationListener {
            override fun onServiceRegistered(info:NsdServiceInfo) {}
            override fun onRegistrationFailed(info:NsdServiceInfo,error:Int) {}
            override fun onServiceUnregistered(info:NsdServiceInfo) {}
            override fun onUnregistrationFailed(info:NsdServiceInfo,error:Int) {}
        }
        if (discover) runCatching {
            nsd.registerService(NsdServiceInfo().apply { serviceName=service; serviceType=TYPE; port=server.localPort },
                NsdManager.PROTOCOL_DNS_SD,registration)
        }
        val count=AtomicInteger()
        val stopped=CompletableDeferred<Unit>()
        launch(Dispatchers.IO) {
            try {
                while (isActive) {
                    val socket=server.accept()
                    if (!local.contains(socket.inetAddress) || count.get()>=24) { socket.close(); continue }
                    count.incrementAndGet()
                    launch { try { connection(socket) } finally { socket.close(); count.decrementAndGet() } }
                }
            } catch (_:IOException) { } finally { stopped.complete(Unit) }
        }
        try { stopped.await() } finally {
            server.close(); endpoint.value=""
            if (discover) runCatching { nsd.unregisterService(registration) }
        }
    }
    private suspend fun guest()=coroutineScope {
        val found=MutableStateFlow<InetSocketAddress?>(null)
        val listener=object:NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(t:String) {}
            override fun onDiscoveryStopped(t:String) {}
            override fun onStartDiscoveryFailed(t:String,e:Int) {}
            override fun onStopDiscoveryFailed(t:String,e:Int) {}
            override fun onServiceLost(info:NsdServiceInfo) { if (info.serviceName.startsWith(service)) found.value=null }
            override fun onServiceFound(info:NsdServiceInfo) {
                if (!info.serviceName.startsWith(service)) return
                runCatching { nsd.resolveService(info,object:NsdManager.ResolveListener {
                    override fun onResolveFailed(s:NsdServiceInfo,e:Int) {}
                    override fun onServiceResolved(s:NsdServiceInfo) {
                        val ip=(if (android.os.Build.VERSION.SDK_INT>=34) s.hostAddresses.firstOrNull { local.contains(it) } else s.host) ?: return
                        if (local.contains(ip)) found.value=InetSocketAddress(ip,s.port)
                    }
                }) }
            }
        }
        if (discover) runCatching { nsd.discoverServices(TYPE,NsdManager.PROTOCOL_DNS_SD,listener) }
        try {
            var attempts=0
            while (isActive) {
                val explicit=runCatching { address(manual) }.getOrNull()?.takeIf { local.contains(it.address) }
                val target=if (explicit!=null && (found.value==null || attempts++%2==0)) explicit else found.value
                if (target!=null) {
                    val socket=local.network?.socketFactory?.createSocket() ?: Socket()
                    connection(socket,target)
                }
                delay(1800)
            }
        } finally { if (discover) runCatching { nsd.stopServiceDiscovery(listener) } }
    }
    suspend fun run():Unit=withContext(Dispatchers.IO) {
        val lock=if (discover) runCatching { wifi.createMulticastLock("Matlager-søk").apply { acquire() } }.getOrNull() else null
        try { if (session.host) host() else guest() }
        finally { runCatching { lock?.release() }; Unit }
    }
}

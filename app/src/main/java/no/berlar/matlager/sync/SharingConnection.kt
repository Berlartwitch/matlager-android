package no.berlar.matlager.sync

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.*
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import no.berlar.matlager.data.SyncSession
import no.berlar.matlager.ui.MatlagerViewModel
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

@Composable fun SharingConnection(model: MatlagerViewModel) {
    val session by model.sharing.sessions.collectAsState(null)
    val owner = LocalLifecycleOwner.current
    val life by owner.lifecycle.currentStateFlow.collectAsState()
    val s = session ?: return
    if (!life.isAtLeast(Lifecycle.State.STARTED)) return
    val context = LocalContext.current
    key(s.code,s.device) {
        val link = remember { PeerLink(context,s,model.sharing,model.inventory) }
        AndroidView(factory = { link.web }, modifier = Modifier.size(1.dp))
        DisposableEffect(link) { onDispose { link.close() } }
        LaunchedEffect(link) { link.run() }
    }
}

@SuppressLint("SetJavaScriptEnabled", "AddJavascriptInterface")
internal class PeerLink(context: Context, private val session: SyncSession, private val sharing: StockSharing,
                        private val inventory: Flow<no.berlar.matlager.data.Inventory>) {
    private val origin = "https://appassets.androidplatform.net"
    val web = WebView(context)
    private val events = Channel<String>(32)
    private val signals = Channel<Unit>(Channel.CONFLATED)
    @Volatile private var connected = false
    @Volatile private var closed = false
    private val outgoing = ConcurrentHashMap<Int,String>()
    private val counter = AtomicInteger()
    private var incoming: StringBuilder? = null
    private var expected = 0

    init {
        sharing.status.value = "Venter på nett. Endringer lagres lokalt."
        web.settings.apply {
            javaScriptEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            javaScriptCanOpenWindowsAutomatically = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        }
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                val u = request.url
                if (u.scheme == "https" && u.host == "appassets.androidplatform.net") {
                    val path = u.path.orEmpty().removePrefix("/")
                    if (path in listOf("index.html","mqtt.min.js","sharing.js"))
                        return WebResourceResponse(if (path.endsWith(".js")) "application/javascript" else "text/html","UTF-8",context.assets.open("peer/" + path))
                }
                return WebResourceResponse("text/plain","UTF-8",403,"Blocked",emptyMap(),null)
            }
        }
        web.addJavascriptInterface(this,"AndroidSync")
        web.loadUrl(origin + "/index.html")
    }

    @JavascriptInterface fun ready() { web.post {
        if (!closed) web.evaluateJavascript("start(" + JSONObject.quote(session.code) + "," + JSONObject.quote(session.device) + "," + JSONObject.quote(GroupAccess.relay(session.code)) + ").catch(()=>AndroidSync.problem('Kunne ikke starte gruppesynk'))",null)
    } }
    @JavascriptInterface fun connection(up: Boolean) {
        if (closed) return
        connected = up
        sharing.status.value = if (up) "Ser etter andre i gruppen" else "Venter på nett. Endringer lagres lokalt."
        if (up) signals.trySend(Unit)
    }
    @JavascriptInterface fun problem(message: String) { if (!closed) sharing.status.value = message.take(120) }
    @JavascriptInterface fun slice(token: Int, offset: Int): String {
        val s = outgoing[token] ?: return ""
        return if (offset in 0 until s.length) s.substring(offset,minOf(offset + 24576,s.length)) else ""
    }
    @JavascriptInterface fun release(token: Int) { outgoing.remove(token) }
    @JavascriptInterface fun begin(length: Int) {
        expected = length
        incoming = if (!closed && length in 1..(48*1024*1024)) StringBuilder(minOf(length,65536)) else null
    }
    @JavascriptInterface fun append(part: String) {
        val sb = incoming ?: return
        if (sb.length + part.length <= expected && part.length <= 24576) sb.append(part) else incoming = null
    }
    @JavascriptInterface fun finish() {
        val data = incoming
        incoming = null
        if (!closed && data != null && data.length == expected) events.trySend(data.toString())
    }

    private suspend fun exchange(input: String?) {
        if (!connected || closed) return
        while (outgoing.size >= 3 && connected && !closed) delay(50)
        if (!connected || closed) return
        try {
            val messages = withContext(Dispatchers.IO) { sharing.exchange(session.code,input) }
            for (text in messages) {
                if (!connected || closed) return
                val token = counter.incrementAndGet()
                outgoing[token] = text
                web.evaluateJavascript("transmit(" + token + ")",null)
            }
            withContext(Dispatchers.IO) { sharing.prune() }
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { sharing.status.value = e.localizedMessage?.take(120) ?: "Avbrutt synk. Endringene ligger på telefonen." }
    }

    suspend fun run(): Unit = coroutineScope {
        launch { sharing.changes.collect { signals.trySend(Unit) } }
        launch { inventory.map { GroupStock.shared(it) }.distinctUntilChanged().collect { signals.trySend(Unit) } }
        launch { while (isActive) { delay(15000); signals.trySend(Unit) } }
        while (isActive) kotlinx.coroutines.selects.select<Unit> {
            events.onReceive { exchange(it) }
            signals.onReceive { exchange(null) }
        }
    }

    fun close() {
        closed = true; connected = false
        web.removeJavascriptInterface("AndroidSync"); web.stopLoading(); web.destroy()
        outgoing.clear()
    }
}

package no.berlar.matlager.ui

import no.berlar.matlager.language.*

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import no.berlar.matlager.MatlagerApplication
import no.berlar.matlager.data.*

sealed interface Page {
    data object Home : Page
    data class Stock(val locationId: String? = null, val focusSearch: Boolean = false) : Page
    data object Dates : Page
    data object Locations : Page
    data object Settings : Page
    data class Scan(val takeOut: Boolean = false) : Page
    data class Add(val barcode: String? = null, val productId: String? = null) : Page
    data class Detail(val productId: String, val takeOut: Boolean = false) : Page
}

class MatlagerViewModel(application: Application) : AndroidViewModel(application) {
    val app = application as MatlagerApplication
    val repo = app.repository
    val sharing = app.sharing
    val photos = app.photos
    private val _inventory = MutableStateFlow(Inventory())
    val inventory = _inventory.asStateFlow()
    private val messages = Channel<String>(Channel.BUFFERED)
    val events = messages.receiveAsFlow()
    var ready by mutableStateOf(false); private set
    var busy by mutableStateOf(false); private set
    var page by mutableStateOf<Page>(Page.Home); private set
    private val backstack = mutableListOf<Page>()
    var pendingCsv by mutableStateOf<List<CsvStock>?>(null); private set
    var pendingRestore by mutableStateOf<PreparedRestore?>(null); private set

    init {
        viewModelScope.launch {
            try { repo.inventory.collect { _inventory.value = it; ready = true } }
            catch (e: Exception) { ready = true; notify(Words.COULD_NOT_OPEN_INVENTORY(e.message.orEmpty())) }
        }
    }

    fun navigate(target: Page) { if (!busy) { backstack.add(page); page = target } }
    fun back() { if (!busy) page = if (backstack.isEmpty()) Page.Home else backstack.removeAt(backstack.lastIndex) }
    fun home() { backstack.clear(); page = Page.Home }
    fun notify(message: String) { messages.trySend(message) }

    fun run(message: String? = null, after: () -> Unit = {}, action: suspend () -> Unit) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { action() }
                // Read committed state before closing dialogs or starting another action.
                _inventory.value = withContext(Dispatchers.IO) { repo.dao.snapshot() }
                if (message != null) notify(message)
                after()
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { notify(e.message?.takeIf { it.isNotBlank() } ?: Words.COULD_NOT_COMPLETE_THE_ACTION_TRY()) }
            finally { busy = false }
        }
    }

    fun acceptBarcode(raw: String, takeOut: Boolean): Boolean {
        val code = try { StockRules.barcode(raw) } catch (e: Exception) { notify(e.message.orEmpty()); return false }
        val product = inventory.value.products.firstOrNull { it.barcode == code }
        if (takeOut && product == null) { notify(Words.THIS_ITEM_HAS_NOT_BEEN_REGISTERED()); return false }
        // Replace the scanner, so Back never reopens a live scanner accidentally.
        page = if (takeOut) Page.Detail(requireNotNull(product).id, true) else Page.Add(code)
        return true
    }

    fun addWithoutBarcode() { if (!busy) page = Page.Add() }

    fun save(code: String?, name: String, image: String?, kind: DateKind, location: String, date: Long?, count: Int, notes: String, productId: String? = null, author: String? = null) {
        var id: String? = null
        run(Words.ITEM_ADDED(), after = { page = Page.Detail(requireNotNull(id)) }) {
            id = repo.saveProductAndBatch(code, name, image, kind, location, date, count, notes, productId, author)
        }
    }

    fun importPhoto(uri: Uri, onDone: (String) -> Unit) {
        var result = ""
        run(after = { onDone(result) }) { result = photos.import(uri) }
    }

    fun readCsv(uri: Uri) {
        var rows: List<CsvStock> = emptyList()
        run(after = { pendingCsv = rows }) { rows = app.backup.readCsv(uri) }
    }
    fun cancelCsv() { if (!busy) pendingCsv = null }
    fun confirmCsv() {
        val rows = pendingCsv ?: return
        var result: ImportResult? = null
        run(after = { pendingCsv = null; result?.let { notify(Words.IMPORT_RESULT(it.added, it.skipped)) } }) {
            result = app.backup.importCsv(rows)
        }
    }
    fun prepareRestore(uri: Uri) {
        var prepared: PreparedRestore? = null
        run(after = { pendingRestore = prepared }) { prepared = app.backup.prepareRestore(uri) }
    }
    fun cancelRestore() {
        if (busy) return
        val staged = pendingRestore; pendingRestore = null
        viewModelScope.launch(Dispatchers.IO) { staged?.directory?.deleteRecursively() }
    }
    fun confirmRestore() {
        val prepared = pendingRestore ?: return
        run(Words.BACKUP_RESTORED(), after = { pendingRestore = null; home() }) {
            try { app.backup.restore(prepared) }
            catch (e: Exception) { withContext(Dispatchers.Main) { pendingRestore = null }; throw e }
        }
    }
    fun settings(settings: AppSettings) {
        run(after = {
            if (!settings.reminders) app.getSystemService(android.app.NotificationManager::class.java).cancel(110)
        }) { repo.settings(settings) }
    }

    override fun onCleared() { pendingRestore?.directory?.deleteRecursively(); super.onCleared() }
}

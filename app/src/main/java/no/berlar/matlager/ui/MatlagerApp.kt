package no.berlar.matlager.ui

import no.berlar.matlager.language.*

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun MatlagerApp(model: MatlagerViewModel) {
    val data by model.inventory.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var today by remember { mutableLongStateOf(LocalDate.now().toEpochDay()) }
    LaunchedEffect(Unit) { model.events.collect { snackbar.showSnackbar(it) } }
    LaunchedEffect(model.page) {
        // A previous success message must not cover Save on the next entry form.
        if (model.page is Page.Add || model.page is Page.Scan) snackbar.currentSnackbarData?.dismiss()
    }
    LaunchedEffect(Unit) { while (true) { today = LocalDate.now().toEpochDay(); delay(30_000) } }
    BackHandler(enabled = model.page != Page.Home) { model.back() }
    MatlagerTheme(data.settings.theme) {
        val page = model.page
        val mainPage = page == Page.Home || page is Page.Stock || page == Page.Dates || page == Page.Locations || page == Page.Settings
        val title = when (page) {
            Page.Home -> "Matlager"
            is Page.Stock -> if (page.locationId == null) Words.YOUR_INVENTORY() else Words.ITEMS_ON_SHELF()
            Page.Dates -> Words.EXPIRY_DATES()
            Page.Locations -> Words.STORAGE_LOCATIONS()
            Page.Settings -> Words.SETTINGS()
            is Page.Scan -> if (page.takeOut) Words.SCAN_TO_TAKE_OUT() else Words.ADD_ITEM()
            is Page.Add -> Words.ADD_ITEM()
            is Page.Detail -> data.products.firstOrNull { it.id == page.productId }?.name ?: Words.PRODUCT()
        }
        Scaffold(topBar = {
            TopAppBar(title = { Text(title, maxLines = 1) }, navigationIcon = {
                if (page != Page.Home) IconButton({ model.back() }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, Words.BACK()) }
            }, actions = {
                if (page is Page.Scan && !page.takeOut) TextButton(model::addWithoutBarcode) {
                    Text(Words.ADD_WITHOUT_BARCODE(), Modifier.widthIn(max = 114.dp), textAlign = TextAlign.End, maxLines = 2)
                } else if (page != Page.Settings) IconButton({ model.navigate(Page.Settings) }) { Icon(Icons.Outlined.Settings, Words.SETTINGS()) }
            })
        }, snackbarHost = { SnackbarHost(snackbar) }, bottomBar = {
            if (mainPage) NavigationBar {
                listOf(Triple(Page.Home, Icons.Outlined.Home, Words.HOME()), Triple(Page.Stock(), Icons.Outlined.Inventory2, Words.STOCK()),
                    Triple(Page.Dates, Icons.Outlined.CalendarMonth, Words.DATES()), Triple(Page.Locations, Icons.Outlined.Storage, Words.SHELVES())).forEach { (target, icon, label) ->
                    NavigationBarItem(selected = page == target || (page is Page.Stock && target is Page.Stock),
                        onClick = { if (page != target) model.navigate(target) }, icon = { Icon(icon, null) }, label = { Text(label) })
                }
            }
        }) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                if (!model.ready) CircularProgressIndicator(Modifier.align(Alignment.Center))
                else key(page) {
                    when (page) {
                        Page.Home -> HomeScreen(model, data, today)
                        is Page.Stock -> StockScreen(model, data, today, page)
                        Page.Dates -> DatesScreen(model, data, today)
                        Page.Locations -> LocationsScreen(model, data)
                        Page.Settings -> SettingsScreen(model, data)
                        is Page.Scan -> ScannerScreen(model, page.takeOut)
                        is Page.Add -> AddScreen(model, data, page.barcode, page.productId)
                        is Page.Detail -> DetailScreen(model, data, today, page)
                    }
                }
                if (model.busy) Surface(color = MaterialTheme.colorScheme.surface.copy(alpha = .88f), modifier = Modifier.fillMaxSize().clickable {}) {
                    Box(contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                }
            }
        }
        model.pendingCsv?.let { rows ->
            ConfirmDialog(Words.IMPORT_CSV(), Words.CSV_PREVIEW(rows.size),
                Words.IMPORT(), model::cancelCsv, model::confirmCsv)
        }
        model.pendingRestore?.let { backup ->
            ConfirmDialog(Words.RESTORE_QUESTION(), Words.RESTORE_WARNING(backup.inventory.products.size, backup.inventory.batches.size),
                Words.REPLACE_AND_RESTORE(), model::cancelRestore, model::confirmRestore)
        }
    }
}

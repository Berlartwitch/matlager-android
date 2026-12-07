package no.berlar.matlager.ui

import no.berlar.matlager.language.*

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import no.berlar.matlager.data.*
import java.text.Collator
import java.util.Locale

@Composable fun HomeScreen(model: MatlagerViewModel, data: Inventory, today: Long) {
    val soon = data.batches.filter { it.dateEpochDay?.let { day -> day in today..(today + data.settings.warningDays) } == true }.sumOf { it.quantity.toLong() }
    val expired = data.batches.filter { it.dateEpochDay?.let { day -> day < today } == true }.sumOf { it.quantity.toLong() }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Text(Words.INVENTORY_OVERVIEW(), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(Words.WHAT_YOU_HAVE_AND_WHERE_TO(), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard(Words.PRODUCTS(), data.products.size.toLong(), Modifier.weight(1f)) { model.navigate(Page.Stock()) }
                StatCard(Words.ITEMS_IN_STOCK(), data.batches.sumOf { it.quantity.toLong() }, Modifier.weight(1f)) { model.navigate(Page.Stock()) }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard(if (data.settings.warningDays == 1) Words.WITHIN_DAY() else Words.WITHIN_DAYS(data.settings.warningDays), soon, Modifier.weight(1f)) { model.navigate(Page.Dates) }
                StatCard(Words.PAST_DATE(), expired, Modifier.weight(1f)) { model.navigate(Page.Dates) }
            }
        }
        item {
            Button({ model.navigate(Page.Scan()) }, Modifier.fillMaxWidth().heightIn(min = 76.dp), shape = MaterialTheme.shapes.large) {
                Icon(Icons.Outlined.QrCodeScanner, null, Modifier.size(30.dp)); Spacer(Modifier.width(14.dp))
                Text(Words.ADD_ITEM(), style = MaterialTheme.typography.titleLarge)
            }
            TextButton({ model.navigate(Page.Add()) }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(Words.ADD_WITHOUT_BARCODE()) }
        }
        item {
            OutlinedButton({ model.navigate(Page.Scan(true)) }, Modifier.fillMaxWidth().heightIn(min = 60.dp)) {
                Icon(Icons.Outlined.RemoveCircleOutline, null); Spacer(Modifier.width(12.dp)); Text(Words.TAKE_OUT_ITEMS())
            }
        }
        if (data.undo != null) item {
            TextButton({ model.run(Words.REMOVAL_UNDONE()) { model.repo.undoWithdrawal() } }, Modifier.fillMaxWidth()) { Text(Words.UNDO_LAST_REMOVAL()) }
        }
        if (data.locations.isEmpty()) item {
            Card {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(Words.START_WITH_A_STORAGE_LOCATION(), style = MaterialTheme.typography.titleMedium)
                    Text(Words.CREATE_AN_AREA_SUCH_AS_PANTRY())
                    FilledTonalButton({ model.navigate(Page.Locations) }) { Text(Words.CREATE_AREA_AND_SHELF()) }
                }
            }
        }
        item { Shortcut(Words.VIEW_INVENTORY(), Icons.Outlined.Inventory2) { model.navigate(Page.Stock()) } }
        item { Shortcut(Words.EXPIRY_DATES(), Icons.Outlined.CalendarMonth) { model.navigate(Page.Dates) } }
        item { Shortcut(Words.STORAGE_LOCATIONS(), Icons.Outlined.Storage) { model.navigate(Page.Locations) } }
        item { Shortcut(Words.SEARCH(), Icons.Outlined.Search) { model.navigate(Page.Stock(focusSearch = true)) } }
    }
}

@Composable private fun StatCard(title: String, number: Long, modifier: Modifier, action: () -> Unit) {
    Card(modifier.clickable(onClick = action)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(number.toString(), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            Text(title, style = MaterialTheme.typography.labelLarge)
        }
    }
}
@Composable private fun Shortcut(text: String, icon: ImageVector, action: () -> Unit) {
    OutlinedCard(onClick = action, Modifier.fillMaxWidth()) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null); Text(text, Modifier.weight(1f).padding(start = 16.dp)); Icon(Icons.Outlined.ChevronRight, null)
        }
    }
}

@Composable fun StockScreen(model: MatlagerViewModel, data: Inventory, today: Long, page: Page.Stock) {
    var query by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf("name") }
    var showEmpty by rememberSaveable { mutableStateOf(false) }
    var location by rememberSaveable { mutableStateOf(page.locationId ?: "all") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (page.focusSearch) focus.requestFocus() }
    val filteredStock = data.batches.filter { location == "all" || it.locationId == location }
    val collator = remember { Collator.getInstance(Locale.forLanguageTag(Language.current.tag)) }
    val products = data.products.filter { product ->
        val stock = filteredStock.filter { it.productId == product.id }
        val matchesQuery = query.isBlank() || product.name.contains(query, true) || product.barcode.orEmpty().contains(query, true) ||
            stock.any { data.locationName(it.locationId).contains(query, true) }
        matchesQuery && (stock.isNotEmpty() || showEmpty && location == "all")
    }.sortedWith { a, b ->
        val asb = filteredStock.filter { it.productId == a.id }; val bsb = filteredStock.filter { it.productId == b.id }
        val compared = when (sort) {
            "date" -> (asb.mapNotNull { it.dateEpochDay }.minOrNull() ?: Long.MAX_VALUE).compareTo(bsb.mapNotNull { it.dateEpochDay }.minOrNull() ?: Long.MAX_VALUE)
            "place" -> collator.compare(asb.map { data.locationName(it.locationId) }.sorted().firstOrNull().orEmpty(), bsb.map { data.locationName(it.locationId) }.sorted().firstOrNull().orEmpty())
            "count" -> bsb.sumOf { it.quantity.toLong() }.compareTo(asb.sumOf { it.quantity.toLong() })
            else -> collator.compare(a.name, b.name)
        }
        if (compared == 0) collator.compare(a.name, b.name) else compared
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().focusRequester(focus), label = { Text(Words.SEARCH_BY_NAME_BARCODE_OR_SHELF()) },
            leadingIcon = { Icon(Icons.Outlined.Search, null) }, singleLine = true) }
        item { SelectField(Words.LOCATION(), location, listOf("all" to Words.ALL_LOCATIONS()) + data.locations.map { it.id to data.locationName(it.id) }) { location = it } }
        item { SelectField(Words.SORT_BY(), sort, listOf("name" to Words.ALPHABETICAL(), "date" to Words.EARLIEST_DATE(), "place" to Words.LOCATION(), "count" to Words.QUANTITY())) { sort = it } }
        item { Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(showEmpty, { showEmpty = it }); Text(Words.INCLUDE_OUT_OF_STOCK_PRODUCTS())
        } }
        if (products.isEmpty()) item { EmptyState(Words.NO_ITEMS_HERE(), Words.ADD_AN_ITEM_OR_CHANGE_YOUR(), Words.ADD_ITEM()) { model.navigate(Page.Scan()) } }
        items(products, key = { it.id }) { product ->
            val stock = filteredStock.filter { it.productId == product.id }
            ProductCard(product, stock, data, today, model)
        }
    }
}

@Composable fun ProductCard(product: Product, stock: List<Batch>, data: Inventory, today: Long, model: MatlagerViewModel) {
    OutlinedCard(onClick = { model.navigate(Page.Detail(product.id)) }, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            ProductImage(product, model)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(product.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(Words.UNIT_COUNT(stock.sumOf { it.quantity.toLong() }), style = MaterialTheme.typography.bodyLarge)
                Text(stock.map { data.locationName(it.locationId) }.distinct().joinToString(" · ").ifBlank { Words.NOTHING_IN_STOCK() },
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                stock.minByOrNull { it.dateEpochDay ?: Long.MAX_VALUE }?.let { DateBadge(it, today, data.settings.warningDays) }
            }
        }
    }
}

@Composable fun DatesScreen(model: MatlagerViewModel, data: Inventory, today: Long) {
    var filter by rememberSaveable { mutableStateOf("30") }
    val stock = data.batches.filter { batch ->
        val day = batch.dateEpochDay
        when (filter) {
            "past" -> day != null && day < today
            "7" -> day != null && day in today..(today + 7)
            "30" -> day != null && day in today..(today + 30)
            "good" -> day != null && day > today + 30
            "undated" -> day == null
            else -> true
        }
    }.sortedBy { it.dateEpochDay ?: Long.MAX_VALUE }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("past" to Words.PAST(), "7" to Words.DAYS_7_DAYS(), "30" to Words.DAYS_30_DAYS(), "good" to Words.OVER_30_DAYS(), "undated" to Words.NO_DATE(), "all" to Words.ALL()).forEach { (id, label) ->
                FilterChip(filter == id, { filter = id }, label = { Text(label) })
            }
        } }
        item { Text(Words.STOCK_SUMMARY(stock.sumOf { it.quantity.toLong() }, stock.size), style = MaterialTheme.typography.titleMedium) }
        item { Text(Words.BEST_BEFORE_REFERS_TO_QUALITY_USE(),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        if (stock.isEmpty()) item { EmptyState(Words.NO_MATCHING_ITEMS(), Words.CHOOSE_ANOTHER_DATE_RANGE_TO_SEE()) }
        items(stock, key = { it.id }) { batch ->
            val product = data.products.first { it.id == batch.productId }
            OutlinedCard(onClick = { model.navigate(Page.Detail(product.id)) }, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(product.name, style = MaterialTheme.typography.titleMedium)
                    DateBadge(batch, today, 30)
                    Text(Words.QUANTITY_AND_LOCATION(batch.quantity, data.locationName(batch.locationId)))
                    if (batch.dateEpochDay?.let { it < today } == true) Text(if (batch.dateKind == DateKind.USE_BY.name) Words.PAST_USE_BY_DATE() else Words.PAST_BEST_BEFORE_DATE(),
                        color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

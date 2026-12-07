package no.berlar.matlager.ui

import no.berlar.matlager.language.*

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import no.berlar.matlager.data.*

@Composable fun DetailScreen(model: MatlagerViewModel, data: Inventory, today: Long, page: Page.Detail) {
    val product = data.products.firstOrNull { it.id == page.productId }
    if (product == null) { EmptyState(Words.PRODUCT_NOT_FOUND(), Words.RETURN_TO_YOUR_INVENTORY()); return }
    val stock = data.stock(product.id).sortedBy { it.dateEpochDay ?: Long.MAX_VALUE }
    var withdrawal by rememberSaveable { mutableStateOf(page.takeOut) }
    var editProduct by remember { mutableStateOf(false) }
    var editBatch by remember { mutableStateOf<Batch?>(null) }
    var deleteBatch by remember { mutableStateOf<Batch?>(null) }
    var deleteProduct by remember { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                ProductImage(product, model, Modifier.size(88.dp))
                Column(Modifier.weight(1f)) {
                    Text(Words.STOCK_COUNT(data.total(product.id)), style = MaterialTheme.typography.headlineSmall)
                    Text(product.barcode ?: Words.NO_BARCODE(), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button({ model.navigate(Page.Add(product.barcode, product.id)) }, Modifier.weight(1f).heightIn(min = 56.dp)) { Icon(Icons.Outlined.Add, null); Text(Words.ADD()) }
                FilledTonalButton({ withdrawal = true }, Modifier.weight(1f).heightIn(min = 56.dp), enabled = stock.isNotEmpty()) { Icon(Icons.Outlined.Remove, null); Text(Words.TAKE_OUT()) }
            }
        }
        item { TextButton({ editProduct = true }) { Icon(Icons.Outlined.Edit, null); Spacer(Modifier.width(8.dp)); Text(Words.EDIT_NAME_PHOTO_AND_DEFAULTS()) } }
        if (data.undo != null) item { TextButton({ model.run(Words.REMOVAL_UNDONE()) { model.repo.undoWithdrawal() } }) { Text(Words.UNDO_LAST_REMOVAL()) } }
        if (stock.isEmpty()) item {
            EmptyState(Words.OUT_OF_STOCK(), Words.WE_LL_REMEMBER_THIS_PRODUCT_NEXT())
            TextButton({ deleteProduct = true }) { Text(Words.DELETE_FROM_PRODUCT_LIST(), color = MaterialTheme.colorScheme.error) }
        }
        items(stock, key = { it.id }) { batch ->
            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (stock.first().id == batch.id) Text(Words.USE_FIRST(), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                    Text(Words.UNIT_COUNT(batch.quantity), style = MaterialTheme.typography.titleLarge)
                    DateBadge(batch, today, data.settings.warningDays)
                    Text(data.locationName(batch.locationId))
                    val added = if (batch.createdAt > 0) java.time.Instant.ofEpochMilli(batch.createdAt)
                        .atZone(java.time.ZoneId.systemDefault()).format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.uuuu HH:mm"))
                        else Words.UNKNOWN_DATE()
                    Text(Words.AUTHOR_AND_TIME(batch.addedBy ?: Words.UNKNOWN_AUTHOR(), added), style = MaterialTheme.typography.bodySmall)
                    if (batch.notes.isNotBlank()) Text(batch.notes, style = MaterialTheme.typography.bodySmall)
                    Row {
                        TextButton({ editBatch = batch }, Modifier.weight(1f)) { Text(Words.EDIT_MOVE()) }
                        IconButton({ deleteBatch = batch }) { Icon(Icons.Outlined.DeleteOutline, Words.DELETE_BATCH()) }
                    }
                }
            }
        }
    }
    if (withdrawal) WithdrawDialog(model, data, product, stock) { withdrawal = false }
    if (editProduct) EditProductDialog(model, data, product) { editProduct = false }
    editBatch?.let { EditBatchDialog(model, data, it) { editBatch = null } }
    deleteBatch?.let { batch -> ConfirmDialog(Words.DELETE_THIS_BATCH(), Words.DELETE_BATCH_BODY(batch.quantity, formattedDate(batch.dateEpochDay)), Words.DELETE(), { deleteBatch = null }) {
        model.run(Words.BATCH_DELETED(), after = { deleteBatch = null }) { model.repo.removeBatch(batch.id) }
    } }
    if (deleteProduct) ConfirmDialog(Words.DELETE_PRODUCT(), Words.THIS_REMOVES_THE_NAME_BARCODE_AND(), Words.DELETE(), { deleteProduct = false }) {
        model.run(Words.PRODUCT_DELETED(), after = { deleteProduct = false; model.home() }) { model.repo.removeProduct(product.id) }
    }
}

@Composable private fun WithdrawDialog(model: MatlagerViewModel, data: Inventory, product: Product, stock: List<Batch>, dismiss: () -> Unit) {
    var count by rememberSaveable { mutableStateOf("1") }
    var group by rememberSaveable { mutableStateOf("auto") }
    val selected = stock.filter { group == "auto" || it.id == group }
    val quantity = count.toIntOrNull() ?: 0
    val canTake = quantity in 1..StockRules.MAX_QUANTITY && selected.sumOf { it.quantity.toLong() } >= quantity
    val plan = if (canTake) StockRules.withdrawal(selected, quantity) else emptyList()
    AlertDialog(onDismissRequest = dismiss, title = { Text(Words.TAKE_PRODUCT(product.name)) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(count, { if (it.length <= 7 && it.all(Char::isDigit)) count = it }, label = { Text(Words.QUANTITY()) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
            SelectField(Words.TAKE_FROM(), group, listOf("auto" to Words.EARLIEST_DATE_FIRST_AUTOMATIC()) + stock.map {
                it.id to Words.BATCH_OPTION(formattedDate(it.dateEpochDay), data.locationName(it.locationId), it.quantity)
            }) { group = it }
            Text(Words.AVAILABLE_COUNT(selected.sumOf { it.quantity.toLong() }))
            plan.forEach { Text(Words.WITHDRAW_PLAN(it.quantity, data.locationName(it.locationId), formattedDate(it.dateEpochDay)), style = MaterialTheme.typography.bodySmall) }
            if (!canTake && count.isNotEmpty()) Text(Words.CHOOSE_A_QUANTITY_YOU_HAVE_IN(), color = MaterialTheme.colorScheme.error)
        }
    }, confirmButton = { TextButton({
        model.run(Words.WITHDRAW_DONE(quantity), after = dismiss) { model.repo.withdraw(product.id, quantity, group.takeUnless { it == "auto" }) }
    }, enabled = canTake && !model.busy) { Text(Words.TAKE_OUT()) } }, dismissButton = { TextButton(dismiss, enabled = !model.busy) { Text(Words.CANCEL()) } })
}

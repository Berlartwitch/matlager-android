package no.berlar.matlager.ui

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
    if (product == null) { EmptyState("Produktet finnes ikke", "Gå tilbake til lageroversikten."); return }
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
                    Text("${data.total(product.id)} stk på lager", style = MaterialTheme.typography.headlineSmall)
                    Text(product.barcode ?: "Uten strekkode", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button({ model.navigate(Page.Add(product.barcode, product.id)) }, Modifier.weight(1f).heightIn(min = 56.dp)) { Icon(Icons.Outlined.Add, null); Text("Legg til") }
                FilledTonalButton({ withdrawal = true }, Modifier.weight(1f).heightIn(min = 56.dp), enabled = stock.isNotEmpty()) { Icon(Icons.Outlined.Remove, null); Text("Ta ut") }
            }
        }
        item { TextButton({ editProduct = true }) { Icon(Icons.Outlined.Edit, null); Spacer(Modifier.width(8.dp)); Text("Endre navn, bilde og standardvalg") } }
        if (data.undo != null) item { TextButton({ model.run("Uttaket er angret") { model.repo.undoWithdrawal() } }) { Text("Angre siste uttak") } }
        if (stock.isEmpty()) item {
            EmptyState("Tomt akkurat nå", "Produktet huskes neste gang du legger til flere.")
            TextButton({ deleteProduct = true }) { Text("Slett produkt fra registeret", color = MaterialTheme.colorScheme.error) }
        }
        items(stock, key = { it.id }) { batch ->
            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (stock.first().id == batch.id) Text("Bruk først", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                    Text("${batch.quantity} stk", style = MaterialTheme.typography.titleLarge)
                    DateBadge(batch, today, data.settings.warningDays)
                    Text(data.locationName(batch.locationId))
                    val added = if (batch.createdAt > 0) java.time.Instant.ofEpochMilli(batch.createdAt)
                        .atZone(java.time.ZoneId.systemDefault()).format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.uuuu HH:mm"))
                        else "Ukjent dato"
                    Text("Lagt til av ${batch.addedBy ?: "ukjent"} · $added", style = MaterialTheme.typography.bodySmall)
                    if (batch.notes.isNotBlank()) Text(batch.notes, style = MaterialTheme.typography.bodySmall)
                    Row {
                        TextButton({ editBatch = batch }, Modifier.weight(1f)) { Text("Endre / flytt") }
                        IconButton({ deleteBatch = batch }) { Icon(Icons.Outlined.DeleteOutline, "Slett varegruppe") }
                    }
                }
            }
        }
    }
    if (withdrawal) WithdrawDialog(model, data, product, stock) { withdrawal = false }
    if (editProduct) EditProductDialog(model, data, product) { editProduct = false }
    editBatch?.let { EditBatchDialog(model, data, it) { editBatch = null } }
    deleteBatch?.let { batch -> ConfirmDialog("Slette varegruppen?", "Dette fjerner ${batch.quantity} varer (${formattedDate(batch.dateEpochDay)}). Produktet blir beholdt.", "Slett", { deleteBatch = null }) {
        model.run("Varegruppen er slettet", after = { deleteBatch = null }) { model.repo.removeBatch(batch.id) }
    } }
    if (deleteProduct) ConfirmDialog("Slette produktet?", "Navnet, strekkoden og standardvalgene fjernes fra produktregisteret.", "Slett", { deleteProduct = false }) {
        model.run("Produktet er slettet", after = { deleteProduct = false; model.home() }) { model.repo.removeProduct(product.id) }
    }
}

@Composable private fun WithdrawDialog(model: MatlagerViewModel, data: Inventory, product: Product, stock: List<Batch>, dismiss: () -> Unit) {
    var count by rememberSaveable { mutableStateOf("1") }
    var group by rememberSaveable { mutableStateOf("auto") }
    val selected = stock.filter { group == "auto" || it.id == group }
    val quantity = count.toIntOrNull() ?: 0
    val canTake = quantity in 1..StockRules.MAX_QUANTITY && selected.sumOf { it.quantity.toLong() } >= quantity
    val plan = if (canTake) StockRules.withdrawal(selected, quantity) else emptyList()
    AlertDialog(onDismissRequest = dismiss, title = { Text("Ta ut ${product.name}") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(count, { if (it.length <= 7 && it.all(Char::isDigit)) count = it }, label = { Text("Antall") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
            SelectField("Trekk fra", group, listOf("auto" to "Eldste dato først (automatisk)") + stock.map {
                it.id to "${formattedDate(it.dateEpochDay)} · ${data.locationName(it.locationId)} · ${it.quantity} stk"
            }) { group = it }
            Text("Tilgjengelig: ${selected.sumOf { it.quantity.toLong() }} stk")
            plan.forEach { Text("${it.quantity} stk fra ${data.locationName(it.locationId)} (${formattedDate(it.dateEpochDay)})", style = MaterialTheme.typography.bodySmall) }
            if (!canTake && count.isNotEmpty()) Text("Velg et antall som finnes på lager.", color = MaterialTheme.colorScheme.error)
        }
    }, confirmButton = { TextButton({
        model.run("$quantity varer tatt ut. Uttaket kan angres.", after = dismiss) { model.repo.withdraw(product.id, quantity, group.takeUnless { it == "auto" }) }
    }, enabled = canTake && !model.busy) { Text("Ta ut") } }, dismissButton = { TextButton(dismiss, enabled = !model.busy) { Text("Avbryt") } })
}

package no.berlar.matlager.ui

import no.berlar.matlager.language.*

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import no.berlar.matlager.data.*

@Composable fun PhotoControls(model: MatlagerViewModel, name: String?, changed: (String?) -> Unit) {
    val context = LocalContext.current
    var cameraUri by rememberSaveable { mutableStateOf<String?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        if (success) cameraUri?.let { model.importPhoto(Uri.parse(it)) { filename -> changed(filename) } }
    }
    fun openCamera() {
        try { val uri = model.photos.cameraUri(); cameraUri = uri.toString(); camera.launch(uri) }
        catch (_: Exception) { model.notify(Words.COULD_NOT_OPEN_CAMERA_CHOOSE_A()) }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        if (allowed) openCamera() else model.notify(Words.CAMERA_ACCESS_DENIED_YOU_CAN_CHOOSE())
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) model.importPhoto(uri) { changed(it) }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ProductImage(null, model, Modifier.size(110.dp), imageName = name)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) openCamera()
                else permission.launch(Manifest.permission.CAMERA)
            }) { Icon(Icons.Outlined.PhotoCamera, null); Spacer(Modifier.width(6.dp)); Text(Words.TAKE_PHOTO()) }
            OutlinedButton({ gallery.launch("image/*") }) { Text(Words.CHOOSE_PHOTO()) }
        }
        if (name != null) TextButton({ changed(null) }) { Text(Words.REMOVE_PHOTO()) }
    }
}

@Composable fun AddScreen(model: MatlagerViewModel, data: Inventory, barcode: String?, productId: String? = null) {
    val existing = if (productId != null) data.products.firstOrNull { it.id == productId }
        else barcode?.let { code -> data.products.firstOrNull { it.barcode == code } }
    val profile by remember { model.repo.dao.observeProfile() }.collectAsState(null)
    var author by rememberSaveable { mutableStateOf("") }
    var editAuthor by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable(barcode) { mutableStateOf(existing?.name ?: "") }
    var nameEdited by rememberSaveable(barcode) { mutableStateOf(false) }
    var lookupMessage by rememberSaveable(barcode) { mutableStateOf("") }
    val context = LocalContext.current
    var lookup by remember { mutableStateOf(LookupChoice.read(context)) }
    LaunchedEffect(barcode, existing?.id, lookup) {
        if (lookup != LookupChoice.ONLINE) return@LaunchedEffect
        if (existing == null && barcode != null && ProductLookup.supports(barcode) && !nameEdited && name.isBlank()) {
            lookupMessage = Words.LOOKING_UP_PRODUCT_NAME()
            val found = ProductLookup.findName(barcode)
            if (!nameEdited) {
                if (found != null) name = found
                lookupMessage = if (found == null) Words.NO_NAME_FOUND_ONLINE_ENTER_IT() else Words.NAME_FROM_OPEN_FOOD_FACTS()
            }
        }
    }
    var image by rememberSaveable(barcode) { mutableStateOf(existing?.imageFile) }
    var count by rememberSaveable(barcode) { mutableStateOf("1") }
    var kind by rememberSaveable(barcode) { mutableStateOf(existing?.defaultDateKind ?: DateKind.BEST_BEFORE.name) }
    // Intentionally blank for each scan, including previously registered products.
    var dateText by rememberSaveable(barcode) { mutableStateOf("") }
    var location by rememberSaveable(barcode) { mutableStateOf(data.registrationLocation(existing)) }
    var notes by rememberSaveable(barcode) { mutableStateOf("") }
    var newPlace by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(if (existing == null) Words.NEW_PRODUCT() else Words.PRODUCT_RECOGNISED(), style = MaterialTheme.typography.titleLarge)
        Text(barcode?.let { Words.BARCODE(it) } ?: Words.NO_BARCODE(), style = MaterialTheme.typography.bodySmall)
        if (lookup == LookupChoice.ASK && existing == null && barcode != null && ProductLookup.supports(barcode)) {
            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Text(Words.LOOKUP(), style = MaterialTheme.typography.titleMedium)
                    Text(Words.LOOKUP_INFO(), style = MaterialTheme.typography.bodyMedium)
                    Button({
                        LookupChoice.ONLINE.save(context)
                        lookup = LookupChoice.ONLINE
                    }) { Text(Words.LOOKUP_ALLOW()) }
                    TextButton({
                        LookupChoice.LOCAL.save(context)
                        lookup = LookupChoice.LOCAL
                    }) { Text(Words.LOOKUP_LOCAL()) }
                }
            }
        }
        OutlinedTextField(name, { if (it.length <= 200) { nameEdited = true; name = it } }, Modifier.fillMaxWidth(), label = { Text(Words.PRODUCT_NAME()) }, singleLine = true)
        if (!nameEdited && lookupMessage.isNotBlank()) Text(lookupMessage, style = MaterialTheme.typography.bodySmall)
        PhotoControls(model, image) { image = it }
        OutlinedTextField(count, { if (it.length <= 7 && it.all(Char::isDigit)) count = it }, Modifier.fillMaxWidth(),
            label = { Text(Words.QUANTITY()) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        SelectField(Words.DATE_TYPE(), kind, DateKind.entries.map { it.name to it.displayLabel }) { kind = it }
        DateInput(dateText) { dateText = it; error = null }
        SelectField(Words.LOCATION(), location, data.locations.map { it.id to data.locationName(it.id) }) { location = it }
        TextButton({ newPlace = true }) { Icon(Icons.Outlined.Add, null); Text(Words.CREATE_NEW_SHELF()) }
        OutlinedTextField(notes, { if (it.length <= 4000) notes = it }, Modifier.fillMaxWidth(), label = { Text(Words.NOTE_OPTIONAL()) }, minLines = 2)
        val currentName=profile?.name.orEmpty()
        if (editAuthor || currentName.startsWith("Telefon ") || currentName.startsWith("Phone ")) {
            OutlinedTextField(author,{ author=it.take(40) },Modifier.fillMaxWidth(),singleLine=true,
                label={ Text(Words.ADDED_BY()) },placeholder={ Text(currentName) },
                supportingText={ Text(Words.WE_LL_REMEMBER_THIS_NAME_LEAVE(currentName)) })
        } else TextButton({ editAuthor=true }) { Text(Words.EDIT_AUTHOR(currentName)) }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button({
            val quantity = count.toIntOrNull()
            val parsedDate = runCatching { DateEntry.parse(dateText) }
            error = when {
                name.isBlank() -> Words.ENTER_THE_PRODUCT_NAME()
                quantity == null || quantity !in 1..StockRules.MAX_QUANTITY -> Words.ENTER_A_QUANTITY_BETWEEN_1_AND(StockRules.MAX_QUANTITY)
                parsedDate.isFailure -> parsedDate.exceptionOrNull()?.message
                data.locations.none { it.id == location } -> Words.CHOOSE_OR_CREATE_A_LOCATION()
                else -> null
            }
            if (error == null) model.save(barcode, name, image, DateKind.parse(kind), requireNotNull(location), parsedDate.getOrNull(), requireNotNull(quantity), notes, existing?.id, author.trim().takeIf { it.isNotEmpty() })
        }, Modifier.fillMaxWidth().heightIn(min = 60.dp), enabled = !model.busy) { Text(Words.SAVE_TO_INVENTORY()) }
    }
    if (newPlace) QuickLocationDialog(model, data, { newPlace = false }) { location = it; newPlace = false }
}

@Composable fun EditProductDialog(model: MatlagerViewModel, data: Inventory, product: Product, dismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(product.name) }
    var image by rememberSaveable { mutableStateOf(product.imageFile) }
    var kind by rememberSaveable { mutableStateOf(product.defaultDateKind) }
    var location by rememberSaveable { mutableStateOf(product.preferredLocationId) }
    AlertDialog(onDismissRequest = dismiss, title = { Text(Words.EDIT_PRODUCT()) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(name, { if (it.length <= 200) name = it }, label = { Text(Words.NAME()) }, singleLine = true)
            PhotoControls(model, image) { image = it }
            SelectField(Words.DEFAULT_DATE_TYPE(), kind, DateKind.entries.map { it.name to it.displayLabel }) { kind = it }
            SelectField(Words.PREFERRED_SHELF(), location, data.locations.map { it.id to data.locationName(it.id) }) { location = it }
        }
    }, confirmButton = { TextButton({ model.run(Words.PRODUCT_UPDATED(), after = dismiss) {
        model.repo.editProduct(product.copy(name = name, imageFile = image, defaultDateKind = kind, preferredLocationId = location))
    } }, enabled = !model.busy && name.isNotBlank()) { Text(Words.SAVE()) } },
        dismissButton = { TextButton(dismiss, enabled = !model.busy) { Text(Words.CANCEL()) } })
}

@Composable fun EditBatchDialog(model: MatlagerViewModel, data: Inventory, batch: Batch, dismiss: () -> Unit) {
    var count by rememberSaveable { mutableStateOf(batch.quantity.toString()) }
    var kind by rememberSaveable { mutableStateOf(batch.dateKind) }
    var dateText by rememberSaveable { mutableStateOf(DateEntry.keyboardValue(batch.dateEpochDay)) }
    var location by rememberSaveable { mutableStateOf(batch.locationId) }
    var notes by rememberSaveable { mutableStateOf(batch.notes) }
    AlertDialog(onDismissRequest = dismiss, title = { Text(Words.EDIT_OR_MOVE_ITEMS()) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(count, { if (it.length <= 7 && it.all(Char::isDigit)) count = it }, label = { Text(Words.QUANTITY()) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            SelectField(Words.DATE_TYPE(), kind, DateKind.entries.map { it.name to it.displayLabel }) { kind = it }
            DateInput(dateText) { dateText = it }
            SelectField(Words.LOCATION(), location, data.locations.map { it.id to data.locationName(it.id) }) { location = it }
            OutlinedTextField(notes, { if (it.length <= 4000) notes = it }, label = { Text(Words.NOTE()) })
        }
    }, confirmButton = { TextButton({ model.run(Words.ITEMS_UPDATED(), after = dismiss) {
        model.repo.editBatch(batch.copy(quantity = requireNotNull(count.toIntOrNull()), dateKind = kind,
            dateEpochDay = DateEntry.parse(dateText), locationId = location, notes = notes))
    } }, enabled = !model.busy && (count.toIntOrNull() ?: 0) in 1..StockRules.MAX_QUANTITY && runCatching { DateEntry.parse(dateText) }.isSuccess) { Text(Words.SAVE()) } },
        dismissButton = { TextButton(dismiss, enabled = !model.busy) { Text(Words.CANCEL()) } })
}

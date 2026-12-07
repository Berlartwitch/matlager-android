package no.berlar.matlager.ui

import no.berlar.matlager.language.*

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import no.berlar.matlager.data.*

@Composable fun LocationsScreen(model: MatlagerViewModel, data: Inventory) {
    var newArea by remember { mutableStateOf(false) }
    var quickPlace by remember { mutableStateOf(false) }
    var editArea by remember { mutableStateOf<Area?>(null) }
    var editLocation by remember { mutableStateOf<Location?>(null) }
    var deletion by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button({ quickPlace = true }, Modifier.weight(1f).heightIn(min = 56.dp)) { Text(Words.NEW_SHELF()) }
                OutlinedButton({ newArea = true }, Modifier.weight(1f).heightIn(min = 56.dp)) { Text(Words.NEW_AREA()) }
            }
        }
        if (data.areas.isEmpty()) item { EmptyState(Words.GIVE_YOUR_ITEMS_A_PLACE(), Words.CREATE_AN_AREA_SUCH_AS_PANTRY_DETAIL()) }
        items(data.areas, key = { it.id }) { area ->
            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(area.name, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                        IconButton({ editArea = area }) { Icon(Icons.Outlined.Edit, Words.RENAME_AREA()) }
                        IconButton({ deletion = Words.DELETE_NAMED_AREA(area.name) to { model.run(Words.AREA_DELETED()) { model.repo.removeArea(area.id) } } }) { Icon(Icons.Outlined.DeleteOutline, Words.DELETE_EMPTY_AREA()) }
                    }
                    val places = data.locations.filter { it.areaId == area.id }
                    if (places.isEmpty()) Text(Words.NO_SHELVES_YET(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    places.forEach { location ->
                        HorizontalDivider()
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton({ model.navigate(Page.Stock(location.id)) }, Modifier.weight(1f)) {
                                Column(Modifier.fillMaxWidth()) {
                                    Text(location.name, style = MaterialTheme.typography.titleMedium)
                                    Text(Words.ITEM_COUNT(data.batches.filter { it.locationId == location.id }.sumOf { it.quantity.toLong() }))
                                }
                            }
                            IconButton({ editLocation = location }) { Icon(Icons.Outlined.Edit, Words.RENAME_SHELF()) }
                            IconButton({ deletion = Words.DELETE_NAMED_SHELF(location.name) to { model.run(Words.SHELF_DELETED()) { model.repo.removeLocation(location.id) } } }) {
                                Icon(Icons.Outlined.DeleteOutline, Words.DELETE_EMPTY_SHELF())
                            }
                        }
                    }
                }
            }
        }
    }
    if (newArea) NameDialog(Words.NEW_AREA(), "", { newArea = false }) { name -> model.run(Words.AREA_CREATED(), after = { newArea = false }) { model.repo.saveArea(name) } }
    editArea?.let { area -> NameDialog(Words.RENAME_AREA(), area.name, { editArea = null }) { name -> model.run(Words.NAME_UPDATED(), after = { editArea = null }) { model.repo.saveArea(name, area.id) } } }
    editLocation?.let { location -> NameDialog(Words.RENAME_SHELF(), location.name, { editLocation = null }) { name -> model.run(Words.NAME_UPDATED(), after = { editLocation = null }) { model.repo.saveLocation(location.areaId, name, location.id) } } }
    if (quickPlace) QuickLocationDialog(model, data, { quickPlace = false }) { quickPlace = false }
    deletion?.let { (title, action) -> ConfirmDialog(title, Words.YOU_CAN_ONLY_DELETE_EMPTY_SHELVES(), Words.DELETE(), { deletion = null }) { deletion = null; action() } }
}

@Composable fun NameDialog(title: String, initial: String, dismiss: () -> Unit, save: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(onDismissRequest = dismiss, title = { Text(title) }, text = {
        OutlinedTextField(name, { if (it.length <= 200) name = it }, label = { Text(Words.NAME()) }, singleLine = true)
    }, confirmButton = { TextButton({ save(name) }, enabled = name.isNotBlank()) { Text(Words.SAVE()) } },
        dismissButton = { TextButton(dismiss) { Text(Words.CANCEL()) } })
}

@Composable fun QuickLocationDialog(model: MatlagerViewModel, data: Inventory, dismiss: () -> Unit, saved: (String) -> Unit) {
    var areaId by rememberSaveable { mutableStateOf(data.areas.firstOrNull()?.id ?: "new") }
    var areaName by rememberSaveable { mutableStateOf("") }
    var shelfName by rememberSaveable { mutableStateOf("") }
    AlertDialog(onDismissRequest = dismiss, title = { Text(Words.NEW_SHELF()) }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SelectField(Words.AREA(), areaId, data.areas.map { it.id to it.name } + ("new" to Words.CREATE_NEW_AREA())) { areaId = it }
            if (areaId == "new") OutlinedTextField(areaName, { if (it.length <= 200) areaName = it }, label = { Text(Words.AREA_NAME()) }, singleLine = true)
            OutlinedTextField(shelfName, { if (it.length <= 200) shelfName = it }, label = { Text(Words.SHELF_NAME()) }, singleLine = true)
        }
    }, confirmButton = { TextButton({
        val area = if (areaId == "new") areaName else data.areas.first { it.id == areaId }.name
        var result = ""
        model.run(Words.SHELF_CREATED(), after = { saved(result) }) { result = model.repo.quickLocation(area, shelfName) }
    }, enabled = !model.busy && shelfName.isNotBlank() && (areaId != "new" || areaName.isNotBlank())) { Text(Words.CREATE()) } },
        dismissButton = { TextButton(dismiss, enabled = !model.busy) { Text(Words.CANCEL()) } })
}

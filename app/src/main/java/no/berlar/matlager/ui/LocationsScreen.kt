package no.berlar.matlager.ui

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
                Button({ quickPlace = true }, Modifier.weight(1f).heightIn(min = 56.dp)) { Text("Ny hylle") }
                OutlinedButton({ newArea = true }, Modifier.weight(1f).heightIn(min = 56.dp)) { Text("Nytt område") }
            }
        }
        if (data.areas.isEmpty()) item { EmptyState("Gi matvarene en plass", "Opprett et område som Matbod eller Kjøkken, og lag dine egne hyller.") }
        items(data.areas, key = { it.id }) { area ->
            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(area.name, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                        IconButton({ editArea = area }) { Icon(Icons.Outlined.Edit, "Endre områdenavn") }
                        IconButton({ deletion = "Slette området ${area.name}?" to { model.run("Området er slettet") { model.repo.removeArea(area.id) } } }) { Icon(Icons.Outlined.DeleteOutline, "Slett tomt område") }
                    }
                    val places = data.locations.filter { it.areaId == area.id }
                    if (places.isEmpty()) Text("Ingen hyller ennå", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    places.forEach { location ->
                        HorizontalDivider()
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton({ model.navigate(Page.Stock(location.id)) }, Modifier.weight(1f)) {
                                Column(Modifier.fillMaxWidth()) {
                                    Text(location.name, style = MaterialTheme.typography.titleMedium)
                                    Text("${data.batches.filter { it.locationId == location.id }.sumOf { it.quantity.toLong() }} varer")
                                }
                            }
                            IconButton({ editLocation = location }) { Icon(Icons.Outlined.Edit, "Endre hyllenavn") }
                            IconButton({ deletion = "Slette hyllen ${location.name}?" to { model.run("Hyllen er slettet") { model.repo.removeLocation(location.id) } } }) {
                                Icon(Icons.Outlined.DeleteOutline, "Slett tom hylle")
                            }
                        }
                    }
                }
            }
        }
    }
    if (newArea) NameDialog("Nytt område", "", { newArea = false }) { name -> model.run("Området er opprettet", after = { newArea = false }) { model.repo.saveArea(name) } }
    editArea?.let { area -> NameDialog("Endre områdenavn", area.name, { editArea = null }) { name -> model.run("Navnet er oppdatert", after = { editArea = null }) { model.repo.saveArea(name, area.id) } } }
    editLocation?.let { location -> NameDialog("Endre hyllenavn", location.name, { editLocation = null }) { name -> model.run("Navnet er oppdatert", after = { editLocation = null }) { model.repo.saveLocation(location.areaId, name, location.id) } } }
    if (quickPlace) QuickLocationDialog(model, data, { quickPlace = false }) { quickPlace = false }
    deletion?.let { (title, action) -> ConfirmDialog(title, "Bare tomme hyller og områder uten hyller kan slettes.", "Slett", { deletion = null }) { deletion = null; action() } }
}

@Composable fun NameDialog(title: String, initial: String, dismiss: () -> Unit, save: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(onDismissRequest = dismiss, title = { Text(title) }, text = {
        OutlinedTextField(name, { if (it.length <= 200) name = it }, label = { Text("Navn") }, singleLine = true)
    }, confirmButton = { TextButton({ save(name) }, enabled = name.isNotBlank()) { Text("Lagre") } },
        dismissButton = { TextButton(dismiss) { Text("Avbryt") } })
}

@Composable fun QuickLocationDialog(model: MatlagerViewModel, data: Inventory, dismiss: () -> Unit, saved: (String) -> Unit) {
    var areaId by rememberSaveable { mutableStateOf(data.areas.firstOrNull()?.id ?: "new") }
    var areaName by rememberSaveable { mutableStateOf("") }
    var shelfName by rememberSaveable { mutableStateOf("") }
    AlertDialog(onDismissRequest = dismiss, title = { Text("Ny hylle") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SelectField("Område", areaId, data.areas.map { it.id to it.name } + ("new" to "Opprett nytt område")) { areaId = it }
            if (areaId == "new") OutlinedTextField(areaName, { if (it.length <= 200) areaName = it }, label = { Text("Områdenavn") }, singleLine = true)
            OutlinedTextField(shelfName, { if (it.length <= 200) shelfName = it }, label = { Text("Hyllenavn") }, singleLine = true)
        }
    }, confirmButton = { TextButton({
        val area = if (areaId == "new") areaName else data.areas.first { it.id == areaId }.name
        var result = ""
        model.run("Hyllen er opprettet", after = { saved(result) }) { result = model.repo.quickLocation(area, shelfName) }
    }, enabled = !model.busy && shelfName.isNotBlank() && (areaId != "new" || areaName.isNotBlank())) { Text("Opprett") } },
        dismissButton = { TextButton(dismiss, enabled = !model.busy) { Text("Avbryt") } })
}

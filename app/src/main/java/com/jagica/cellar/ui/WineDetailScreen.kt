package com.jagica.cellar.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.WineBar
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.jagica.cellar.data.Bottle
import com.jagica.cellar.data.Rack
import com.jagica.cellar.data.Wine

fun locationText(b: Bottle, racks: List<Rack>): String {
    val rack = racks.firstOrNull { it.id == b.rackId } ?: return "Not placed"
    return "${rack.name} · row ${(b.slotRow ?: 0) + 1}, column ${(b.slotCol ?: 0) + 1}"
}

@Composable
fun WineDetailScreen(
    vm: CellarViewModel, wineId: Long,
    onBack: () -> Unit, onEdit: () -> Unit, onPlace: (bottleId: Long, rackId: Long) -> Unit,
) {
    val wine by remember(wineId) { vm.wine(wineId) }.collectAsState(initial = null)
    val bottles by remember(wineId) { vm.bottlesForWine(wineId) }.collectAsState(initial = emptyList())
    val drinks by remember(wineId) { vm.drinksForWine(wineId) }.collectAsState(initial = emptyList())
    val racks by vm.racks.collectAsStateWithLifecycle()

    var confirmDelete by remember { mutableStateOf(false) }
    var addDialog by remember { mutableStateOf(false) }
    var drinkBottle by remember { mutableStateOf<Long?>(null) }
    var placeBottle by remember { mutableStateOf<Long?>(null) }

    val w = wine
    ScreenScaffold(
        title = w?.title() ?: "",
        onBack = onBack,
        actions = {
            if (w != null) {
                IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, "Edit") }
                IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, "Delete") }
            }
        },
    ) { pad ->
        if (w == null) {
            Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.Center) { Text("Wine not found.") }
            return@ScreenScaffold
        }
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
            item { WineHeader(vm, w) }

            item {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Bottles in cellar: ${bottles.size}", style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedButton(onClick = { vm.addBottles(w.id, 1) }) { Text("+1") }
                    TextButton(onClick = { addDialog = true }) { Text("Add…") }
                }
            }
            if (bottles.isNotEmpty()) item {
                FilledTonalButton(
                    onClick = { drinkBottle = (bottles.firstOrNull { it.rackId == null } ?: bottles.first()).id },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                ) {
                    Icon(Icons.Filled.WineBar, null)
                    Text("  Drink a bottle")
                }
            }
            items(bottles, key = { it.id }) { b ->
                BottleRow(
                    b, racks,
                    onDrink = { drinkBottle = b.id },
                    onPlace = { placeBottle = b.id },
                    onUnplace = { vm.unplace(b.id) },
                    onRemove = { vm.removeBottle(b.id) },
                )
            }

            item {
                Text(
                    "Tasting history", style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = 16.dp, top = 20.dp, bottom = 4.dp),
                )
                if (drinks.isEmpty()) Text(
                    "No bottle drunk yet.", style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            items(drinks, key = { "d${it.id}" }) { d ->
                ListItem(
                    headlineContent = { Text(formatDate(d.date)) },
                    supportingContent = { if (d.note.isNotBlank()) Text(d.note) },
                    trailingContent = { Stars(d.rating, size = 16.dp) },
                )
            }
        }
    }

    if (confirmDelete && w != null) ConfirmDialog(
        title = "Delete this wine?",
        text = "This removes the wine and its ${bottles.size} bottle(s). The tasting history is kept.",
        confirm = "Delete", onDismiss = { confirmDelete = false },
        onConfirm = { confirmDelete = false; vm.deleteWine(w, onBack) },
    )
    if (addDialog && w != null) NumberDialog("How many bottles?", 6, { addDialog = false }) { n ->
        addDialog = false; vm.addBottles(w.id, n)
    }
    drinkBottle?.let { id ->
        DrinkDialog(w?.title() ?: "", onDismiss = { drinkBottle = null }) { rating, note ->
            drinkBottle = null; vm.drink(id, rating, note)
        }
    }
    placeBottle?.let { id ->
        RackPicker(racks, onDismiss = { placeBottle = null }) { rack ->
            placeBottle = null; onPlace(id, rack.id)
        }
    }
}

@Composable
private fun WineHeader(vm: CellarViewModel, w: Wine) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        vm.repo.photoFile(w.photo)?.let { file ->
            AsyncImage(
                model = file, contentDescription = "Label", contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(12.dp)),
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            ColourDot(w.colour, 16.dp)
            Text("  ${w.colour}", style = MaterialTheme.typography.bodyLarge)
            readiness(w)?.let { Text("  ·  $it", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium) }
        }
        Info("Appellation", w.appellation)
        Info("Region", listOf(w.region, w.country).filter { it.isNotBlank() }.joinToString(", "))
        Info("Grapes", w.grapes)
        val window = listOfNotNull(w.drinkFrom, w.drinkUntil).joinToString(" – ")
        Info("Drink window", window)
        Info("Price", w.price?.let { "%.2f €".format(it) } ?: "")
        Info("Notes", w.notes)
    }
    HorizontalDivider()
}

@Composable
private fun Info(label: String, value: String) {
    if (value.isBlank()) return
    Row {
        Text("$label: ", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun BottleRow(
    b: Bottle, racks: List<Rack>,
    onDrink: () -> Unit, onPlace: () -> Unit, onUnplace: () -> Unit, onRemove: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    ListItem(
        headlineContent = { Text(locationText(b, racks)) },
        supportingContent = { Text("Added ${formatDate(b.addedAt)}") },
        trailingContent = {
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "Bottle actions") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Drink") }, onClick = { menu = false; onDrink() })
                    DropdownMenuItem(
                        text = { Text(if (b.rackId == null) "Place in a rack" else "Move to another slot") },
                        onClick = { menu = false; onPlace() },
                    )
                    if (b.rackId != null) DropdownMenuItem(
                        text = { Text("Take out of rack") }, onClick = { menu = false; onUnplace() },
                    )
                    DropdownMenuItem(
                        text = { Text("Remove (no history)") }, onClick = { menu = false; onRemove() },
                    )
                }
            }
        },
    )
}

/** Choose a rack; shows a hint when there is none yet. */
@Composable
fun RackPicker(racks: List<Rack>, onDismiss: () -> Unit, onPick: (Rack) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choose a rack") },
        text = {
            if (racks.isEmpty()) Text("No rack yet. Create one in the Cellar tab first.")
            else Column {
                racks.forEach { r ->
                    Text(
                        "${r.name}  (${r.rowCount} × ${r.colCount})",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.fillMaxWidth().clickable { onPick(r) }.padding(vertical = 12.dp),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

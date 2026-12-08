package com.jagica.cellar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jagica.cellar.data.BottleWithWine
import com.jagica.cellar.data.Rack

// ---------------------------------------------------------------- racks list

@Composable
fun CellarScreen(vm: CellarViewModel, openRack: (Long) -> Unit, openWine: (Long) -> Unit) {
    val racks by vm.racks.collectAsStateWithLifecycle()
    val unplaced by vm.unplaced.collectAsStateWithLifecycle()
    var newRack by remember { mutableStateOf(false) }

    ScreenScaffold(
        title = "Cellar map",
        floatingActionButton = {
            FloatingActionButton(onClick = { newRack = true }) { Icon(Icons.Filled.Add, "New rack") }
        },
    ) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
            if (racks.isEmpty()) item {
                Text(
                    "No rack yet. Tap + to describe a rack, a shelf or a wine fridge " +
                        "(name, number of rows and columns).",
                    modifier = Modifier.padding(24.dp), style = MaterialTheme.typography.bodyLarge,
                )
            }
            items(racks, key = { it.id }) { r ->
                ListItem(
                    modifier = Modifier.clickable { openRack(r.id) },
                    leadingContent = { Icon(Icons.Filled.GridView, null) },
                    headlineContent = { Text(r.name, fontWeight = FontWeight.Medium) },
                    supportingContent = { Text("${r.rowCount} rows × ${r.colCount} columns · ${r.rowCount * r.colCount} slots") },
                )
                HorizontalDivider()
            }
            item {
                Text(
                    "Not placed (${unplaced.size})", style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = 16.dp, top = 20.dp, bottom = 4.dp),
                )
                if (unplaced.isEmpty()) Text(
                    "Every bottle has a place.", modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            items(unplaced, key = { "u${it.bottle.id}" }) { bw ->
                ListItem(
                    modifier = Modifier.clickable { openWine(bw.wine.id) },
                    leadingContent = { ColourDot(bw.wine.colour) },
                    headlineContent = { Text(bw.wine.title()) },
                )
            }
        }
    }

    if (newRack) RackDialog(null, onDismiss = { newRack = false }) { name, rows, cols ->
        newRack = false; vm.createRack(name, rows, cols)
    }
}

@Composable
fun RackDialog(rack: Rack?, onDismiss: () -> Unit, onSave: (String, Int, Int) -> Unit) {
    var name by remember { mutableStateOf(rack?.name ?: "") }
    var rows by remember { mutableStateOf(rack?.rowCount?.toString() ?: "6") }
    var cols by remember { mutableStateOf(rack?.colCount?.toString() ?: "8") }
    val r = rows.toIntOrNull()?.takeIf { it in 1..50 }
    val c = cols.toIntOrNull()?.takeIf { it in 1..50 }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (rack == null) "New rack" else "Edit rack") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Name (e.g. Rack A, Fridge)") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        rows, { v -> rows = v.filter { it.isDigit() }.take(2) }, label = { Text("Rows") },
                        singleLine = true, keyboardOptions = numberKeyboard, modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        cols, { v -> cols = v.filter { it.isDigit() }.take(2) }, label = { Text("Columns") },
                        singleLine = true, keyboardOptions = numberKeyboard, modifier = Modifier.weight(1f),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && r != null && c != null,
                onClick = { if (r != null && c != null) onSave(name.trim(), r, c) },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

// ---------------------------------------------------------------- one rack

@Composable
fun RackScreen(
    vm: CellarViewModel, rackId: Long, placeBottleId: Long?,
    onBack: () -> Unit, openWine: (Long) -> Unit,
) {
    val rack by remember(rackId) { vm.rack(rackId) }.collectAsState(initial = null)
    val inRack by remember(rackId) { vm.bottlesInRack(rackId) }.collectAsState(initial = emptyList())
    val unplaced by vm.unplaced.collectAsStateWithLifecycle()

    // Bottle waiting to be dropped into a slot (from the wine screen, or a "Move" here).
    var placing by remember { mutableStateOf(placeBottleId) }
    var cellMenu by remember { mutableStateOf<BottleWithWine?>(null) }
    var pickFor by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var drinkId by remember { mutableStateOf<Long?>(null) }
    var edit by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val r = rack
    val placingTitle = placing?.let { id ->
        inRack.firstOrNull { it.bottle.id == id }?.wine?.title()
            ?: unplaced.firstOrNull { it.bottle.id == id }?.wine?.title()
    }

    ScreenScaffold(
        title = r?.name ?: "Rack",
        onBack = onBack,
        actions = {
            if (r != null) {
                IconButton(onClick = { edit = true }) { Icon(Icons.Filled.Edit, "Edit rack") }
                IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, "Delete rack") }
            }
        },
    ) { pad ->
        if (r == null) {
            Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.Center) { Text("Rack not found.") }
            return@ScreenScaffold
        }
        val bySlot = inRack.associateBy { (it.bottle.slotRow ?: -1) to (it.bottle.slotCol ?: -1) }
        Column(Modifier.padding(pad).fillMaxSize()) {
            if (placing != null) {
                Card(Modifier.fillMaxWidth().padding(12.dp)) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Tap an empty slot for: ${placingTitle ?: "this bottle"}",
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { placing = null }) { Text("Cancel") }
                    }
                }
            } else {
                Text(
                    "${inRack.size} of ${r.rowCount * r.colCount} slots used. Tap a bottle for options, " +
                        "an empty slot to place a bottle.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState())) {
                Column(Modifier.padding(12.dp)) {
                    Row {
                        Box(Modifier.size(28.dp))
                        for (c in 0 until r.colCount) Header("${c + 1}")
                    }
                    for (row in 0 until r.rowCount) {
                        Row {
                            Header("${row + 1}", width = 28)
                            for (col in 0 until r.colCount) {
                                val bw = bySlot[row to col]
                                Slot(bw, highlight = placing != null && bw == null) {
                                    val p = placing
                                    when {
                                        p != null && bw == null ->
                                            vm.place(p, r.id, row, col) {
                                                placing = null
                                                if (placeBottleId != null) onBack()
                                            }
                                        p != null -> Unit // occupied; ignore while placing
                                        bw != null -> cellMenu = bw
                                        else -> pickFor = row to col
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    cellMenu?.let { bw ->
        AlertDialog(
            onDismissRequest = { cellMenu = null },
            title = { Text(bw.wine.title()) },
            text = {
                Text("Row ${(bw.bottle.slotRow ?: 0) + 1}, column ${(bw.bottle.slotCol ?: 0) + 1}")
            },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End) {
                    TextButton(onClick = { cellMenu = null; openWine(bw.wine.id) }) { Text("Open wine") }
                    TextButton(onClick = { cellMenu = null; drinkId = bw.bottle.id }) { Text("Drink") }
                    TextButton(onClick = { cellMenu = null; placing = bw.bottle.id }) {
                        Text("Move")
                    }
                    TextButton(onClick = { cellMenu = null; vm.unplace(bw.bottle.id) }) { Text("Take out of rack") }
                    TextButton(onClick = { cellMenu = null }) { Text("Close") }
                }
            },
        )
    }
    pickFor?.let { (row, col) ->
        AlertDialog(
            onDismissRequest = { pickFor = null },
            title = { Text("Place a bottle in row ${row + 1}, column ${col + 1}") },
            text = {
                if (unplaced.isEmpty()) Text("No unplaced bottle. Add bottles to a wine first.")
                else Column(Modifier.verticalScroll(rememberScrollState())) {
                    unplaced.forEach { bw ->
                        ListItem(
                            modifier = Modifier.clickable {
                                pickFor = null
                                rack?.let { rk -> vm.place(bw.bottle.id, rk.id, row, col) }
                            },
                            leadingContent = { ColourDot(bw.wine.colour) },
                            headlineContent = { Text(bw.wine.title()) },
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pickFor = null }) { Text("Close") } },
        )
    }
    drinkId?.let { id ->
        val title = inRack.firstOrNull { it.bottle.id == id }?.wine?.title() ?: ""
        DrinkDialog(title, onDismiss = { drinkId = null }) { rating, note ->
            drinkId = null; vm.drink(id, rating, note)
        }
    }
    if (edit && r != null) RackDialog(r, onDismiss = { edit = false }) { name, rows, cols ->
        edit = false; vm.updateRack(r.copy(name = name, rowCount = rows, colCount = cols))
    }
    if (confirmDelete && r != null) ConfirmDialog(
        title = "Delete ${r.name}?",
        text = "The ${inRack.size} bottle(s) in it stay in your cellar as \"not placed\".",
        confirm = "Delete", onDismiss = { confirmDelete = false },
        onConfirm = { confirmDelete = false; vm.deleteRack(r.id, onBack) },
    )
}

@Composable
private fun Header(text: String, width: Int = 46) {
    Box(Modifier.size(width.dp, 28.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
    }
}

@Composable
private fun Slot(bw: BottleWithWine?, highlight: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    val base = Modifier.padding(3.dp).size(40.dp)
    val mod = if (bw != null) {
        base.background(colourOf(bw.wine.colour), shape).border(1.dp, Color(0x55000000), shape)
    } else {
        base.border(
            if (highlight) 2.dp else 1.dp,
            if (highlight) MaterialTheme.colorScheme.primary else Color(0x33000000), shape,
        )
    }
    Box(mod.clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        if (bw != null) {
            Text(
                bw.wine.vintage?.let { "'" + (it % 100).toString().padStart(2, '0') }
                    ?: bw.wine.producer.take(2),
                color = onColourOf(bw.wine.colour), fontSize = 11.sp, textAlign = TextAlign.Center,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

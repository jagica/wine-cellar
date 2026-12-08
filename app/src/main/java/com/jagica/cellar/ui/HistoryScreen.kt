package com.jagica.cellar.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jagica.cellar.data.Drink

@Composable
fun HistoryScreen(vm: CellarViewModel, openWine: (Long) -> Unit) {
    val drinks by vm.drinks.collectAsStateWithLifecycle()
    var toDelete by remember { mutableStateOf<Drink?>(null) }

    ScreenScaffold(title = "History · ${drinks.size} bottles drunk") { pad ->
        if (drinks.isEmpty()) {
            Box(Modifier.padding(pad).fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    "Nothing yet. When you drink a bottle, it appears here with your rating and note.",
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            return@ScreenScaffold
        }
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            items(drinks, key = { it.id }) { d ->
                ListItem(
                    modifier = Modifier.clickable(enabled = d.wineId != null) { d.wineId?.let(openWine) },
                    overlineContent = { Text(formatDate(d.date)) },
                    headlineContent = { Text(d.wineTitle, fontWeight = FontWeight.Medium) },
                    supportingContent = {
                        Column {
                            if (d.rating > 0) Stars(d.rating, size = 16.dp)
                            if (d.note.isNotBlank()) Text(d.note)
                        }
                    },
                    trailingContent = {
                        IconButton(onClick = { toDelete = d }) { Icon(Icons.Filled.Delete, "Delete entry") }
                    },
                )
                HorizontalDivider()
            }
        }
    }

    toDelete?.let { d ->
        ConfirmDialog(
            title = "Delete this entry?", text = "${d.wineTitle}, ${formatDate(d.date)}",
            confirm = "Delete", onDismiss = { toDelete = null },
            onConfirm = { toDelete = null; vm.deleteDrink(d.id) },
        )
    }
}

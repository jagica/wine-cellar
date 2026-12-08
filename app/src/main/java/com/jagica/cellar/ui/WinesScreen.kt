package com.jagica.cellar.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jagica.cellar.data.COLOURS
import com.jagica.cellar.scan.LabelParser

@Composable
fun WinesScreen(vm: CellarViewModel, openWine: (Long) -> Unit, addWine: () -> Unit, scan: () -> Unit) {
    val wines by vm.wines.collectAsStateWithLifecycle()
    val total by vm.bottleTotal.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var colour by rememberSaveable { mutableStateOf<String?>(null) }
    var readyOnly by rememberSaveable { mutableStateOf(false) }
    var showEmpty by rememberSaveable { mutableStateOf(false) }

    val q = LabelParser.norm(query.trim())
    val shown = wines.filter { (w, n) ->
        (showEmpty || n > 0) &&
            (colour == null || w.colour == colour) &&
            (!readyOnly || readiness(w) in setOf("Ready", "Drink now", "Past peak")) &&
            (q.isEmpty() || LabelParser.norm(
                listOf(w.producer, w.name, w.appellation, w.region, w.country, w.grapes, w.vintage?.toString() ?: "")
                    .joinToString(" ")
            ).contains(q))
    }

    ScreenScaffold(
        title = "My cellar · $total bottles",
        floatingActionButton = {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SmallFloatingActionButton(onClick = addWine) { Icon(Icons.Filled.Add, "Add wine by hand") }
                FloatingActionButton(onClick = scan) { Icon(Icons.Filled.CameraAlt, "Scan a label") }
            }
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                placeholder = { Text("Search producer, region, grape, year…") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item { FilterChip(readyOnly, { readyOnly = !readyOnly }, { Text("Ready to drink") }) }
                items(COLOURS) { c ->
                    FilterChip(
                        selected = colour == c, onClick = { colour = if (colour == c) null else c },
                        label = { Text(c) }, leadingIcon = { ColourDot(c, 10.dp) },
                    )
                }
                item { FilterChip(showEmpty, { showEmpty = !showEmpty }, { Text("Include finished") }) }
            }
            if (shown.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(
                        if (wines.isEmpty()) "No wines yet.\nTap the camera to scan a label, or + to add one by hand."
                        else "No wine matches.",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            } else {
                LazyColumn(contentPadding = PaddingValues(bottom = 140.dp)) {
                    items(shown, key = { it.wine.id }) { (w, n) ->
                        ListItem(
                            modifier = Modifier.clickable { openWine(w.id) },
                            leadingContent = { ColourDot(w.colour, 18.dp) },
                            headlineContent = { Text(w.title(), fontWeight = FontWeight.Medium) },
                            supportingContent = {
                                val where = listOf(w.appellation, w.region, w.country).filter { it.isNotBlank() }
                                    .distinct().joinToString(" · ")
                                val status = readiness(w)
                                Text(listOfNotNull(where.ifBlank { null }, status).joinToString("  —  "))
                            },
                            trailingContent = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        if (n == 0) "–" else "×$n",
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                }
                            },
                        )
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

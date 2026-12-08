package com.jagica.cellar.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.jagica.cellar.data.COLOURS
import com.jagica.cellar.data.Wine

/** Text-only copy of a wine, so every field can be edited freely. */
private data class Form(
    val producer: String, val name: String, val vintage: String, val colour: String,
    val appellation: String, val region: String, val country: String, val grapes: String,
    val drinkFrom: String, val drinkUntil: String, val price: String, val notes: String,
    val bottles: String,
) {
    fun toWine(base: Wine) = base.copy(
        producer = producer.trim(), name = name.trim(), vintage = vintage.toIntOrNull(), colour = colour,
        appellation = appellation.trim(), region = region.trim(), country = country.trim(), grapes = grapes.trim(),
        drinkFrom = drinkFrom.toIntOrNull(), drinkUntil = drinkUntil.toIntOrNull(),
        price = price.replace(',', '.').toDoubleOrNull(), notes = notes.trim(),
    )

    companion object {
        fun of(w: Wine, isNew: Boolean) = Form(
            w.producer, w.name, w.vintage?.toString() ?: "", w.colour, w.appellation, w.region, w.country,
            w.grapes, w.drinkFrom?.toString() ?: "", w.drinkUntil?.toString() ?: "",
            w.price?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() } ?: "",
            w.notes, if (isNew) "1" else "0",
        )
    }
}

@Composable
fun WineEditScreen(vm: CellarViewModel, wineId: Long, onBack: () -> Unit, onSaved: (Long) -> Unit) {
    var base by remember { mutableStateOf<Wine?>(null) }
    LaunchedEffect(wineId) {
        base = if (wineId == 0L) vm.takeScanDraft() ?: Wine() else vm.repo.dao.wine(wineId) ?: Wine()
    }
    val w = base
    if (w == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    WineForm(vm, w, isNew = wineId == 0L, onBack = onBack, onSaved = onSaved)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WineForm(vm: CellarViewModel, base: Wine, isNew: Boolean, onBack: () -> Unit, onSaved: (Long) -> Unit) {
    var f by remember(base) { mutableStateOf(Form.of(base, isNew)) }
    val canSave = f.producer.isNotBlank() || f.name.isNotBlank()
    val save = {
        if (canSave) vm.saveWine(f.toWine(base), if (isNew) f.bottles.toIntOrNull() ?: 0 else 0, onSaved)
    }
    val photo = vm.repo.photoFile(base.photo)

    ScreenScaffold(
        title = if (isNew) "New wine" else "Edit wine",
        onBack = onBack,
        actions = { IconButton(onClick = { save() }, enabled = canSave) { Icon(Icons.Filled.Check, "Save") } },
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().imePadding().verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (photo != null) {
                AsyncImage(
                    model = photo, contentDescription = "Label",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(12.dp)),
                )
                if (isNew) Text(
                    "Read from the label. Please check every field.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Field("Producer / Château / Domaine", f.producer) { f = f.copy(producer = it) }
            Field("Wine name / cuvée", f.name) { f = f.copy(name = it) }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Field("Vintage", f.vintage, number = true, modifier = Modifier.weight(1f)) {
                    f = f.copy(vintage = it.filter(Char::isDigit).take(4))
                }
                Field("Price €", f.price, number = true, modifier = Modifier.weight(1f)) {
                    f = f.copy(price = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(8))
                }
            }
            Text("Colour", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                COLOURS.forEach { c ->
                    FilterChip(
                        selected = f.colour == c, onClick = { f = f.copy(colour = c) },
                        label = { Text(c) }, leadingIcon = { ColourDot(c, 10.dp) },
                    )
                }
            }
            Field("Appellation", f.appellation) { f = f.copy(appellation = it) }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Field("Region", f.region, modifier = Modifier.weight(1f)) { f = f.copy(region = it) }
                Field("Country", f.country, modifier = Modifier.weight(1f)) { f = f.copy(country = it) }
            }
            Field("Grapes", f.grapes) { f = f.copy(grapes = it) }
            Text("Drink window", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Field("From (year)", f.drinkFrom, number = true, modifier = Modifier.weight(1f)) {
                    f = f.copy(drinkFrom = it.filter(Char::isDigit).take(4))
                }
                Field("Until (year)", f.drinkUntil, number = true, modifier = Modifier.weight(1f)) {
                    f = f.copy(drinkUntil = it.filter(Char::isDigit).take(4))
                }
            }
            Field("Notes", f.notes, singleLine = false) { f = f.copy(notes = it) }
            if (isNew) {
                Field("Bottles to add", f.bottles, number = true) {
                    f = f.copy(bottles = it.filter(Char::isDigit).take(3))
                }
            }
            Button(onClick = { save() }, enabled = canSave, modifier = Modifier.fillMaxWidth()) { Text("Save") }
        }
    }
}

@Composable
private fun Field(
    label: String, value: String, number: Boolean = false, singleLine: Boolean = true,
    modifier: Modifier = Modifier.fillMaxWidth(), onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) },
        singleLine = singleLine, minLines = if (singleLine) 1 else 3,
        keyboardOptions = if (number) numberKeyboard else androidx.compose.foundation.text.KeyboardOptions.Default,
        modifier = modifier,
    )
}

package com.jagica.cellar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.RowScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jagica.cellar.data.Wine
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

private val Wine1 = Color(0xFF7B1E3A)

@Composable
fun CellarTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Wine1,
            onPrimary = Color.White,
            primaryContainer = Color(0xFFF6D9DF),
            onPrimaryContainer = Color(0xFF3E0A1B),
            secondary = Color(0xFF6E5B3E),
            secondaryContainer = Color(0xFFF3E3C7),
            background = Color(0xFFFFFBF8),
            surface = Color(0xFFFFFBF8),
        ),
        content = content,
    )
}

/** Screen with a top bar. Insets: the top bar handles the status bar, the outer scaffold the bottom. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScreenScaffold(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1) },
                navigationIcon = {
                    if (onBack != null) IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = actions,
            )
        },
        floatingActionButton = floatingActionButton,
        content = content,
    )
}

fun colourOf(colour: String): Color = when (colour) {
    "Red" -> Color(0xFF8E1B3A)
    "White" -> Color(0xFFE6D57E)
    "Rosé" -> Color(0xFFF2A2B3)
    "Sparkling" -> Color(0xFFF5EBB0)
    "Sweet" -> Color(0xFFD9A034)
    "Fortified" -> Color(0xFF5A2A1A)
    else -> Color.Gray
}

/** Text colour that reads well on top of [colourOf]. */
fun onColourOf(colour: String): Color =
    if (colour in setOf("White", "Rosé", "Sparkling", "Sweet")) Color(0xFF2B1A10) else Color.White

@Composable
fun ColourDot(colour: String, size: Dp = 14.dp) {
    Box(
        Modifier.size(size).background(colourOf(colour), CircleShape)
            .border(1.dp, Color(0x33000000), CircleShape)
    )
}

/** Drink-window status for the current year. */
fun readiness(w: Wine): String? {
    val year = Calendar.getInstance().get(Calendar.YEAR)
    val from = w.drinkFrom
    val until = w.drinkUntil
    return when {
        from == null && until == null -> null
        until != null && year > until -> "Past peak"
        from != null && year < from -> "Too young"
        until != null && year == until -> "Drink now"
        else -> "Ready"
    }
}

fun formatDate(millis: Long): String = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(millis))

@Composable
fun Stars(rating: Int, onChange: ((Int) -> Unit)? = null, size: Dp = 20.dp) {
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        for (i in 1..5) {
            val mod = if (onChange != null) Modifier.size(size + 12.dp)
                .clickable { onChange(if (rating == i) 0 else i) } else Modifier.size(size)
            Box(mod) {
                Icon(
                    if (i <= rating) Icons.Filled.Star else Icons.Outlined.StarBorder,
                    contentDescription = "$i stars",
                    tint = Color(0xFFC9932B),
                    modifier = Modifier.size(size),
                )
            }
        }
    }
}

/** Ask for rating and note when a bottle is drunk. */
@Composable
fun DrinkDialog(title: String, onDismiss: () -> Unit, onConfirm: (Int, String) -> Unit) {
    var rating by remember { mutableIntStateOf(0) }
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Drink a bottle") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(title, style = MaterialTheme.typography.bodyMedium)
                Stars(rating, onChange = { rating = it }, size = 28.dp)
                OutlinedTextField(
                    value = note, onValueChange = { note = it },
                    label = { Text("Tasting note (optional)") }, minLines = 2,
                )
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(rating, note.trim()) }) { Text("Drink") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun ConfirmDialog(title: String, text: String, confirm: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun NumberDialog(title: String, initial: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    var text by remember { mutableStateOf(initial.toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text, onValueChange = { v -> text = v.filter { it.isDigit() }.take(3) },
                singleLine = true, keyboardOptions = numberKeyboard,
            )
        },
        confirmButton = {
            TextButton(onClick = { text.toIntOrNull()?.takeIf { it > 0 }?.let(onConfirm) }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

val numberKeyboard = androidx.compose.foundation.text.KeyboardOptions(
    keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
)

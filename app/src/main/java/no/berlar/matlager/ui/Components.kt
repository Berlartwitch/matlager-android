package no.berlar.matlager.ui

import no.berlar.matlager.language.*

import android.app.DatePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import no.berlar.matlager.data.*
import java.time.LocalDate

fun formattedDate(day: Long?) = if (day == null) Words.NO_DATE() else DateEntry.format(day)

@Composable fun ProductImage(product: Product?, model: MatlagerViewModel, modifier: Modifier = Modifier, imageName: String? = product?.imageFile) {
    Box(modifier.size(64.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
        Icon(Icons.Outlined.Inventory2, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        if (imageName != null) AsyncImage(model.photos.file(imageName), contentDescription = product?.name ?: Words.PRODUCT_PHOTO(),
            contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    }
}

@Composable fun DateBadge(batch: Batch, today: Long, days: Int = 7) {
    val delta = batch.dateEpochDay?.minus(today)
    val (background, foreground) = when {
        delta == null -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
        delta < 0 -> Color(0xFFFFDAD6) to Color(0xFF8F1D18)
        delta <= days -> Color(0xFFFFE8A3) to Color(0xFF5A4300)
        else -> Color(0xFFD8EDD5) to Color(0xFF234C2C)
    }
    Surface(color = background, contentColor = foreground, shape = RoundedCornerShape(8.dp)) {
        Text(if (delta == null) Words.NO_DATE() else "${DateKind.parse(batch.dateKind).displayLabel} ${formattedDate(batch.dateEpochDay)}",
            Modifier.padding(horizontal = 10.dp, vertical = 6.dp), style = MaterialTheme.typography.labelMedium)
    }
}

@Composable fun EmptyState(title: String, text: String, button: String? = null, action: () -> Unit = {}) {
    Column(Modifier.fillMaxWidth().padding(vertical = 36.dp, horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(Icons.Outlined.Inventory2, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text(text, style = MaterialTheme.typography.bodyMedium)
        if (button != null) Button(action, Modifier.heightIn(min = 52.dp)) { Text(button) }
    }
}

@Composable fun SelectField(label: String, selected: String?, options: List<Pair<String, String>>, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Box {
            OutlinedButton({ expanded = true }, Modifier.fillMaxWidth().heightIn(min = 54.dp)) {
                Text(options.firstOrNull { it.first == selected }?.second ?: Words.CHOOSE(), Modifier.weight(1f))
                Icon(Icons.Outlined.ExpandMore, null)
            }
            DropdownMenu(expanded, { expanded = false }, Modifier.heightIn(max = 340.dp)) {
                options.forEach { (id, text) -> DropdownMenuItem(text = { Text(text) }, onClick = { onSelect(id); expanded = false }) }
            }
        }
    }
}

private val DateSeparators = VisualTransformation { text ->
    val digits = text.text
    if (!digits.all { it in '0'..'9' }) {
        TransformedText(text, OffsetMapping.Identity)
    } else {
        val displayed = DateEntry.withSeparators(digits)
        TransformedText(AnnotatedString(displayed), object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int =
                offset + (if (digits.length > 2 && offset >= 2) 1 else 0) +
                    (if (digits.length > 4 && offset >= 4) 1 else 0)

            override fun transformedToOriginal(offset: Int): Int =
                displayed.take(offset).count { it != '.' }
        })
    }
}

@Composable fun DateInput(value: String, onChange: (String) -> Unit) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    fun finish() { focusManager.clearFocus(force = true); keyboard?.hide() }
    var focused by remember { mutableStateOf(false) }
    val parsed = remember(value) { runCatching { DateEntry.parse(value) } }
    val showError = parsed.isFailure && (!focused || value.count { it in '0'..'9' } >= 6)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(value, { input ->
            val updated = DateEntry.keyboardValue(input)
            val limit = if (updated.all { it in '0'..'9' }) 8 else 20
            if (updated.length <= limit) {
                onChange(updated)
                if (input.length >= value.length && (updated.length == 6 || updated.length == 8) &&
                    runCatching { DateEntry.parse(updated) }.getOrNull() != null) finish()
            }
        },
            Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused },
            label = { Text(Words.DATE_OPTIONAL()) }, placeholder = { Text(Words.DD_MM_YY()) },
            singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            visualTransformation = DateSeparators,
            isError = showError,
            supportingText = { Text(if (showError) parsed.exceptionOrNull()?.message.orEmpty() else Words.LEAVE_BLANK_TO_ADD_WITHOUT_A()) },
            trailingIcon = { if (value.isNotEmpty()) IconButton({ onChange("") }) { Icon(Icons.Outlined.Close, Words.CLEAR_DATE()) } })
        OutlinedButton(onClick = {
        finish()
        val initial = parsed.getOrNull()?.let(LocalDate::ofEpochDay) ?: LocalDate.now()
        DatePickerDialog(context, { _, year, month, day -> onChange(DateEntry.keyboardValue(LocalDate.of(year, month + 1, day).toEpochDay())) },
            initial.year, initial.monthValue - 1, initial.dayOfMonth).apply {
                datePicker.minDate = LocalDate.of(1900, 1, 1).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                datePicker.maxDate = LocalDate.of(2200, 12, 31).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
            }.show()
        }, modifier = Modifier.align(Alignment.End).heightIn(min = 48.dp)) {
        Icon(Icons.Outlined.CalendarMonth, null); Spacer(Modifier.width(8.dp))
        Text(Words.CALENDAR())
        }
    }
}

@Composable fun ConfirmDialog(title: String, text: String, confirm: String = Words.CONFIRM(), dismiss: () -> Unit, action: () -> Unit) {
    AlertDialog(onDismissRequest = dismiss, title = { Text(title) }, text = { Text(text) },
        confirmButton = { TextButton(action) { Text(confirm) } }, dismissButton = { TextButton(dismiss) { Text(Words.CANCEL()) } })
}

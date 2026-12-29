@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.aaron.foodlog.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aaron.foodlog.data.BurnEntry
import com.aaron.foodlog.data.FoodItem
import com.aaron.foodlog.data.Macros
import com.aaron.foodlog.data.Meal
import com.aaron.foodlog.data.Measure
import com.aaron.foodlog.ui.basisLabel
import com.aaron.foodlog.ui.fieldSuffix
import com.aaron.foodlog.ui.kcal
import com.aaron.foodlog.ui.macroLine
import com.aaron.foodlog.ui.parseNum
import com.aaron.foodlog.ui.qty
import com.aaron.foodlog.ui.theme.Neon
import com.aaron.foodlog.ui.toUtcMillis
import com.aaron.foodlog.ui.utcMillisToDate
import java.time.LocalDate

/** Neon filter chip. */
@Composable
fun CyberChip(selected: Boolean, onClick: () -> Unit, label: String, accent: Color = Neon.Cyan) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label.uppercase(), style = MaterialTheme.typography.labelMedium) },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = Color.Transparent,
            labelColor = Neon.TextDim,
            selectedContainerColor = accent.copy(alpha = 0.16f),
            selectedLabelColor = accent,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = Neon.Line,
            selectedBorderColor = accent,
        ),
    )
}

@Composable
fun MealChips(selected: Meal, onSelect: (Meal) -> Unit, modifier: Modifier = Modifier) {
    FlowRow(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Meal.entries.forEach { m -> CyberChip(m == selected, { onSelect(m) }, m.label) }
    }
}

/** Picks how a food is measured (Servings / Grams / Milliliters / Ounces). */
@Composable
fun MeasureChips(selected: Measure, onSelect: (Measure) -> Unit, modifier: Modifier = Modifier, options: List<Measure> = Measure.entries) {
    FlowRow(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { m -> CyberChip(m == selected, { onSelect(m) }, m.label, Neon.Magenta) }
    }
}

private fun presetsFor(m: Measure): List<Double> = when (m) {
    Measure.SERVING -> listOf(0.5, 1.0, 1.5, 2.0)
    Measure.GRAM, Measure.MILLILITER -> listOf(50.0, 100.0, 150.0, 200.0, 250.0)
    Measure.OUNCE -> listOf(1.0, 2.0, 4.0, 8.0)
}

/** Add or edit a logged food: amount in the food's unit + meal, with a live nutrition preview. */
@Composable
fun LogFoodDialog(
    title: String,
    measure: Measure,
    baseAmount: Double,
    servingDesc: String,
    perBase: Macros,
    initialQuantity: Double,
    initialMeal: Meal,
    confirmLabel: String,
    onConfirm: (quantity: Double, meal: Meal) -> Unit,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onResync: (() -> Unit)? = null,
) {
    var text by remember { mutableStateOf(initialQuantity.qty()) }
    var meal by remember { mutableStateOf(initialMeal) }
    val quantity = parseNum(text)
    val valid = quantity != null && quantity > 0
    val base = if (baseAmount > 0) baseAmount else 1.0

    AlertDialog(
        onDismissRequest = onDismiss,
        titleContentColor = Neon.Cyan,
        title = { Text(title.uppercase(), style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                HudLabel(
                    basisLabel(measure, base, servingDesc) + " · ${perBase.kcal.kcal()} kcal" +
                        (if (!measure.isServing && servingDesc.isNotBlank()) "  ($servingDesc)" else "")
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { text = ((quantity ?: measure.step) - measure.step).coerceAtLeast(measure.step / 2).qty() }) {
                        Icon(Icons.Filled.Remove, contentDescription = "Less", tint = Neon.Cyan)
                    }
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        label = { Text(if (measure.isServing) "Servings" else measure.label) },
                        suffix = { Text(measure.fieldSuffix()) },
                        singleLine = true,
                        isError = !valid,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        textStyle = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { text = ((quantity ?: 0.0) + measure.step).qty() }) {
                        Icon(Icons.Filled.Add, contentDescription = "More", tint = Neon.Cyan)
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    presetsFor(measure).forEach { p ->
                        CyberChip(quantity == p, { text = p.qty() }, "${p.qty()} ${measure.fieldSuffix()}", Neon.Violet)
                    }
                }
                MealChips(meal, { meal = it })
                val total = perBase * ((quantity ?: 0.0) / base)
                GlowText("${total.kcal.kcal()} KCAL", Neon.Cyan, MaterialTheme.typography.headlineMedium)
                Text(total.macroLine(), style = MaterialTheme.typography.bodySmall, color = Neon.TextDim)
                if (onResync != null || onDelete != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (onResync != null) {
                            TextButton(onClick = onResync) { Text("Refresh from library") }
                        }
                        Spacer(Modifier.weight(1f))
                        if (onDelete != null) {
                            TextButton(
                                onClick = onDelete,
                                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            ) { Text("Delete") }
                        }
                    }
                }
            }
        },
        confirmButton = {
            NeonButton(enabled = valid, onClick = { onConfirm(quantity ?: base, meal) }) { Text(confirmLabel.uppercase()) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun BurnDialog(
    initial: BurnEntry,
    onSave: (BurnEntry) -> Unit,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    var label by remember { mutableStateOf(initial.label) }
    var kcalText by remember { mutableStateOf(if (initial.id == 0L) "" else initial.kcal.qty()) }
    val kcal = parseNum(kcalText)
    val valid = kcal != null && kcal >= 0

    AlertDialog(
        onDismissRequest = onDismiss,
        titleContentColor = Neon.Yellow,
        title = { Text((if (initial.id == 0L) "Log burn" else "Edit burn").uppercase(), style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = kcalText, onValueChange = { kcalText = it },
                    label = { Text("Calories burned") }, suffix = { Text("kcal") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    textStyle = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = label, onValueChange = { label = it },
                    label = { Text("Activity (optional)") },
                    placeholder = { Text("Run, lifting, watch total…") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                if (onDelete != null) {
                    TextButton(
                        onClick = onDelete,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) { Text("Delete") }
                }
            }
        },
        confirmButton = {
            NeonButton(enabled = valid, accent = Neon.Yellow, onClick = {
                onSave(initial.copy(label = label.trim().ifEmpty { "Exercise" }, kcal = kcal ?: 0.0))
            }) { Text("SAVE") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun DayPickerDialog(initial: LocalDate, maxDate: LocalDate, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val maxMillis = maxDate.toUtcMillis()
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial.toUtcMillis(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= maxMillis
            override fun isSelectableYear(year: Int) = year <= maxDate.year
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { onPick(it.utcMillisToDate()) }
                onDismiss()
            }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    ) {
        DatePicker(state = state)
    }
}

@Composable
fun DateRangeDialog(
    start: LocalDate?,
    end: LocalDate?,
    onPick: (LocalDate, LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    val state = rememberDateRangePickerState(
        initialSelectedStartDateMillis = start?.toUtcMillis(),
        initialSelectedEndDateMillis = end?.toUtcMillis(),
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = state.selectedStartDateMillis != null,
                onClick = {
                    val s = state.selectedStartDateMillis?.utcMillisToDate()
                    if (s != null) {
                        val e = state.selectedEndDateMillis?.utcMillisToDate() ?: s
                        onPick(s, e)
                    }
                },
            ) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    ) {
        DateRangePicker(
            state = state,
            modifier = Modifier.weight(1f),
            title = { Text("SELECT PERIOD", Modifier.padding(start = 24.dp, top = 16.dp), style = MaterialTheme.typography.titleMedium) },
            showModeToggle = false,
        )
    }
}

/** One library food in a list. */
@Composable
fun FoodListRow(item: FoodItem, onClick: () -> Unit) {
    val f = item.food
    val m = f.measure
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            f.isAssembly -> Icon(Icons.Filled.Layers, "Assembly", tint = Neon.Magenta, modifier = Modifier.size(20.dp))
            !m.isServing -> Icon(Icons.Filled.Scale, "Measured by ${m.label}", tint = Neon.Violet, modifier = Modifier.size(20.dp))
            else -> Spacer(Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(f.name, style = MaterialTheme.typography.bodyLarge, color = Neon.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "${basisLabel(m, f.safeBase, f.servingDesc)} · ${item.perBase.macroLine()}",
                style = MaterialTheme.typography.bodySmall,
                color = Neon.TextDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(item.perBase.kcal.kcal(), style = MaterialTheme.typography.titleMedium, color = Neon.Cyan)
            HudLabel("kcal")
        }
    }
}

/** Searchable single-pick list of foods. */
@Composable
fun FoodPickerDialog(
    title: String,
    options: List<FoodItem>,
    onPick: (FoodItem) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(options, query) {
        val q = query.trim()
        if (q.isEmpty()) options else options.filter { it.food.name.contains(q, ignoreCase = true) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        titleContentColor = Neon.Cyan,
        title = { Text(title.uppercase(), style = MaterialTheme.typography.titleLarge) },
        text = {
            Column {
                OutlinedTextField(
                    value = query, onValueChange = { query = it },
                    leadingIcon = { Icon(Icons.Filled.Search, null) },
                    placeholder = { Text("Search") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(Modifier.heightIn(max = 400.dp).padding(top = 8.dp)) {
                    items(filtered, key = { it.food.id }) { item ->
                        FoodListRow(item) { onPick(item) }
                        NeonDivider()
                    }
                    if (filtered.isEmpty()) {
                        item { Text("No matches", Modifier.padding(16.dp), color = Neon.TextDim) }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

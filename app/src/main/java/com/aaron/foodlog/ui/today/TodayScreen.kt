@file:OptIn(ExperimentalMaterial3Api::class)

package com.aaron.foodlog.ui.today

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aaron.foodlog.appViewModel
import com.aaron.foodlog.data.BurnEntry
import com.aaron.foodlog.data.FoodItem
import com.aaron.foodlog.data.LogEntry
import com.aaron.foodlog.data.Macros
import com.aaron.foodlog.data.Meal
import com.aaron.foodlog.data.fillDays
import com.aaron.foodlog.ui.components.BurnDialog
import com.aaron.foodlog.ui.components.CyberChip
import com.aaron.foodlog.ui.components.DayPickerDialog
import com.aaron.foodlog.ui.components.GlowText
import com.aaron.foodlog.ui.components.HudLabel
import com.aaron.foodlog.ui.components.LogFoodDialog
import com.aaron.foodlog.ui.components.MacroSplitBar
import com.aaron.foodlog.ui.components.NeonButton
import com.aaron.foodlog.ui.components.NeonDivider
import com.aaron.foodlog.ui.components.NeonOutlinedButton
import com.aaron.foodlog.ui.components.NeonPanel
import com.aaron.foodlog.ui.components.PeriodCard
import com.aaron.foodlog.ui.components.SectionTitle
import com.aaron.foodlog.ui.components.SevenDayCard
import com.aaron.foodlog.ui.components.cyberTopBarColors
import com.aaron.foodlog.ui.formatAmount
import com.aaron.foodlog.ui.fullLabel
import com.aaron.foodlog.ui.kcal
import com.aaron.foodlog.ui.label
import com.aaron.foodlog.ui.theme.Neon
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Accent colour per meal. */
fun Meal.accent(): Color = when (this) {
    Meal.BREAKFAST -> Neon.Yellow
    Meal.LUNCH -> Neon.Cyan
    Meal.DINNER -> Neon.Magenta
    Meal.SNACK -> Neon.Violet
}

@Composable
fun TodayScreen(onAddFood: (Meal) -> Unit, onViewHistory: () -> Unit) {
    val vm = appViewModel { TodayViewModel(it) }
    val date by vm.date.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    val entries by vm.entries.collectAsStateWithLifecycle()
    val burns by vm.burns.collectAsStateWithLifecycle()
    val baseline by vm.baseline.collectAsStateWithLifecycle()
    val summaries by vm.summaries.collectAsStateWithLifecycle()
    val period by vm.period.collectAsStateWithLifecycle()
    val quickFoods by vm.quickFoods.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var showDatePicker by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<LogEntry?>(null) }
    var quickLog by remember { mutableStateOf<Pair<FoodItem, Double>?>(null) }
    var editingBurn by remember { mutableStateOf<BurnEntry?>(null) }

    val consumed = entries.fold(Macros()) { acc, e -> acc + e.total() }
    val exercise = burns.sumOf { it.kcal }
    val burned = baseline + exercise
    val net = consumed.kcal - burned

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                colors = cyberTopBarColors(),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { vm.shiftDate(-1) }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous day")
                        }
                        Row(
                            Modifier.clickable { showDatePicker = true }.padding(horizontal = 4.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                GlowText(date.label(today).uppercase(), Neon.Cyan, MaterialTheme.typography.titleLarge, glow = 16f)
                                HudLabel(date.fullLabel(today))
                            }
                            Icon(Icons.Filled.ArrowDropDown, contentDescription = "Pick date")
                        }
                        IconButton(onClick = { vm.shiftDate(1) }, enabled = date.isBefore(today)) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next day")
                        }
                    }
                },
                actions = {
                    if (date != today) TextButton(onClick = { vm.setDate(today) }) { Text("TODAY", style = MaterialTheme.typography.labelLarge) }
                },
            )
        },
    ) { pad ->
        LazyColumn(
            modifier = Modifier.padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "summary") { StatusPanel(consumed, exercise, baseline, burned, net) }
            item(key = "quick") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        NeonButton(onClick = { onAddFood(Meal.forNow()) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.Add, null); Spacer(Modifier.width(6.dp)); Text("LOG FOOD")
                        }
                        NeonOutlinedButton(
                            onClick = { editingBurn = vm.newBurn() },
                            accent = Neon.Yellow,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Filled.LocalFireDepartment, null); Spacer(Modifier.width(6.dp)); Text("LOG BURN")
                        }
                    }
                    if (quickFoods.isNotEmpty()) {
                        HudLabel("Quick add")
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(quickFoods, key = { it.food.id }) { f ->
                                CyberChip(
                                    selected = false,
                                    onClick = { scope.launch { quickLog = f to vm.defaultQuantity(f) } },
                                    label = f.food.name,
                                    accent = Neon.Cyan,
                                )
                            }
                        }
                    }
                }
            }
            Meal.entries.forEach { meal ->
                item(key = "meal-${meal.name}") {
                    MealPanel(
                        meal = meal,
                        entries = entries.filter { it.meal == meal.ordinal },
                        onAdd = { onAddFood(meal) },
                        onEdit = { editingEntry = it },
                    )
                }
            }
            item(key = "burn") {
                BurnPanel(burns, baseline, onAdd = { editingBurn = vm.newBurn() }, onEdit = { editingBurn = it })
            }
            item(key = "trend") {
                SevenDayCard(fillDays(summaries, today.minusDays(6), today, baseline), today, onViewHistory)
            }
            item(key = "period") {
                PeriodCard(summaries, period, today, vm::setPeriod)
            }
        }
    }

    if (showDatePicker) {
        DayPickerDialog(date, today, onPick = vm::setDate, onDismiss = { showDatePicker = false })
    }

    quickLog?.let { (f, qty) ->
        LogFoodDialog(
            title = f.food.name, measure = f.food.measure, baseAmount = f.food.safeBase,
            servingDesc = f.food.servingDesc, perBase = f.perBase,
            initialQuantity = qty, initialMeal = Meal.forNow(), confirmLabel = "Add",
            onConfirm = { q, m -> vm.logFood(f.food.id, q, m); quickLog = null },
            onDismiss = { quickLog = null },
        )
    }

    editingEntry?.let { e ->
        LogFoodDialog(
            title = e.foodName, measure = e.measure, baseAmount = e.safeBase,
            servingDesc = e.servingDesc, perBase = e.perBase(),
            initialQuantity = e.quantity, initialMeal = Meal.of(e.meal), confirmLabel = "Save",
            onConfirm = { q, m ->
                vm.updateEntry(e.copy(servings = q / e.safeBase, meal = m.ordinal))
                editingEntry = null
            },
            onDismiss = { editingEntry = null },
            onDelete = { vm.deleteEntry(e); editingEntry = null },
            onResync = if (e.foodId != null) ({ vm.resync(e); editingEntry = null }) else null,
        )
    }

    editingBurn?.let { b ->
        BurnDialog(
            initial = b,
            onSave = { vm.saveBurn(it); editingBurn = null },
            onDismiss = { editingBurn = null },
            onDelete = if (b.id != 0L) ({ vm.deleteBurn(b); editingBurn = null }) else null,
        )
    }
}

@Composable
private fun StatusPanel(consumed: Macros, exercise: Double, baseline: Double, burned: Double, net: Double) {
    val deficit = net < 0
    val netColor = if (deficit) Neon.Green else Neon.Orange
    NeonPanel(accent = netColor) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            HudLabel(if (deficit) "▼ Net deficit" else "▲ Net surplus", color = netColor)
            Row(verticalAlignment = Alignment.Bottom) {
                GlowText(abs(net).kcal(), netColor, MaterialTheme.typography.displaySmall, glow = 28f)
                Spacer(Modifier.width(8.dp))
                HudLabel("kcal", Modifier.padding(bottom = 8.dp), color = netColor)
            }
            NeonDivider()
            Row(Modifier.fillMaxWidth()) {
                Stat("Eaten", consumed.kcal.kcal(), Neon.Cyan, Modifier.weight(1f))
                Stat("Burned", burned.kcal(), Neon.Yellow, Modifier.weight(1f))
            }
            MacroSplitBar(consumed.protein, consumed.carbs, consumed.fat)
            if (baseline > 0) {
                HudLabel("burn = ${baseline.kcal()} baseline + ${exercise.kcal()} logged")
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(modifier) {
        HudLabel(label)
        GlowText(value, color, MaterialTheme.typography.headlineSmall, glow = 16f)
    }
}

@Composable
private fun MealPanel(meal: Meal, entries: List<LogEntry>, onAdd: () -> Unit, onEdit: (LogEntry) -> Unit) {
    val total = entries.sumOf { it.total().kcal }
    val accent = meal.accent()
    NeonPanel(accent = accent) {
        Column(Modifier.padding(vertical = 4.dp)) {
            Row(Modifier.padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                SectionTitle(meal.label, Modifier.weight(1f), color = accent)
                if (entries.isNotEmpty()) {
                    Text("${total.kcal()} kcal", style = MaterialTheme.typography.labelLarge, color = accent)
                }
                IconButton(onClick = onAdd) { Icon(Icons.Filled.Add, contentDescription = "Add to ${meal.label}", tint = accent) }
            }
            entries.forEachIndexed { i, e ->
                if (i > 0) NeonDivider(Modifier.padding(horizontal = 16.dp))
                EntryRow(
                    title = e.foodName,
                    subtitle = formatAmount(e.quantity, e.measure, e.servingDesc),
                    kcal = e.total().kcal,
                    color = accent,
                    onClick = { onEdit(e) },
                )
            }
            if (entries.isEmpty()) {
                HudLabel("— empty —", Modifier.padding(start = 16.dp, bottom = 12.dp))
            }
        }
    }
}

@Composable
private fun BurnPanel(burns: List<BurnEntry>, baseline: Double, onAdd: () -> Unit, onEdit: (BurnEntry) -> Unit) {
    NeonPanel(accent = Neon.Yellow) {
        Column(Modifier.padding(vertical = 4.dp)) {
            Row(Modifier.padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                SectionTitle("Burn", Modifier.weight(1f), color = Neon.Yellow)
                IconButton(onClick = onAdd) { Icon(Icons.Filled.Add, contentDescription = "Add calories burned", tint = Neon.Yellow) }
            }
            if (baseline > 0) {
                EntryRow("Baseline", "set in Settings", baseline, Neon.Yellow, onClick = null)
            }
            burns.forEach { b -> EntryRow(b.label, null, b.kcal, Neon.Yellow) { onEdit(b) } }
            if (burns.isEmpty() && baseline <= 0) {
                HudLabel("— empty —", Modifier.padding(start = 16.dp, bottom = 12.dp))
            }
        }
    }
}

@Composable
private fun EntryRow(title: String, subtitle: String?, kcal: Double, color: Color, onClick: (() -> Unit)?) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = Neon.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Neon.TextDim)
            }
        }
        Text(kcal.kcal(), style = MaterialTheme.typography.titleMedium, color = color)
    }
}

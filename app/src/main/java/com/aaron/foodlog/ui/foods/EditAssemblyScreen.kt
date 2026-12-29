@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.aaron.foodlog.ui.foods

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.aaron.foodlog.AppContainer
import com.aaron.foodlog.appViewModel
import com.aaron.foodlog.data.Food
import com.aaron.foodlog.data.FoodItem
import com.aaron.foodlog.data.MacroCalc
import com.aaron.foodlog.data.Macros
import com.aaron.foodlog.data.Measure
import com.aaron.foodlog.ui.basisLabel
import com.aaron.foodlog.ui.components.FoodPickerDialog
import com.aaron.foodlog.ui.components.GlowText
import com.aaron.foodlog.ui.components.HudLabel
import com.aaron.foodlog.ui.components.MacroSplitBar
import com.aaron.foodlog.ui.components.MeasureChips
import com.aaron.foodlog.ui.components.NeonButton
import com.aaron.foodlog.ui.components.NeonOutlinedButton
import com.aaron.foodlog.ui.components.NeonPanel
import com.aaron.foodlog.ui.components.SectionTitle
import com.aaron.foodlog.ui.components.cyberTopBarColors
import com.aaron.foodlog.ui.fieldSuffix
import com.aaron.foodlog.ui.kcal
import com.aaron.foodlog.ui.macroLine
import com.aaron.foodlog.ui.parseNum
import com.aaron.foodlog.ui.qty
import com.aaron.foodlog.ui.theme.Neon
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** One ingredient row; [qtyText] is in the ingredient's own unit. */
data class CompRow(val key: Long, val foodId: Long, val qtyText: String)

/** Units an assembly itself can be logged in. */
val AssemblyMeasures = listOf(Measure.SERVING, Measure.GRAM, Measure.MILLILITER)

class EditAssemblyViewModel(private val c: AppContainer, private val id: Long) : ViewModel() {
    var name by mutableStateOf("")
    var serving by mutableStateOf("")
    var measure by mutableStateOf(Measure.SERVING)
    var batch by mutableStateOf("1")
    var error by mutableStateOf<String?>(null)
    val rows = mutableStateListOf<CompRow>()
    private var existing: Food? = null
    private var nextKey = 0L
    private var busy = false
    val isNew get() = id <= 0

    val foods = c.repo.foods.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        if (id > 0) viewModelScope.launch {
            c.repo.getFood(id)?.let { f ->
                existing = f
                name = f.name; serving = f.servingDesc; batch = f.batchServings.qty(); measure = f.measure
            }
            rows.addAll(c.repo.getComponents(id).map { CompRow(nextKey++, it.componentId, it.servings.qty()) })
        }
    }

    /** Base amount the assembly's nutrition is expressed per: 1 serving, or 100 g / 100 ml. */
    val assemblyBase: Double get() = measure.defaultBase

    fun changeMeasure(m: Measure) {
        if (m == measure) return
        measure = m
        batch = if (m.isServing) "1" else ""
    }

    /** Foods that can be added without creating a loop (an assembly can't contain itself). */
    fun pickable(all: List<FoodItem>): List<FoodItem> {
        if (id <= 0) return all
        val children = all.associate { item -> item.food.id to item.components.map { it.componentId } }
        return all.filter { it.food.id != id && !MacroCalc.contains(it.food.id, id, children) }
    }

    fun add(item: FoodItem) { rows.add(CompRow(nextKey++, item.food.id, item.food.safeBase.qty())) }

    fun setQty(key: Long, text: String) {
        val i = rows.indexOfFirst { it.key == key }
        if (i >= 0) rows[i] = rows[i].copy(qtyText = text)
    }

    fun remove(key: Long) { rows.removeAll { it.key == key } }

    fun save(onDone: () -> Unit) = viewModelScope.launch {
        if (busy) return@launch
        busy = true
        var ok = false
        try {
            val n = name.trim()
            if (n.isEmpty()) { error = "Name is required."; return@launch }
            val b = parseNum(batch)
            if (b == null || b <= 0) {
                error = if (measure.isServing) "\"Recipe makes\" must be a number above 0."
                else "Enter the finished recipe's total ${measure.label.lowercase()}."
                return@launch
            }
            if (rows.isEmpty()) { error = "Add at least one ingredient."; return@launch }
            val comps = rows.map { r ->
                val q = parseNum(r.qtyText)
                if (q == null || q <= 0) { error = "Every ingredient needs an amount above 0."; return@launch }
                r.foodId to q
            }
            val dup = c.repo.findByName(n)
            if (dup != null && dup.id != existing?.id) { error = "\"${dup.name}\" already exists in the library."; return@launch }
            val start = existing ?: Food(name = n, isAssembly = true)
            c.repo.saveAssembly(
                start.copy(
                    name = n, servingDesc = serving.trim(), batchServings = b, isAssembly = true,
                    unit = measure.key, baseAmount = assemblyBase,
                ),
                comps,
            )
            ok = true
            onDone()
        } finally {
            if (!ok) busy = false
        }
    }

    fun delete(onDone: () -> Unit) = viewModelScope.launch {
        if (busy) return@launch
        val f = existing ?: return@launch
        val used = c.repo.assembliesUsing(f.id)
        if (used.isNotEmpty()) {
            error = "Used in: ${used.joinToString { it.name }}. Remove it from those first."
            return@launch
        }
        busy = true
        c.repo.deleteFood(f)
        onDone()
    }
}

@Composable
fun EditAssemblyScreen(id: Long, onDone: () -> Unit) {
    val vm = appViewModel { EditAssemblyViewModel(it, id) }
    val foods by vm.foods.collectAsStateWithLifecycle()
    val byId = remember(foods) { foods.associateBy { it.food.id } }
    var showPicker by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val total = vm.rows.fold(Macros()) { acc, r ->
        val item = byId[r.foodId]
        acc + (item?.macrosFor(parseNum(r.qtyText) ?: 0.0) ?: Macros())
    }
    val batch = parseNum(vm.batch)?.takeIf { it > 0 }
    val perBase = if (batch != null) total * (vm.assemblyBase / batch) else null
    val perLabel = if (vm.measure.isServing) "Per serving" else "Per ${vm.assemblyBase.qty()} ${vm.measure.short}"

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = cyberTopBarColors(),
                title = {
                    GlowText(if (vm.isNew) "NEW ASSEMBLY" else "EDIT ASSEMBLY", Neon.Magenta, MaterialTheme.typography.titleLarge, glow = 16f)
                },
                navigationIcon = { IconButton(onClick = onDone) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = { TextButton(onClick = { vm.save(onDone) }) { Text("SAVE", style = MaterialTheme.typography.labelLarge) } },
            )
        },
    ) { pad ->
        LazyColumn(
            Modifier
                .padding(pad)
                .consumeWindowInsets(pad)
                .imePadding()
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                OutlinedTextField(
                    vm.name, { vm.name = it }, label = { Text("Name") },
                    placeholder = { Text("e.g. Morning smoothie") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    textStyle = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                NeonPanel(accent = Neon.Magenta) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionTitle("Log it by", color = Neon.Magenta)
                        MeasureChips(vm.measure, vm::changeMeasure, options = AssemblyMeasures)
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedTextField(
                                vm.batch, { vm.batch = it },
                                label = { Text(if (vm.measure.isServing) "Recipe makes" else "Finished weight") },
                                suffix = { Text(if (vm.measure.isServing) "servings" else vm.measure.short) },
                                singleLine = true,
                                isError = parseNum(vm.batch)?.let { it <= 0 } ?: true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f),
                            )
                            if (vm.measure.isServing) {
                                OutlinedTextField(
                                    vm.serving, { vm.serving = it }, label = { Text("1 serving is") },
                                    placeholder = { Text("1 smoothie") }, singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        HudLabel(
                            if (vm.measure.isServing) "Smoothie = 1 serving. Pot of chili = 6 servings."
                            else "Weigh the finished batch, then log how many ${vm.measure.short} you eat."
                        )
                    }
                }
            }
            item {
                NeonPanel {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        HudLabel(perLabel)
                        if (perBase != null) {
                            Row(verticalAlignment = Alignment.Bottom) {
                                GlowText(perBase.kcal.kcal(), Neon.Cyan, MaterialTheme.typography.headlineMedium)
                                Spacer(Modifier.width(6.dp))
                                HudLabel("kcal", Modifier.padding(bottom = 4.dp), color = Neon.Cyan)
                            }
                            MacroSplitBar(perBase.protein, perBase.carbs, perBase.fat)
                        } else {
                            Text("Enter the batch size to see per-${if (vm.measure.isServing) "serving" else vm.measure.short} values", color = Neon.TextDim)
                        }
                        HudLabel("Whole recipe: ${total.kcal.kcal()} kcal · ${total.macroLine()}")
                    }
                }
            }
            item { SectionTitle("Ingredients · whole recipe") }
            items(vm.rows, key = { it.key }) { r ->
                val item = byId[r.foodId]
                ComponentRow(
                    item = item,
                    qtyText = r.qtyText,
                    onQty = { vm.setQty(r.key, it) },
                    onRemove = { vm.remove(r.key) },
                )
            }
            item {
                NeonOutlinedButton(onClick = { showPicker = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Add, null); Spacer(Modifier.width(6.dp)); Text("ADD INGREDIENT")
                }
            }
            vm.error?.let { msg -> item { Text(msg, color = MaterialTheme.colorScheme.error) } }
            item {
                NeonButton(onClick = { vm.save(onDone) }, accent = Neon.Magenta, modifier = Modifier.fillMaxWidth()) {
                    Text("SAVE ASSEMBLY")
                }
            }
            if (!vm.isNew) {
                item {
                    NeonOutlinedButton(
                        onClick = { confirmDelete = true },
                        accent = Neon.Red,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("DELETE ASSEMBLY") }
                }
            }
        }
    }

    if (showPicker) {
        FoodPickerDialog(
            title = "Add ingredient",
            options = vm.pickable(foods),
            onPick = { vm.add(it); showPicker = false },
            onDismiss = { showPicker = false },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            titleContentColor = Neon.Red,
            title = { Text("DELETE ${vm.name.uppercase()}?", style = MaterialTheme.typography.titleLarge) },
            text = { Text("Past log entries keep their recorded values.") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; vm.delete(onDone) }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun ComponentRow(
    item: FoodItem?,
    qtyText: String,
    onQty: (String) -> Unit,
    onRemove: () -> Unit,
) {
    val q = parseNum(qtyText)
    val m = item?.food?.measure ?: Measure.SERVING
    val kcal = item?.macrosFor(q ?: 0.0)?.kcal ?: 0.0
    NeonPanel(accent = Neon.Violet) {
        Row(Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    item?.food?.name ?: "(missing food)",
                    style = MaterialTheme.typography.bodyLarge, color = Neon.Text, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    (if (item != null) basisLabel(m, item.food.safeBase, item.food.servingDesc) + " · " else "") +
                        "${kcal.kcal()} kcal",
                    style = MaterialTheme.typography.bodySmall,
                    color = Neon.TextDim,
                )
            }
            OutlinedTextField(
                value = qtyText,
                onValueChange = onQty,
                suffix = { Text(m.fieldSuffix()) },
                singleLine = true,
                isError = q == null || q <= 0,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.width(112.dp),
            )
            IconButton(onClick = onRemove) { Icon(Icons.Filled.Close, contentDescription = "Remove", tint = Neon.TextDim) }
        }
    }
}

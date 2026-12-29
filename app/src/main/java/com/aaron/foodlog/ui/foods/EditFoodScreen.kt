@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.aaron.foodlog.ui.foods

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aaron.foodlog.AppContainer
import com.aaron.foodlog.appViewModel
import com.aaron.foodlog.data.Food
import com.aaron.foodlog.data.Measure
import com.aaron.foodlog.ui.components.GlowText
import com.aaron.foodlog.ui.components.HudLabel
import com.aaron.foodlog.ui.components.MeasureChips
import com.aaron.foodlog.ui.components.NeonButton
import com.aaron.foodlog.ui.components.NeonOutlinedButton
import com.aaron.foodlog.ui.components.NeonPanel
import com.aaron.foodlog.ui.components.SectionTitle
import com.aaron.foodlog.ui.components.cyberTopBarColors
import com.aaron.foodlog.ui.kcal
import com.aaron.foodlog.ui.parseNum
import com.aaron.foodlog.ui.qty
import com.aaron.foodlog.ui.theme.Neon
import kotlinx.coroutines.launch

class EditFoodViewModel(private val c: AppContainer, private val id: Long, initialName: String?) : ViewModel() {
    var name by mutableStateOf(initialName.orEmpty())
    var serving by mutableStateOf("")
    var measure by mutableStateOf(Measure.SERVING)
    var base by mutableStateOf("1")
    var kcal by mutableStateOf("")
    var protein by mutableStateOf("")
    var carbs by mutableStateOf("")
    var fat by mutableStateOf("")
    var fiber by mutableStateOf("")
    var error by mutableStateOf<String?>(null)
    var usedInAssemblies by mutableStateOf(false)
        private set
    private var existing: Food? = null
    private var busy = false
    val isNew get() = id <= 0

    init {
        if (id > 0) viewModelScope.launch {
            c.repo.getFood(id)?.let { f ->
                existing = f
                name = f.name; serving = f.servingDesc; kcal = f.kcal.qty()
                measure = f.measure; base = f.safeBase.qty()
                protein = f.protein.qty(); carbs = f.carbs.qty(); fat = f.fat.qty(); fiber = f.fiber.qty()
                usedInAssemblies = c.repo.assembliesUsing(f.id).isNotEmpty()
            }
        }
    }

    /** Switching unit resets the basis to that unit's usual default (1 serving, 100 g…). */
    fun changeMeasure(m: Measure) {
        if (m == measure) return
        val prevDefault = measure.defaultBase
        measure = m
        if (parseNum(base) == null || parseNum(base) == prevDefault) base = m.defaultBase.qty()
    }

    /** 4/4/9 estimate from macros, shown as a hint. */
    fun estimate(): Double? {
        val p = parseNum(protein); val cb = parseNum(carbs); val f = parseNum(fat)
        if (p == null && cb == null && f == null) return null
        return 4 * (p ?: 0.0) + 4 * (cb ?: 0.0) + 9 * (f ?: 0.0)
    }

    val unitChanged: Boolean get() = existing != null && existing?.measure != measure

    fun save(onDone: () -> Unit) = viewModelScope.launch {
        if (busy) return@launch
        busy = true
        var ok = false
        try {
            val n = name.trim()
            if (n.isEmpty()) { error = "Name is required."; return@launch }
            val k = parseNum(kcal)
            if (k == null || k < 0) { error = "Calories must be a number."; return@launch }
            val b = if (measure.isServing) 1.0 else parseNum(base)
            if (b == null || b <= 0) { error = "\"Nutrition per\" must be a number above 0."; return@launch }
            val dup = c.repo.findByName(n)
            if (dup != null && dup.id != existing?.id) { error = "\"${dup.name}\" already exists in the library."; return@launch }
            val start = existing ?: Food(name = n)
            c.repo.saveFood(
                start.copy(
                    name = n, servingDesc = serving.trim(), kcal = k,
                    protein = parseNum(protein) ?: 0.0, carbs = parseNum(carbs) ?: 0.0,
                    fat = parseNum(fat) ?: 0.0, fiber = parseNum(fiber) ?: 0.0,
                    unit = measure.key, baseAmount = b,
                )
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
            error = "Used in: ${used.joinToString { it.name }}. Remove it from those assemblies first."
            return@launch
        }
        busy = true
        c.repo.deleteFood(f)
        onDone()
    }
}

@Composable
fun EditFoodScreen(id: Long, initialName: String?, onDone: () -> Unit) {
    val vm = appViewModel { EditFoodViewModel(it, id, initialName) }
    var confirmDelete by remember { mutableStateOf(false) }
    val per = if (vm.measure.isServing) "per serving" else "per ${parseNum(vm.base)?.qty() ?: "?"} ${vm.measure.short}"

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = cyberTopBarColors(),
                title = { GlowText(if (vm.isNew) "NEW FOOD" else "EDIT FOOD", Neon.Cyan, MaterialTheme.typography.titleLarge, glow = 16f) },
                navigationIcon = { IconButton(onClick = onDone) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = { TextButton(onClick = { vm.save(onDone) }) { Text("SAVE", style = MaterialTheme.typography.labelLarge) } },
            )
        },
    ) { pad ->
        Column(
            Modifier
                .padding(pad)
                .consumeWindowInsets(pad)
                .imePadding()
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            OutlinedTextField(
                vm.name, { vm.name = it }, label = { Text("Name") }, singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                textStyle = MaterialTheme.typography.titleMedium,
                modifier = Modifier.fillMaxWidth(),
            )

            NeonPanel(accent = Neon.Magenta) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionTitle("Measured by", color = Neon.Magenta)
                    MeasureChips(vm.measure, vm::changeMeasure)
                    if (vm.measure.isServing) {
                        OutlinedTextField(
                            vm.serving, { vm.serving = it }, label = { Text("1 serving is") },
                            placeholder = { Text("e.g. 1 cup, 1 medium, 2 slices") }, singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        HudLabel("You'll log this food in servings (0.5, 1, 2…)")
                    } else {
                        OutlinedTextField(
                            value = vm.base,
                            onValueChange = { vm.base = it },
                            label = { Text("Nutrition values are per") },
                            suffix = { Text(vm.measure.short) },
                            singleLine = true,
                            isError = parseNum(vm.base)?.let { it <= 0 } ?: true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            vm.serving, { vm.serving = it }, label = { Text("Reference note (optional)") },
                            placeholder = { Text("e.g. 1 cup ≈ 240 ${vm.measure.short}") }, singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        HudLabel("You'll log this food in ${vm.measure.label.lowercase()} — the app scales the nutrition")
                    }
                    if (vm.unitChanged && vm.usedInAssemblies) {
                        Text(
                            "This food is in an assembly. Its amount there will be converted so the recipe stays the same.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Neon.Yellow,
                        )
                    }
                }
            }

            NeonPanel {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionTitle("Nutrition $per")
                    NumberField("Calories", vm.kcal, { vm.kcal = it }, suffix = "kcal",
                        supporting = vm.estimate()?.let { "From macros ≈ ${it.kcal()} kcal" })
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        NumberField("Protein", vm.protein, { vm.protein = it }, Modifier.weight(1f), suffix = "g")
                        NumberField("Carbs", vm.carbs, { vm.carbs = it }, Modifier.weight(1f), suffix = "g")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        NumberField("Fat", vm.fat, { vm.fat = it }, Modifier.weight(1f), suffix = "g")
                        NumberField("Fiber", vm.fiber, { vm.fiber = it }, Modifier.weight(1f), suffix = "g")
                    }
                }
            }

            vm.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            NeonButton(onClick = { vm.save(onDone) }, modifier = Modifier.fillMaxWidth()) { Text("SAVE FOOD") }
            if (!vm.isNew) {
                NeonOutlinedButton(
                    onClick = { confirmDelete = true },
                    accent = Neon.Red,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("DELETE FOOD") }
                HudLabel("Editing a food doesn't change days already logged. Tap a past entry → Refresh from library to update it.")
            }
        }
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
fun NumberField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    suffix: String? = null,
    supporting: String? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        isError = value.isNotBlank() && parseNum(value) == null,
        suffix = if (suffix != null) {
            { Text(suffix) }
        } else null,
        supportingText = if (supporting != null) {
            { Text(supporting) }
        } else null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier,
    )
}

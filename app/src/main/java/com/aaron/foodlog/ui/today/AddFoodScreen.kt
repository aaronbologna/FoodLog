@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalCoroutinesApi::class)

package com.aaron.foodlog.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.aaron.foodlog.AppContainer
import com.aaron.foodlog.appViewModel
import com.aaron.foodlog.data.FoodItem
import com.aaron.foodlog.data.Meal
import com.aaron.foodlog.ui.components.FoodListRow
import com.aaron.foodlog.ui.components.GlowText
import com.aaron.foodlog.ui.components.HudLabel
import com.aaron.foodlog.ui.components.LogFoodDialog
import com.aaron.foodlog.ui.components.MealChips
import com.aaron.foodlog.ui.components.NeonDivider
import com.aaron.foodlog.ui.components.NeonOutlinedButton
import com.aaron.foodlog.ui.components.SectionTitle
import com.aaron.foodlog.ui.components.cyberTopBarColors
import com.aaron.foodlog.ui.label
import com.aaron.foodlog.ui.theme.Neon
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AddFoodViewModel(private val c: AppContainer) : ViewModel() {
    private val started = SharingStarted.WhileSubscribed(5_000)
    val date = c.selectedDate
    val today = c.today
    val foods = c.repo.foods.stateIn(viewModelScope, started, emptyList())
    val frequent = combine(foods, today.flatMapLatest { c.repo.frequentFoodIds(it) }) { fs, ids ->
        val byId = fs.associateBy { it.food.id }
        ids.mapNotNull { byId[it] }
    }.stateIn(viewModelScope, started, emptyList())

    fun log(foodId: Long, quantity: Double, meal: Meal) =
        viewModelScope.launch { c.repo.logFood(date.value, meal, foodId, quantity) }

    suspend fun defaultQuantity(item: FoodItem): Double =
        c.repo.lastQuantity(item.food) ?: item.food.safeBase
}

@Composable
fun AddFoodScreen(
    initialMeal: Meal,
    onBack: () -> Unit,
    onCreateFood: (String) -> Unit,
    onCreateAssembly: () -> Unit,
) {
    val vm = appViewModel { AddFoodViewModel(it) }
    val date by vm.date.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    val foods by vm.foods.collectAsStateWithLifecycle()
    val frequent by vm.frequent.collectAsStateWithLifecycle()

    var meal by rememberSaveable { mutableStateOf(initialMeal) }
    var query by rememberSaveable { mutableStateOf("") }
    var selected by remember { mutableStateOf<Pair<FoodItem, Double>?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun pick(f: FoodItem) {
        scope.launch { selected = f to vm.defaultQuantity(f) }
    }

    val q = query.trim()
    val filtered = remember(foods, q) {
        if (q.isEmpty()) foods
        else foods.filter { it.food.name.contains(q, ignoreCase = true) }
            .sortedBy { if (it.food.name.startsWith(q, ignoreCase = true)) 0 else 1 }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = cyberTopBarColors(),
                title = {
                    Column {
                        GlowText("LOG FOOD", Neon.Cyan, MaterialTheme.typography.titleLarge, glow = 16f)
                        HudLabel(date.label(today))
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
                actions = { TextButton(onClick = onBack) { Text("DONE", style = MaterialTheme.typography.labelLarge) } },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { pad ->
        Column(
            Modifier
                .padding(pad)
                .consumeWindowInsets(pad)
                .imePadding()
                .fillMaxSize()
        ) {
            MealChips(meal, { meal = it }, Modifier.padding(horizontal = 16.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search foods & assemblies") },
                leadingIcon = { Icon(Icons.Filled.Search, null, tint = Neon.Cyan) },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Clear, "Clear") }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )
            LazyColumn(Modifier.weight(1f)) {
                if (q.isEmpty() && frequent.isNotEmpty()) {
                    item { SectionTitle("Frequent", Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp), Neon.Magenta) }
                    items(frequent, key = { "f-${it.food.id}" }) { f -> FoodListRow(f) { pick(f) } }
                    item { SectionTitle("All foods", Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp)) }
                }
                items(filtered, key = { it.food.id }) { f ->
                    FoodListRow(f) { pick(f) }
                    NeonDivider(Modifier.padding(horizontal = 16.dp))
                }
                item {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (foods.isEmpty()) {
                            Text(
                                "Library empty. Import a CSV from the Foods tab, or create one here.",
                                color = Neon.TextDim,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NeonOutlinedButton(onClick = { onCreateFood(q) }) {
                                Text(if (q.isEmpty()) "NEW FOOD" else "CREATE \"$q\"")
                            }
                            NeonOutlinedButton(onClick = onCreateAssembly, accent = Neon.Magenta) { Text("NEW ASSEMBLY") }
                        }
                    }
                }
            }
        }
    }

    selected?.let { (f, qty) ->
        LogFoodDialog(
            title = f.food.name, measure = f.food.measure, baseAmount = f.food.safeBase,
            servingDesc = f.food.servingDesc, perBase = f.perBase,
            initialQuantity = qty, initialMeal = meal, confirmLabel = "Add",
            onConfirm = { amount, m ->
                vm.log(f.food.id, amount, m)
                meal = m
                selected = null
                scope.launch {
                    snackbar.currentSnackbarData?.dismiss()
                    snackbar.showSnackbar("Added ${f.food.name} → ${m.label}", duration = SnackbarDuration.Short)
                }
            },
            onDismiss = { selected = null },
        )
    }
}

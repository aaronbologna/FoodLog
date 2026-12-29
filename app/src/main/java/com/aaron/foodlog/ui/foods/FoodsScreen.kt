@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.aaron.foodlog.ui.foods

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Search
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
import com.aaron.foodlog.ui.components.CyberChip
import com.aaron.foodlog.ui.components.FoodListRow
import com.aaron.foodlog.ui.components.GlowText
import com.aaron.foodlog.ui.components.NeonDivider
import com.aaron.foodlog.ui.components.NeonOutlinedButton
import com.aaron.foodlog.ui.components.cyberTopBarColors
import com.aaron.foodlog.ui.theme.Neon
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Import/export, shared by the Foods and Settings screens. */
class DataViewModel(private val c: AppContainer) : ViewModel() {
    private val _message = MutableStateFlow<Pair<String, String>?>(null)
    val message = _message.asStateFlow()
    fun clearMessage() { _message.value = null }

    fun importFoods(uri: Uri) = viewModelScope.launch {
        val r = runCatching { c.data.importFoods(uri) }
        _message.value = "Import" to (r.getOrNull()?.message() ?: "Import failed: ${r.exceptionOrNull()?.message}")
    }

    fun exportFoods(uri: Uri) = viewModelScope.launch {
        val r = runCatching { c.data.write(uri, c.repo.exportFoodsCsv()) }
        _message.value = "Export" to (if (r.isSuccess) "Food library exported." else "Export failed: ${r.exceptionOrNull()?.message}")
    }

    fun exportLog(uri: Uri) = viewModelScope.launch {
        val r = runCatching { c.data.write(uri, c.repo.exportLogCsv()) }
        _message.value = "Export" to (if (r.isSuccess) "Log exported." else "Export failed: ${r.exceptionOrNull()?.message}")
    }

    fun todayStamp(): String = LocalDate.now().toString()
}

class FoodsViewModel(c: AppContainer) : ViewModel() {
    val foods = c.repo.foods.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

private enum class FoodFilter(val label: String) { ALL("All"), FOODS("Foods"), ASSEMBLIES("Assemblies") }

@Composable
fun FoodsScreen(
    onEditFood: (Long) -> Unit,
    onEditAssembly: (Long) -> Unit,
    onNewFood: () -> Unit,
    onNewAssembly: () -> Unit,
) {
    val vm = appViewModel { FoodsViewModel(it) }
    val data = appViewModel { DataViewModel(it) }
    val foods by vm.foods.collectAsStateWithLifecycle()
    val message by data.message.collectAsStateWithLifecycle()

    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(FoodFilter.ALL) }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) data.importFoods(uri)
    }

    val q = query.trim()
    val shown = remember(foods, q, filter) {
        foods.filter {
            val typeOk = when (filter) {
                FoodFilter.ALL -> true
                FoodFilter.FOODS -> !it.food.isAssembly
                FoodFilter.ASSEMBLIES -> it.food.isAssembly
            }
            typeOk && (q.isEmpty() || it.food.name.contains(q, ignoreCase = true))
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                colors = cyberTopBarColors(),
                title = { GlowText("FOOD LIBRARY", Neon.Cyan, MaterialTheme.typography.titleLarge, glow = 16f) },
                actions = {
                    IconButton(onClick = { importer.launch(arrayOf("*/*")) }) {
                        Icon(Icons.Filled.FileUpload, contentDescription = "Import CSV")
                    }
                },
            )
        },
    ) { pad ->
        Column(
            Modifier
                .padding(pad)
                .consumeWindowInsets(pad)
                .imePadding()
                .fillMaxSize()
        ) {
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                NeonOutlinedButton(onClick = onNewFood, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Add, null); Spacer(Modifier.width(4.dp)); Text("FOOD")
                }
                NeonOutlinedButton(onClick = onNewAssembly, accent = Neon.Magenta, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Layers, null); Spacer(Modifier.width(4.dp)); Text("ASSEMBLY")
                }
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search") },
                leadingIcon = { Icon(Icons.Filled.Search, null, tint = Neon.Cyan) },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Clear, "Clear") }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            )
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FoodFilter.entries.forEach { f ->
                    CyberChip(selected = filter == f, onClick = { filter = f }, label = f.label)
                }
            }
            LazyColumn(Modifier.weight(1f)) {
                items(shown, key = { it.food.id }) { item ->
                    FoodListRow(item) {
                        if (item.food.isAssembly) onEditAssembly(item.food.id) else onEditFood(item.food.id)
                    }
                    NeonDivider(Modifier.padding(horizontal = 16.dp))
                }
                if (shown.isEmpty()) {
                    item {
                        Text(
                            if (foods.isEmpty()) "No foods yet. Tap the upload icon to import a CSV, or add foods by hand."
                            else "No matches.",
                            modifier = Modifier.padding(16.dp),
                            color = Neon.TextDim,
                        )
                    }
                }
            }
        }
    }

    message?.let { (title, body) ->
        AlertDialog(
            onDismissRequest = data::clearMessage,
            titleContentColor = Neon.Cyan,
            title = { Text(title.uppercase(), style = MaterialTheme.typography.titleLarge) },
            text = { Text(body) },
            confirmButton = { TextButton(onClick = data::clearMessage) { Text("OK") } },
        )
    }
}

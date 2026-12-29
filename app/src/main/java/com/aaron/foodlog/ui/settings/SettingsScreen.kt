@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.aaron.foodlog.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aaron.foodlog.AppContainer
import com.aaron.foodlog.appViewModel
import com.aaron.foodlog.ui.components.GlowText
import com.aaron.foodlog.ui.components.HudLabel
import com.aaron.foodlog.ui.components.NeonButton
import com.aaron.foodlog.ui.components.NeonOutlinedButton
import com.aaron.foodlog.ui.components.NeonPanel
import com.aaron.foodlog.ui.components.SectionTitle
import com.aaron.foodlog.ui.components.cyberTopBarColors
import com.aaron.foodlog.ui.foods.DataViewModel
import com.aaron.foodlog.ui.theme.Neon
import com.aaron.foodlog.ui.parseNum
import com.aaron.foodlog.ui.qty

class SettingsViewModel(private val c: AppContainer) : ViewModel() {
    val baseline = c.prefs.baseline
    fun setBaseline(v: Double) = c.prefs.setBaseline(v)
}

@Composable
fun SettingsScreen() {
    val vm = appViewModel { SettingsViewModel(it) }
    val data = appViewModel { DataViewModel(it) }
    val baseline by vm.baseline.collectAsStateWithLifecycle()
    val message by data.message.collectAsStateWithLifecycle()
    var baselineText by remember(baseline) { mutableStateOf(if (baseline > 0) baseline.qty() else "") }

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) data.importFoods(uri)
    }
    val foodExporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) data.exportFoods(uri)
    }
    val logExporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) data.exportLog(uri)
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                colors = cyberTopBarColors(),
                title = { GlowText("SETTINGS", Neon.Cyan, MaterialTheme.typography.titleLarge, glow = 16f) },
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
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            NeonPanel(accent = Neon.Yellow) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionTitle("Baseline burn", color = Neon.Yellow)
                    Text(
                        "Added to every day's calories burned. Set this to your resting burn (BMR/TDEE) if you only log exercise. " +
                            "Leave it at 0 if you log your watch's total daily burn instead.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Neon.TextDim,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = baselineText,
                            onValueChange = { baselineText = it },
                            label = { Text("Per day") },
                            suffix = { Text("kcal") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                        NeonButton(
                            onClick = { vm.setBaseline(parseNum(baselineText)?.coerceAtLeast(0.0) ?: 0.0) },
                            accent = Neon.Yellow,
                            enabled = baselineText.isBlank() || parseNum(baselineText) != null,
                        ) { Text("SAVE") }
                    }
                }
            }

            NeonPanel {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionTitle("Data link")
                    NeonButton(onClick = { importer.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth()) {
                        Text("IMPORT FOODS · CSV")
                    }
                    NeonOutlinedButton(
                        onClick = { foodExporter.launch("foods-${data.todayStamp()}.csv") },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("EXPORT FOOD LIBRARY") }
                    NeonOutlinedButton(
                        onClick = { logExporter.launch("food-log-${data.todayStamp()}.csv") },
                        accent = Neon.Magenta,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("EXPORT FULL LOG") }
                }
            }

            NeonPanel(accent = Neon.Violet) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionTitle("CSV format", color = Neon.Violet)
                    Text(
                        "Header row required. Required: name, calories. Optional: serving, measure, per, protein, carbs, fat, fiber. " +
                            "measure = serving / g / ml / oz; per = the amount the nutrition values describe (e.g. 100 for per 100 g). " +
                            "A serving like \"100 g\" with no measure column makes a new food gram-based automatically. " +
                            "Re-importing an existing name updates that food.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Neon.TextDim,
                    )
                    Text(
                        "name,serving,measure,per,calories,protein,carbs,fat,fiber\n" +
                            "Banana,1 medium,serving,1,105,1.3,27,0.4,3.1\n" +
                            "Rolled oats,,g,100,379,13,68,6.5,10",
                        style = MaterialTheme.typography.bodySmall,
                        color = Neon.Cyan,
                    )
                    HudLabel("Pounds use 3,500 kcal = 1 lb")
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

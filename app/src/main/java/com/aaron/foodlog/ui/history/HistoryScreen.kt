@file:OptIn(ExperimentalMaterial3Api::class)

package com.aaron.foodlog.ui.history

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.aaron.foodlog.AppContainer
import com.aaron.foodlog.appViewModel
import com.aaron.foodlog.data.DaySummary
import com.aaron.foodlog.data.PeriodSetting
import com.aaron.foodlog.data.fillDays
import com.aaron.foodlog.ui.components.CalorieChart
import com.aaron.foodlog.ui.components.CyberChip
import com.aaron.foodlog.ui.components.GlowText
import com.aaron.foodlog.ui.components.HudLabel
import com.aaron.foodlog.ui.components.NeonPanel
import com.aaron.foodlog.ui.components.SectionTitle
import com.aaron.foodlog.ui.components.cyberTopBarColors
import com.aaron.foodlog.ui.components.ChartLegend
import com.aaron.foodlog.ui.components.ChartMode
import com.aaron.foodlog.ui.components.PeriodCard
import com.aaron.foodlog.ui.kcal
import com.aaron.foodlog.ui.label
import com.aaron.foodlog.ui.theme.Neon
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

class HistoryViewModel(private val c: AppContainer) : ViewModel() {
    val summaries = c.repo.daySummaries.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val period = c.prefs.period
    val today = c.today
    val baseline = c.prefs.baseline
    fun setPeriod(p: PeriodSetting) = c.prefs.setPeriod(p)
}

private val chartLabelFmt = DateTimeFormatter.ofPattern("M/d", Locale.US)

@Composable
fun HistoryScreen(onOpenDay: (LocalDate) -> Unit) {
    val vm = appViewModel { HistoryViewModel(it) }
    val summaries by vm.summaries.collectAsStateWithLifecycle()
    val period by vm.period.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    val baseline by vm.baseline.collectAsStateWithLifecycle()
    var mode by rememberSaveable { mutableStateOf(ChartMode.NET) }

    val allDays = remember(summaries, today, baseline) {
        val weekAgo = today.minusDays(6)
        val firstLogged = summaries.firstOrNull()?.date
        val first = if (firstLogged != null && firstLogged.isBefore(weekAgo)) firstLogged else weekAgo
        fillDays(summaries, first, today, baseline)
    }
    val listDays = remember(summaries) { summaries.filter { it.tracked || it.exercise > 0 }.reversed() }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                colors = cyberTopBarColors(),
                title = { GlowText("HISTORY", Neon.Cyan, MaterialTheme.typography.titleLarge, glow = 16f) },
            )
        },
    ) { pad ->
        LazyColumn(
            modifier = Modifier.padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "period") { PeriodCard(summaries, period, today, vm::setPeriod) }
            item(key = "chart") {
                NeonPanel {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionTitle("Full trace")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CyberChip(mode == ChartMode.NET, { mode = ChartMode.NET }, "Net")
                            CyberChip(mode == ChartMode.INTAKE, { mode = ChartMode.INTAKE }, "Eaten vs burned")
                        }
                        ScrollableChart(allDays, mode)
                        ChartLegend(mode)
                    }
                }
            }
            item(key = "days-label") { SectionTitle("Day log", color = Neon.Magenta) }
            if (listDays.isEmpty()) {
                item { Text("Nothing logged yet.", color = Neon.TextDim) }
            }
            items(listDays, key = { it.date.toEpochDay() }) { d -> DayRow(d, today) { onOpenDay(d.date) } }
        }
    }
}

@Composable
private fun ScrollableChart(days: List<DaySummary>, mode: ChartMode) {
    val scroll = rememberScrollState()
    LaunchedEffect(scroll.maxValue) { scroll.scrollTo(scroll.maxValue) }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val slot = 40.dp
        val width = maxOf(maxWidth, slot * days.size)
        Row(Modifier.horizontalScroll(scroll)) {
            CalorieChart(
                days = days,
                mode = mode,
                modifier = Modifier.width(width).height(220.dp),
                highlight = LocalDate.now(),
                labelFor = { it.format(chartLabelFmt) },
            )
        }
    }
}

@Composable
private fun DayRow(d: DaySummary, today: LocalDate, onClick: () -> Unit) {
    val deficit = d.net < 0
    val color = if (!d.tracked) Neon.TextDim else if (deficit) Neon.Green else Neon.Orange
    NeonPanel(accent = color, onClick = onClick) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(d.date.label(today).uppercase(), style = MaterialTheme.typography.titleSmall, color = Neon.Text)
                Text(
                    "IN ${d.intake.kcal.kcal()} · OUT ${d.burned.kcal()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Neon.TextDim,
                )
            }
            if (d.tracked) {
                Column(horizontalAlignment = Alignment.End) {
                    GlowText(
                        (if (deficit) "−" else "+") + abs(d.net).kcal(),
                        color, MaterialTheme.typography.titleLarge, glow = 14f,
                    )
                    HudLabel(if (deficit) "deficit" else "surplus", color = color)
                }
            } else {
                HudLabel("no food logged")
            }
        }
    }
}

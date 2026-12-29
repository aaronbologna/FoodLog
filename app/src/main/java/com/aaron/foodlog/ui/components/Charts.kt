@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.aaron.foodlog.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aaron.foodlog.data.DaySummary
import com.aaron.foodlog.data.PeriodPreset
import com.aaron.foodlog.data.PeriodSetting
import com.aaron.foodlog.data.computePeriod
import com.aaron.foodlog.ui.kcal
import com.aaron.foodlog.ui.oneDec
import com.aaron.foodlog.ui.shortFmt
import com.aaron.foodlog.ui.theme.Neon
import com.aaron.foodlog.ui.theme.TechMono
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

enum class ChartMode { INTAKE, NET }

/**
 * Neon bar chart, one slot per day.
 * INTAKE: cyan bars = eaten, yellow line = burned.
 * NET: green bars below zero = deficit, orange bars above zero = surplus (tracked days only).
 */
@Composable
fun CalorieChart(
    days: List<DaySummary>,
    mode: ChartMode,
    modifier: Modifier = Modifier,
    showValues: Boolean = true,
    highlight: LocalDate? = null,
    labelFor: (LocalDate) -> String,
) {
    val tm = rememberTextMeasurer()
    val labelStyle = TextStyle(fontFamily = TechMono, fontSize = 10.sp, color = Neon.TextDim)
    val hiLabelStyle = labelStyle.copy(color = Neon.Cyan)
    val valueStyle = TextStyle(fontFamily = TechMono, fontSize = 10.sp, color = Neon.Text)
    val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 8f))

    Canvas(modifier) {
        if (days.isEmpty()) return@Canvas
        val labelH = 18.dp.toPx()
        val valueH = 14.dp.toPx()
        val slot = size.width / days.size
        val barW = slot * 0.56f

        days.forEachIndexed { i, d ->
            val l = tm.measure(AnnotatedString(labelFor(d.date)), if (d.date == highlight) hiLabelStyle else labelStyle)
            drawText(l, topLeft = Offset(i * slot + (slot - l.size.width) / 2f, size.height - l.size.height))
        }

        fun value(text: String, cx: Float, y: Float) {
            val l = tm.measure(AnnotatedString(text), valueStyle)
            drawText(l, topLeft = Offset(cx - l.size.width / 2f, y))
        }

        fun glowBar(color: Color, left: Float, top: Float, h: Float, fromTop: Boolean) {
            // soft halo
            drawRect(color.copy(alpha = 0.18f), Offset(left - 3f, top - 3f), Size(barW + 6f, h + 6f))
            val brush = if (fromTop) Brush.verticalGradient(listOf(color, color.copy(alpha = 0.25f)), startY = top, endY = top + h)
            else Brush.verticalGradient(listOf(color.copy(alpha = 0.25f), color), startY = top, endY = top + h)
            drawRect(brush, Offset(left, top), Size(barW, h))
            // bright cap at the far end
            val capY = if (fromTop) top else top + h - 2f
            drawRect(color, Offset(left, capY), Size(barW, 2f))
        }

        when (mode) {
            ChartMode.INTAKE -> {
                fun showBurn(d: DaySummary) = d.burned > 0 && (d.tracked || d.exercise > 0)
                val chartH = size.height - labelH - valueH
                val baseY = valueH + chartH
                val maxV = days.maxOf { max(it.intake.kcal, if (showBurn(it)) it.burned else 0.0) }.coerceAtLeast(100.0)
                for (k in 1..3) {
                    val y = baseY - chartH * k / 4f
                    drawLine(Neon.Line, Offset(0f, y), Offset(size.width, y), 1f, pathEffect = dash)
                }
                drawLine(Neon.Cyan.copy(alpha = 0.5f), Offset(0f, baseY), Offset(size.width, baseY), 1.dp.toPx())
                days.forEachIndexed { i, d ->
                    val cx = i * slot + slot / 2f
                    val h = (d.intake.kcal / maxV * chartH).toFloat()
                    if (h > 0f) glowBar(Neon.Cyan, cx - barW / 2f, baseY - h, h, fromTop = true)
                    if (showBurn(d)) {
                        val y = (baseY - d.burned / maxV * chartH).toFloat()
                        drawLine(Neon.Yellow.copy(alpha = 0.3f), Offset(cx - slot * 0.46f, y), Offset(cx + slot * 0.46f, y), 7.dp.toPx())
                        drawLine(Neon.Yellow, Offset(cx - slot * 0.46f, y), Offset(cx + slot * 0.46f, y), 2.dp.toPx())
                    }
                    if (showValues && d.intake.kcal > 0) {
                        value(String.format(Locale.US, "%.0f", d.intake.kcal), cx, baseY - h - valueH)
                    }
                }
            }

            ChartMode.NET -> {
                val chartH = size.height - labelH - 2 * valueH
                val mid = valueH + chartH / 2f
                val maxAbs = days.filter { it.tracked }.maxOfOrNull { abs(it.net) }?.coerceAtLeast(100.0) ?: 100.0
                drawLine(Neon.Line, Offset(0f, valueH), Offset(size.width, valueH), 1f, pathEffect = dash)
                drawLine(Neon.Line, Offset(0f, valueH + chartH), Offset(size.width, valueH + chartH), 1f, pathEffect = dash)
                drawLine(Neon.Cyan.copy(alpha = 0.5f), Offset(0f, mid), Offset(size.width, mid), 1.dp.toPx())
                days.forEachIndexed { i, d ->
                    if (!d.tracked) return@forEachIndexed
                    val cx = i * slot + slot / 2f
                    val h = (abs(d.net) / maxAbs * chartH / 2f).toFloat().coerceAtLeast(2f)
                    val deficit = d.net < 0
                    if (deficit) glowBar(Neon.Green, cx - barW / 2f, mid, h, fromTop = false)
                    else glowBar(Neon.Orange, cx - barW / 2f, mid - h, h, fromTop = true)
                    if (showValues) {
                        val y = if (deficit) mid + h + 1f else mid - h - valueH
                        value(String.format(Locale.US, "%.0f", d.net), cx, y)
                    }
                }
            }
        }
    }
}

@Composable
fun ChartLegend(mode: ChartMode) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        when (mode) {
            ChartMode.INTAKE -> {
                LegendItem(Neon.Cyan, "Eaten", bar = true)
                LegendItem(Neon.Yellow, "Burned", bar = false)
            }
            ChartMode.NET -> {
                LegendItem(Neon.Green, "Deficit", bar = true)
                LegendItem(Neon.Orange, "Surplus", bar = true)
            }
        }
    }
}

@Composable
private fun LegendItem(color: Color, text: String, bar: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(width = 12.dp, height = if (bar) 10.dp else 3.dp).background(color))
        Spacer(Modifier.width(6.dp))
        HudLabel(text, color = color)
    }
}

/** Running deficit/surplus total for a selectable period, in kcal and lb. */
@Composable
fun PeriodCard(
    days: List<DaySummary>,
    setting: PeriodSetting,
    today: LocalDate,
    onChange: (PeriodSetting) -> Unit,
    modifier: Modifier = Modifier,
) {
    val result = remember(days, setting, today) { computePeriod(days, setting, today) }
    var showRange by remember { mutableStateOf(false) }
    val deficit = result.net < 0
    val color = if (result.trackedDays == 0) Neon.TextDim else if (deficit) Neon.Green else Neon.Orange

    NeonPanel(modifier, accent = color) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionTitle("Net balance", color = color)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PeriodPreset.entries.forEach { p ->
                    CyberChip(
                        selected = setting.preset == p,
                        onClick = { if (p == PeriodPreset.CUSTOM) showRange = true else onChange(setting.copy(preset = p)) },
                        label = p.label,
                    )
                }
            }
            val rangeText = if (result.start.isAfter(result.end)) "No completed days yet"
            else "${result.start.format(shortFmt)} – ${result.end.format(shortFmt)} · ${result.trackedDays} tracked day" +
                (if (result.trackedDays == 1) "" else "s")
            HudLabel(rangeText)

            if (result.trackedDays == 0) {
                Text("Nothing logged in this period", style = MaterialTheme.typography.bodyLarge, color = Neon.TextDim)
            } else {
                HudLabel(if (deficit) "▼ Deficit" else "▲ Surplus", color = color)
                Row(verticalAlignment = Alignment.Bottom) {
                    GlowText("${abs(result.net).kcal()}", color, MaterialTheme.typography.headlineLarge)
                    Spacer(Modifier.width(6.dp))
                    HudLabel("kcal", Modifier.padding(bottom = 6.dp), color = color)
                    Spacer(Modifier.weight(1f))
                    GlowText("${abs(result.lbs).oneDec()}", Neon.Magenta, MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.width(6.dp))
                    HudLabel("lb", Modifier.padding(bottom = 5.dp), color = Neon.Magenta)
                }
                HudLabel("avg ${abs(result.net / result.trackedDays).kcal()} kcal/day")
            }
            if (setting.preset != PeriodPreset.CUSTOM) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = setting.includeToday,
                        onCheckedChange = { onChange(setting.copy(includeToday = it)) },
                        colors = CheckboxDefaults.colors(checkedColor = Neon.Cyan, uncheckedColor = Neon.TextDim, checkmarkColor = Neon.Bg),
                    )
                    Text("Include today (in progress)", style = MaterialTheme.typography.bodyMedium, color = Neon.TextDim)
                }
            }
        }
    }

    if (showRange) {
        val (s, e) = if (setting.preset == PeriodPreset.CUSTOM) setting.customStart to setting.customEnd
        else result.start to result.end
        DateRangeDialog(
            start = s, end = e,
            onPick = { start, end ->
                onChange(setting.copy(preset = PeriodPreset.CUSTOM, customStart = start, customEnd = end))
                showRange = false
            },
            onDismiss = { showRange = false },
        )
    }
}

/** 7-day chart panel on the Today screen. */
@Composable
fun SevenDayCard(days: List<DaySummary>, today: LocalDate, onViewAll: () -> Unit) {
    NeonPanel {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionTitle("7-day trace", Modifier.weight(1f))
                TextButton(onClick = onViewAll) { Text("ALL HISTORY ›", style = MaterialTheme.typography.labelMedium) }
            }
            CalorieChart(
                days = days,
                mode = ChartMode.INTAKE,
                highlight = today,
                modifier = Modifier.fillMaxWidth().height(180.dp),
                labelFor = { it.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, Locale.US).uppercase() },
            )
            ChartLegend(ChartMode.INTAKE)
        }
    }
}

package com.aaron.foodlog.ui

import com.aaron.foodlog.data.Macros
import com.aaron.foodlog.data.Measure
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

fun Double.kcal(): String = String.format(Locale.US, "%,.0f", this)
fun Double.grams(): String = String.format(Locale.US, "%.0f", this)
fun Double.oneDec(): String = String.format(Locale.US, "%.1f", this)

/** 1.0 -> "1", 1.25 -> "1.25", 0.333333 -> "0.33" */
fun Double.qty(): String =
    BigDecimal.valueOf(this).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()

fun parseNum(s: String): Double? = s.trim().replace(",", "").toDoubleOrNull()

fun Macros.macroLine(): String =
    "P ${protein.grams()}g · C ${carbs.grams()}g · F ${fat.grams()}g · Fiber ${fiber.grams()}g"

private val dayFmt = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US)
private val dayYearFmt = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.US)
val shortFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.US)

fun LocalDate.label(today: LocalDate): String = when (this) {
    today -> "Today"
    today.minusDays(1) -> "Yesterday"
    else -> if (year == today.year) format(dayFmt) else format(dayYearFmt)
}

fun LocalDate.fullLabel(today: LocalDate): String =
    if (year == today.year) format(dayFmt) else format(dayYearFmt)

/** Material date pickers work in UTC-midnight milliseconds. */
fun LocalDate.toUtcMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
fun Long.utcMillisToDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

/** "250 g", "1.5 × 1 cup", "2 servings". */
fun formatAmount(quantity: Double, measure: Measure, servingDesc: String): String =
    if (measure.isServing) {
        if (servingDesc.isBlank()) "${quantity.qty()} serving" + (if (quantity == 1.0) "" else "s")
        else "${quantity.qty()} × $servingDesc"
    } else {
        "${quantity.qty()} ${measure.short}"
    }

/** What the nutrition numbers refer to: "1 cup", "per 100 g". */
fun basisLabel(measure: Measure, base: Double, servingDesc: String): String =
    if (measure.isServing) servingDesc.ifBlank { "1 serving" } else "per ${base.qty()} ${measure.short}"

/** Short unit suffix for an input field: "g", "ml", "oz", "srv". */
fun Measure.fieldSuffix(): String = if (isServing) "srv" else short

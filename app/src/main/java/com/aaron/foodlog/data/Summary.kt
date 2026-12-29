package com.aaron.foodlog.data

import java.time.LocalDate

const val KCAL_PER_LB = 3500.0

data class DaySummary(
    val date: LocalDate,
    val intake: Macros,
    val entries: Int,
    val exercise: Double,
    val baseline: Double,
) {
    val burned: Double get() = baseline + exercise

    /** Positive = surplus, negative = deficit. */
    val net: Double get() = intake.kcal - burned

    /** A day counts toward deficit totals only once at least one food is logged. */
    val tracked: Boolean get() = entries > 0

    companion object {
        fun empty(date: LocalDate, baseline: Double) = DaySummary(date, Macros(), 0, 0.0, baseline)
    }
}

data class PeriodResult(
    val start: LocalDate,
    val end: LocalDate,
    val net: Double,
    val trackedDays: Int,
) {
    val lbs: Double get() = net / KCAL_PER_LB
}

fun PeriodSetting.range(today: LocalDate, firstDate: LocalDate?): Pair<LocalDate, LocalDate> {
    val end = if (includeToday) today else today.minusDays(1)
    return when (preset) {
        PeriodPreset.LAST_7 -> end.minusDays(6) to end
        PeriodPreset.LAST_30 -> end.minusDays(29) to end
        PeriodPreset.LAST_90 -> end.minusDays(89) to end
        PeriodPreset.THIS_MONTH -> today.withDayOfMonth(1) to end
        PeriodPreset.ALL -> (firstDate ?: end) to end
        PeriodPreset.CUSTOM -> (customStart ?: end.minusDays(6)) to (customEnd ?: customStart ?: end)
    }
}

fun computePeriod(days: List<DaySummary>, setting: PeriodSetting, today: LocalDate): PeriodResult {
    val first = days.firstOrNull { it.tracked }?.date
    val (s, e) = setting.range(today, first)
    val inRange = days.filter { it.tracked && !it.date.isBefore(s) && !it.date.isAfter(e) }
    return PeriodResult(s, e, inRange.sumOf { it.net }, inRange.size)
}

/** Every date from start..end, filling gaps with empty days. */
fun fillDays(days: List<DaySummary>, start: LocalDate, end: LocalDate, baseline: Double): List<DaySummary> {
    if (start.isAfter(end)) return emptyList()
    val byDate = days.associateBy { it.date }
    val out = ArrayList<DaySummary>()
    var d = start
    while (!d.isAfter(end)) {
        out += byDate[d] ?: DaySummary.empty(d, baseline)
        d = d.plusDays(1)
    }
    return out
}

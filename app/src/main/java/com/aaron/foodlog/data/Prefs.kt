package com.aaron.foodlog.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate

enum class PeriodPreset(val label: String) {
    LAST_7("7 days"),
    LAST_30("30 days"),
    LAST_90("90 days"),
    THIS_MONTH("This month"),
    ALL("All time"),
    CUSTOM("Custom"),
}

data class PeriodSetting(
    val preset: PeriodPreset = PeriodPreset.LAST_7,
    val customStart: LocalDate? = null,
    val customEnd: LocalDate? = null,
    /** Today is usually only partly logged, so presets end yesterday unless this is on. */
    val includeToday: Boolean = false,
)

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("foodlog_prefs", Context.MODE_PRIVATE)

    private val _baseline = MutableStateFlow(sp.getFloat(K_BASELINE, 0f).toDouble())

    /** Resting/baseline calories added to every day's burn (0 if you log a watch's total burn). */
    val baseline: StateFlow<Double> = _baseline.asStateFlow()

    fun setBaseline(v: Double) {
        sp.edit().putFloat(K_BASELINE, v.toFloat()).apply()
        _baseline.value = v
    }

    private val _period = MutableStateFlow(readPeriod())
    val period: StateFlow<PeriodSetting> = _period.asStateFlow()

    fun setPeriod(p: PeriodSetting) {
        sp.edit()
            .putString(K_PRESET, p.preset.name)
            .putLong(K_START, p.customStart?.toEpochDay() ?: NONE)
            .putLong(K_END, p.customEnd?.toEpochDay() ?: NONE)
            .putBoolean(K_TODAY, p.includeToday)
            .apply()
        _period.value = p
    }

    private fun readPeriod(): PeriodSetting {
        val preset = runCatching { PeriodPreset.valueOf(sp.getString(K_PRESET, null) ?: "") }
            .getOrDefault(PeriodPreset.LAST_7)
        val s = sp.getLong(K_START, NONE).takeIf { it != NONE }?.let(LocalDate::ofEpochDay)
        val e = sp.getLong(K_END, NONE).takeIf { it != NONE }?.let(LocalDate::ofEpochDay)
        return PeriodSetting(preset, s, e, sp.getBoolean(K_TODAY, false))
    }

    private companion object {
        const val K_BASELINE = "baseline_burn"
        const val K_PRESET = "period_preset"
        const val K_START = "period_start"
        const val K_END = "period_end"
        const val K_TODAY = "period_include_today"
        const val NONE = Long.MIN_VALUE
    }
}

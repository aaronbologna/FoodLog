package com.aaron.foodlog.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aaron.foodlog.AppContainer
import com.aaron.foodlog.data.BurnEntry
import com.aaron.foodlog.data.DaySummary
import com.aaron.foodlog.data.FoodItem
import com.aaron.foodlog.data.LogEntry
import com.aaron.foodlog.data.Meal
import com.aaron.foodlog.data.PeriodSetting
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class TodayViewModel(private val c: AppContainer) : ViewModel() {
    private val repo = c.repo
    private val started = SharingStarted.WhileSubscribed(5_000)

    val date: StateFlow<LocalDate> = c.selectedDate
    val today: StateFlow<LocalDate> = c.today
    val baseline: StateFlow<Double> = c.prefs.baseline
    val period: StateFlow<PeriodSetting> = c.prefs.period

    val entries: StateFlow<List<LogEntry>> =
        date.flatMapLatest { repo.entriesFor(it) }.stateIn(viewModelScope, started, emptyList())

    val burns: StateFlow<List<BurnEntry>> =
        date.flatMapLatest { repo.burnsFor(it) }.stateIn(viewModelScope, started, emptyList())

    val summaries: StateFlow<List<DaySummary>> =
        repo.daySummaries.stateIn(viewModelScope, started, emptyList())

    private val foods = repo.foods.stateIn(viewModelScope, started, emptyList())

    /** Most-logged foods over the last 30 days, for one-tap entry. */
    val quickFoods: StateFlow<List<FoodItem>> =
        combine(foods, today.flatMapLatest { repo.frequentFoodIds(it) }) { fs, ids ->
            val byId = fs.associateBy { it.food.id }
            ids.mapNotNull { byId[it] }
        }.stateIn(viewModelScope, started, emptyList())

    fun setDate(d: LocalDate) { c.selectedDate.value = d }
    fun shiftDate(days: Long) { c.selectedDate.value = c.selectedDate.value.plusDays(days) }

    fun logFood(foodId: Long, quantity: Double, meal: Meal) =
        viewModelScope.launch { repo.logFood(date.value, meal, foodId, quantity) }

    /** Last amount logged for this food (in its unit), else its base amount. */
    suspend fun defaultQuantity(item: FoodItem): Double =
        repo.lastQuantity(item.food) ?: item.food.safeBase

    fun updateEntry(e: LogEntry) = viewModelScope.launch { repo.updateEntry(e) }
    fun deleteEntry(e: LogEntry) = viewModelScope.launch { repo.deleteEntry(e) }
    fun resync(e: LogEntry) = viewModelScope.launch { repo.resyncEntry(e) }

    fun newBurn() = BurnEntry(date = date.value.toEpochDay(), label = "", kcal = 0.0)
    fun saveBurn(b: BurnEntry) = viewModelScope.launch { repo.saveBurn(b) }
    fun deleteBurn(b: BurnEntry) = viewModelScope.launch { repo.deleteBurn(b) }

    fun setPeriod(p: PeriodSetting) = c.prefs.setPeriod(p)
}

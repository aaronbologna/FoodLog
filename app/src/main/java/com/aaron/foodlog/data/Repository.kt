package com.aaron.foodlog.data

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** A library food with its computed macros per base amount (rolled up for assemblies). */
data class FoodItem(
    val food: Food,
    /** Macros per food.baseAmount of food.measure (per serving, or per 100 g, …). */
    val perBase: Macros,
    val components: List<AssemblyComponent>,
) {
    /** Macros for [quantity] of this food in its own unit. */
    fun macrosFor(quantity: Double): Macros = perBase * (quantity / food.safeBase)
}

data class ImportResult(val added: Int, val updated: Int, val skipped: List<String>, val fatal: String? = null) {
    fun message(): String = fatal ?: buildString {
        append("Added $added, updated $updated.")
        if (skipped.isNotEmpty()) {
            append("\n\nSkipped ${skipped.size}:\n")
            append(skipped.take(15).joinToString("\n"))
            if (skipped.size > 15) append("\n…and ${skipped.size - 15} more")
        }
    }
}

class Repository(private val db: AppDatabase, private val prefs: Prefs) {
    private val foodDao = db.foodDao()
    private val logDao = db.logDao()
    private val burnDao = db.burnDao()

    // ---------- Library ----------

    val foods: Flow<List<FoodItem>> =
        combine(foodDao.observeAll(), foodDao.observeAllComponents()) { foods, comps ->
            val macros = MacroCalc.computeAll(foods, comps)
            val byAsm = comps.groupBy { it.assemblyId }
            foods.map { FoodItem(it, macros[it.id] ?: Macros(), byAsm[it.id].orEmpty()) }
        }

    suspend fun getFood(id: Long) = foodDao.getById(id)
    suspend fun getComponents(assemblyId: Long) = foodDao.getComponents(assemblyId)
    suspend fun findByName(name: String) = foodDao.findByName(name.trim())
    suspend fun assembliesUsing(foodId: Long) = foodDao.assembliesUsing(foodId)

    suspend fun saveFood(food: Food): Long = db.withTransaction {
        if (food.id == 0L) return@withTransaction foodDao.insert(food)
        val old = foodDao.getById(food.id)
        foodDao.update(food)
        if (old != null) keepAssembliesConsistent(old, food)
        food.id
    }

    /**
     * Assembly components store quantity in the component's unit. If a food switches unit
     * (e.g. "1 serving" → "per 170 g"), convert those quantities so each assembly still uses
     * the same amount. A base change within the same unit keeps quantities as-is.
     */
    private suspend fun keepAssembliesConsistent(old: Food, new: Food) {
        if (old.unit != new.unit) {
            val factor = new.safeBase / old.safeBase
            if (factor != 1.0) foodDao.scaleComponentQuantities(new.id, factor)
        }
    }

    suspend fun saveAssembly(food: Food, components: List<Pair<Long, Double>>): Long =
        db.withTransaction {
            val old = if (food.id == 0L) null else foodDao.getById(food.id)
            val id = if (food.id == 0L) foodDao.insert(food) else { foodDao.update(food); food.id }
            if (old != null) keepAssembliesConsistent(old, food)
            foodDao.deleteComponentsFor(id)
            foodDao.insertComponents(
                components.mapIndexed { i, (componentId, servings) ->
                    AssemblyComponent(assemblyId = id, componentId = componentId, servings = servings, sortOrder = i)
                }
            )
            id
        }

    suspend fun deleteFood(food: Food) = db.withTransaction {
        foodDao.deleteComponentsFor(food.id)
        foodDao.delete(food)
    }

    private suspend fun currentMacros(foodId: Long): Pair<Food, Macros>? {
        val foods = foodDao.getAll()
        val f = foods.find { it.id == foodId } ?: return null
        val m = MacroCalc.computeAll(foods, foodDao.getAllComponents())[foodId] ?: Macros()
        return f to m
    }

    // ---------- Daily log ----------

    fun entriesFor(date: LocalDate) = logDao.observeForDate(date.toEpochDay())
    fun burnsFor(date: LocalDate) = burnDao.observeForDate(date.toEpochDay())

    fun frequentFoodIds(today: LocalDate): Flow<List<Long>> =
        logDao.observeFrequentFoodIds(today.minusDays(30).toEpochDay(), 12)

    /** Log [quantity] of a food, in the food's own unit (servings, grams, …). */
    suspend fun logFood(date: LocalDate, meal: Meal, foodId: Long, quantity: Double) {
        val (f, m) = currentMacros(foodId) ?: return
        logDao.insert(
            LogEntry(
                date = date.toEpochDay(), meal = meal.ordinal, foodId = f.id,
                foodName = f.name, servingDesc = f.servingDesc, servings = quantity / f.safeBase,
                kcal = m.kcal, protein = m.protein, carbs = m.carbs, fat = m.fat, fiber = m.fiber,
                unit = f.unit, baseAmount = f.safeBase,
            )
        )
    }

    /** Amount last logged for this food, if it was logged in the food's current unit. */
    suspend fun lastQuantity(food: Food): Double? {
        val e = logDao.lastForFood(food.id) ?: return null
        return if (e.unit == food.unit) e.quantity else null
    }

    suspend fun updateEntry(e: LogEntry) = logDao.update(e)
    suspend fun deleteEntry(e: LogEntry) = logDao.delete(e)

    /** Re-pull nutrition for a logged entry from the current library values. */
    suspend fun resyncEntry(e: LogEntry): Boolean {
        val id = e.foodId ?: return false
        val (f, m) = currentMacros(id) ?: return false
        // Same unit: keep the amount eaten (e.g. 250 g). Different unit: keep the multiplier.
        val servings = if (f.unit == e.unit) e.quantity / f.safeBase else e.servings
        logDao.update(
            e.copy(
                foodName = f.name, servingDesc = f.servingDesc, servings = servings,
                kcal = m.kcal, protein = m.protein, carbs = m.carbs, fat = m.fat, fiber = m.fiber,
                unit = f.unit, baseAmount = f.safeBase,
            )
        )
        return true
    }

    suspend fun saveBurn(b: BurnEntry) { if (b.id == 0L) burnDao.insert(b) else burnDao.update(b) }
    suspend fun deleteBurn(b: BurnEntry) = burnDao.delete(b)

    /** One summary per day that has any food or burn logged, oldest first. */
    val daySummaries: Flow<List<DaySummary>> =
        combine(logDao.observeDailyTotals(), burnDao.observeDailyTotals(), prefs.baseline) { intake, burn, base ->
            val im = intake.associateBy { it.date }
            val bm = burn.associateBy { it.date }
            (im.keys + bm.keys).sorted().map { d ->
                val i = im[d]
                DaySummary(
                    date = LocalDate.ofEpochDay(d),
                    intake = i?.let { Macros(it.kcal, it.protein, it.carbs, it.fat, it.fiber) } ?: Macros(),
                    entries = i?.entries ?: 0,
                    exercise = bm[d]?.kcal ?: 0.0,
                    baseline = base,
                )
            }
        }

    // ---------- CSV ----------

    suspend fun importFoods(csvText: String): ImportResult {
        val parsed = withContext(Dispatchers.Default) { FoodCsv.parseFoods(csvText) }
        if (parsed.fatal != null) return ImportResult(0, 0, emptyList(), parsed.fatal)
        var added = 0
        var updated = 0
        val skipped = parsed.problems.toMutableList()
        db.withTransaction {
            for (r in parsed.rows) {
                val existing = foodDao.findByName(r.name)
                when {
                    existing == null -> {
                        val m = r.measure ?: Measure.SERVING
                        foodDao.insert(
                            Food(
                                name = r.name, servingDesc = r.serving, kcal = r.kcal,
                                protein = r.protein, carbs = r.carbs, fat = r.fat, fiber = r.fiber,
                                unit = m.key, baseAmount = r.base ?: m.defaultBase,
                            )
                        )
                        added++
                    }
                    existing.isAssembly -> skipped += "${r.name}: an assembly already has this name"
                    else -> {
                        // Only an explicit measure column changes an existing food's unit.
                        val m = if (r.measureExplicit && r.measure != null) r.measure else existing.measure
                        val base = if (r.measureExplicit) (r.base ?: m.defaultBase) else existing.baseAmount
                        val updatedFood = existing.copy(
                            servingDesc = r.serving.ifEmpty { existing.servingDesc }, kcal = r.kcal,
                            protein = r.protein, carbs = r.carbs, fat = r.fat, fiber = r.fiber,
                            unit = m.key, baseAmount = base,
                        )
                        foodDao.update(updatedFood)
                        keepAssembliesConsistent(existing, updatedFood)
                        updated++
                    }
                }
            }
        }
        return ImportResult(added, updated, skipped)
    }

    suspend fun exportFoodsCsv(): String {
        val sb = StringBuilder(
            Csv.line("name", "serving", "measure", "per", "calories", "protein", "carbs", "fat", "fiber")
        ).append('\n')
        foodDao.getAll().filter { !it.isAssembly }.forEach {
            sb.append(
                Csv.line(it.name, it.servingDesc, it.unit, it.safeBase, it.kcal, it.protein, it.carbs, it.fat, it.fiber)
            ).append('\n')
        }
        return sb.toString()
    }

    suspend fun exportLogCsv(): String {
        val sb = StringBuilder(
            Csv.line("date", "type", "meal", "name", "serving", "quantity", "unit", "calories", "protein", "carbs", "fat", "fiber")
        ).append('\n')
        val rows = mutableListOf<Pair<Long, String>>()
        logDao.getAll().forEach { e ->
            val t = e.total()
            rows += e.date to Csv.line(
                LocalDate.ofEpochDay(e.date), "food", Meal.of(e.meal).label, e.foodName, e.servingDesc,
                r1(e.quantity), e.unit, r1(t.kcal), r1(t.protein), r1(t.carbs), r1(t.fat), r1(t.fiber),
            )
        }
        burnDao.getAll().forEach { b ->
            rows += b.date to Csv.line(LocalDate.ofEpochDay(b.date), "burn", "", b.label, "", "", "", r1(b.kcal), "", "", "", "")
        }
        rows.sortedBy { it.first }.forEach { sb.append(it.second).append('\n') }
        return sb.toString()
    }

    private fun r1(v: Double) = Math.round(v * 10) / 10.0
}

/** Reads/writes files picked through the system file picker. */
class DataTransfer(private val context: Context, private val repo: Repository) {
    suspend fun importFoods(uri: Uri): ImportResult {
        val text = withContext(Dispatchers.IO) {
            context.contentResolver.openInputStream(uri)?.use { it.bufferedReader().readText() }
        } ?: return ImportResult(0, 0, emptyList(), "Couldn't open that file.")
        return repo.importFoods(text)
    }

    suspend fun write(uri: Uri, content: String) = withContext(Dispatchers.IO) {
        val out = context.contentResolver.openOutputStream(uri) ?: error("Couldn't write that file.")
        out.bufferedWriter().use { it.write(content) }
    }
}

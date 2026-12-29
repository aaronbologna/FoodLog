package com.aaron.foodlog.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** How a food is measured when you log it. Nutrition is stored per [Food.baseAmount] of this unit. */
enum class Measure(
    val key: String,
    val label: String,
    val short: String,
    val defaultBase: Double,
    val step: Double,
) {
    SERVING("serving", "Servings", "serving", 1.0, 0.5),
    GRAM("g", "Grams", "g", 100.0, 10.0),
    MILLILITER("ml", "Milliliters", "ml", 100.0, 10.0),
    OUNCE("oz", "Ounces", "oz", 1.0, 0.5);

    val isServing: Boolean get() = this == SERVING

    companion object {
        fun of(key: String?): Measure = entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: SERVING

        /** Lenient parse for CSV values ("grams", "g", "ML", "ounces", "each"…). Null if unrecognized. */
        fun parse(text: String?): Measure? = when (text?.trim()?.lowercase()?.trimEnd('.')) {
            "serving", "servings", "srv", "each", "ea", "unit", "units", "piece", "pieces", "x" -> SERVING
            "g", "gram", "grams", "gr", "gm" -> GRAM
            "ml", "milliliter", "milliliters", "millilitre", "millilitres" -> MILLILITER
            "oz", "ounce", "ounces" -> OUNCE
            else -> null
        }
    }
}

/**
 * A food in the master library.
 *
 * Base food: nutrition fields are per [baseAmount] of [unit] — e.g. per 1 serving, or per 100 g.
 * Assembly (isAssembly = true): own nutrition fields are ignored; the components are summed and
 * divided by [batchServings] (the batch size, in the assembly's own unit) then scaled to [baseAmount].
 */
@Entity(tableName = "foods", indices = [Index("name")])
data class Food(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val servingDesc: String = "",
    val kcal: Double = 0.0,
    val protein: Double = 0.0,
    val carbs: Double = 0.0,
    val fat: Double = 0.0,
    val fiber: Double = 0.0,
    val isAssembly: Boolean = false,
    /** Assemblies only: how much the whole recipe makes, in [unit] (6 servings, or 2400 g). */
    val batchServings: Double = 1.0,
    val createdAt: Long = System.currentTimeMillis(),
    /** Measure.key — "serving", "g", "ml", "oz". Added in DB v2. */
    val unit: String = Measure.SERVING.key,
    /** The amount of [unit] the nutrition values describe (1 serving, 100 g…). Added in DB v2. */
    val baseAmount: Double = 1.0,
) {
    val measure: Measure get() = Measure.of(unit)
    val safeBase: Double get() = if (baseAmount > 0) baseAmount else 1.0
}

@Entity(
    tableName = "assembly_components",
    foreignKeys = [
        ForeignKey(
            entity = Food::class,
            parentColumns = ["id"],
            childColumns = ["assemblyId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = Food::class,
            parentColumns = ["id"],
            childColumns = ["componentId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index("assemblyId"), Index("componentId")],
)
data class AssemblyComponent(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val assemblyId: Long,
    val componentId: Long,
    /**
     * Quantity of the component used in the whole recipe, in the COMPONENT's own unit
     * (servings for serving-based foods, grams for gram-based foods…).
     * Column name kept from v1, where every food was serving-based.
     */
    val servings: Double,
    val sortOrder: Int = 0,
)

/**
 * One food logged on a day. Nutrition is snapshotted per base amount at log time so later
 * edits to the library don't rewrite history.
 *
 * [servings] is the multiplier of the base amount (quantity / baseAmount); totals = servings × nutrition.
 */
@Entity(tableName = "log_entries", indices = [Index("date"), Index("foodId")])
data class LogEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** LocalDate.toEpochDay() */
    val date: Long,
    /** Meal.ordinal */
    val meal: Int,
    val foodId: Long?,
    val foodName: String,
    val servingDesc: String,
    val servings: Double,
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val fiber: Double,
    val createdAt: Long = System.currentTimeMillis(),
    /** Added in DB v2. */
    val unit: String = Measure.SERVING.key,
    /** Added in DB v2. */
    val baseAmount: Double = 1.0,
) {
    val measure: Measure get() = Measure.of(unit)
    val safeBase: Double get() = if (baseAmount > 0) baseAmount else 1.0

    /** Amount eaten in [measure] units (e.g. 250 g, or 1.5 servings). */
    val quantity: Double get() = servings * safeBase

    fun perBase() = Macros(kcal, protein, carbs, fat, fiber)
    fun total() = perBase() * servings
}

/** Calories burned (exercise, or a watch's daily total). */
@Entity(tableName = "burn_entries", indices = [Index("date")])
data class BurnEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: Long,
    val label: String,
    val kcal: Double,
    val createdAt: Long = System.currentTimeMillis(),
)

/** Aggregate rows returned by GROUP BY queries. */
data class DayIntake(
    val date: Long,
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val fiber: Double,
    val entries: Int,
)

data class DayBurn(val date: Long, val kcal: Double)

enum class Meal(val label: String) {
    BREAKFAST("Breakfast"),
    LUNCH("Lunch"),
    DINNER("Dinner"),
    SNACK("Snack");

    companion object {
        fun of(ordinal: Int): Meal = entries.getOrElse(ordinal) { SNACK }

        /** Sensible default based on the time of day. */
        fun forNow(): Meal {
            val h = java.time.LocalTime.now().hour
            return when {
                h < 11 -> BREAKFAST
                h < 16 -> LUNCH
                h < 21 -> DINNER
                else -> SNACK
            }
        }
    }
}

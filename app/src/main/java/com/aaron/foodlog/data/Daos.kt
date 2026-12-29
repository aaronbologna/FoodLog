package com.aaron.foodlog.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface FoodDao {
    @Query("SELECT * FROM foods ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<Food>>

    @Query("SELECT * FROM foods ORDER BY name COLLATE NOCASE")
    suspend fun getAll(): List<Food>

    @Query("SELECT * FROM foods WHERE id = :id")
    suspend fun getById(id: Long): Food?

    @Query("SELECT * FROM foods WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun findByName(name: String): Food?

    @Insert
    suspend fun insert(food: Food): Long

    @Update
    suspend fun update(food: Food)

    @Delete
    suspend fun delete(food: Food)

    @Query("SELECT * FROM assembly_components ORDER BY assemblyId, sortOrder")
    fun observeAllComponents(): Flow<List<AssemblyComponent>>

    @Query("SELECT * FROM assembly_components ORDER BY assemblyId, sortOrder")
    suspend fun getAllComponents(): List<AssemblyComponent>

    @Query("SELECT * FROM assembly_components WHERE assemblyId = :assemblyId ORDER BY sortOrder")
    suspend fun getComponents(assemblyId: Long): List<AssemblyComponent>

    @Query("DELETE FROM assembly_components WHERE assemblyId = :assemblyId")
    suspend fun deleteComponentsFor(assemblyId: Long)

    @Insert
    suspend fun insertComponents(items: List<AssemblyComponent>)

    /** Used when a food's unit changes: keep the same physical amount in every assembly that uses it. */
    @Query("UPDATE assembly_components SET servings = servings * :factor WHERE componentId = :foodId")
    suspend fun scaleComponentQuantities(foodId: Long, factor: Double)

    @Query(
        "SELECT DISTINCT f.* FROM foods f JOIN assembly_components c ON c.assemblyId = f.id " +
            "WHERE c.componentId = :foodId ORDER BY f.name COLLATE NOCASE"
    )
    suspend fun assembliesUsing(foodId: Long): List<Food>
}

@Dao
interface LogDao {
    @Query("SELECT * FROM log_entries WHERE date = :date ORDER BY meal, createdAt")
    fun observeForDate(date: Long): Flow<List<LogEntry>>

    @Insert
    suspend fun insert(e: LogEntry): Long

    @Update
    suspend fun update(e: LogEntry)

    @Delete
    suspend fun delete(e: LogEntry)

    @Query(
        "SELECT date, SUM(servings * kcal) AS kcal, SUM(servings * protein) AS protein, " +
            "SUM(servings * carbs) AS carbs, SUM(servings * fat) AS fat, SUM(servings * fiber) AS fiber, " +
            "COUNT(*) AS entries FROM log_entries GROUP BY date ORDER BY date"
    )
    fun observeDailyTotals(): Flow<List<DayIntake>>

    @Query(
        "SELECT foodId FROM log_entries WHERE foodId IS NOT NULL AND date >= :sinceDate " +
            "GROUP BY foodId ORDER BY COUNT(*) DESC, MAX(createdAt) DESC LIMIT :limit"
    )
    fun observeFrequentFoodIds(sinceDate: Long, limit: Int): Flow<List<Long>>

    @Query("SELECT * FROM log_entries ORDER BY date, meal, createdAt")
    suspend fun getAll(): List<LogEntry>

    @Query("SELECT * FROM log_entries WHERE foodId = :foodId ORDER BY createdAt DESC LIMIT 1")
    suspend fun lastForFood(foodId: Long): LogEntry?
}

@Dao
interface BurnDao {
    @Query("SELECT * FROM burn_entries WHERE date = :date ORDER BY createdAt")
    fun observeForDate(date: Long): Flow<List<BurnEntry>>

    @Insert
    suspend fun insert(e: BurnEntry): Long

    @Update
    suspend fun update(e: BurnEntry)

    @Delete
    suspend fun delete(e: BurnEntry)

    @Query("SELECT date, SUM(kcal) AS kcal FROM burn_entries GROUP BY date ORDER BY date")
    fun observeDailyTotals(): Flow<List<DayBurn>>

    @Query("SELECT * FROM burn_entries ORDER BY date, createdAt")
    suspend fun getAll(): List<BurnEntry>
}

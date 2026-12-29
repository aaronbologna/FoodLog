package com.aaron.foodlog.data

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [Food::class, AssemblyComponent::class, LogEntry::class, BurnEntry::class],
    version = 2,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun foodDao(): FoodDao
    abstract fun logDao(): LogDao
    abstract fun burnDao(): BurnDao
}

/**
 * v1 → v2: adds measurement units. Every existing food and log entry becomes
 * "1 serving" based, which is exactly how v1 behaved, so no data changes meaning.
 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE foods ADD COLUMN unit TEXT NOT NULL DEFAULT 'serving'")
        db.execSQL("ALTER TABLE foods ADD COLUMN baseAmount REAL NOT NULL DEFAULT 1.0")
        db.execSQL("ALTER TABLE log_entries ADD COLUMN unit TEXT NOT NULL DEFAULT 'serving'")
        db.execSQL("ALTER TABLE log_entries ADD COLUMN baseAmount REAL NOT NULL DEFAULT 1.0")
    }
}

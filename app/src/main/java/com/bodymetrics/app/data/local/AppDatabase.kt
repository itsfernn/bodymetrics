package com.bodymetrics.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration

@Database(
    entities = [MeasurementEntity::class, ProfileEntity::class, GoalEntity::class],
    version = 6,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun measurementDao(): MeasurementDao
    abstract fun profileDao(): ProfileDao
    abstract fun goalDao(): GoalDao

    companion object {
        /** Adds the optional reference-sex column without losing existing data. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE profile ADD COLUMN referenceSex TEXT")
            }
        }

        /** Adds the optional goal target-date column without losing existing data. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE goals ADD COLUMN targetDateEpochDay INTEGER")
            }
        }

        /** Adds the Material You colour toggle without losing existing data. */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE profile ADD COLUMN dynamicColor INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** Adds the FFMI formula preference without losing existing data. */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE profile ADD COLUMN useAdjustedFfmi INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** Adds the customizable analytics layout without losing existing data. */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE profile ADD COLUMN analyticsOrder TEXT NOT NULL " +
                        "DEFAULT 'WEIGHT,LEAN_MASS,MUSCLE_MASS,BODY_FAT,BMI,FFMI'",
                )
                db.execSQL("ALTER TABLE profile ADD COLUMN analyticsHidden TEXT NOT NULL DEFAULT ''")
            }
        }
    }
}

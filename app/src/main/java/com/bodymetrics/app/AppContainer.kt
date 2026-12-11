package com.bodymetrics.app

import android.content.Context
import androidx.room.Room
import com.bodymetrics.app.ble.RenphoScaleManager
import com.bodymetrics.app.data.MeasurementRepository
import com.bodymetrics.app.data.SettingsRepository
import com.bodymetrics.app.data.local.AppDatabase

/**
 * Simple manual dependency container. Keeps the app free of heavyweight
 * DI frameworks while still giving ViewModels testable repositories.
 */
class AppContainer(context: Context) {

    private val database: AppDatabase = Room.databaseBuilder(
        context.applicationContext,
        AppDatabase::class.java,
        "bodymetrics.db",
    )
        .addMigrations(
            AppDatabase.MIGRATION_1_2,
            AppDatabase.MIGRATION_2_3,
            AppDatabase.MIGRATION_3_4,
            AppDatabase.MIGRATION_4_5,
            AppDatabase.MIGRATION_5_6,
        )
        .fallbackToDestructiveMigration()
        .build()

    val measurementRepository = MeasurementRepository(database.measurementDao())
    val settingsRepository = SettingsRepository(database.profileDao(), database.goalDao())
    val bleManager = RenphoScaleManager(context.applicationContext)
}

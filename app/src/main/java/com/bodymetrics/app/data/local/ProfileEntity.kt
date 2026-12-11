package com.bodymetrics.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "profile")
data class ProfileEntity(
    @PrimaryKey val id: Int = 1,
    val heightCm: Double?,
    val dateOfBirthEpochDay: Long?,
    val unitSystem: String,
    val weekStart: String,
    val themeMode: String,
    val referenceSex: String? = null,
    val dynamicColor: Boolean = false,
    val useAdjustedFfmi: Boolean = false,
    val analyticsOrder: String = "WEIGHT,LEAN_MASS,MUSCLE_MASS,BODY_FAT,BMI,FFMI",
    val analyticsHidden: String = "",
)

@Entity(tableName = "goals")
data class GoalEntity(
    @PrimaryKey val id: Int = 1,
    val targetWeightKg: Double?,
    val targetBodyFatPercent: Double?,
    val targetFfmi: Double?,
    val targetDateEpochDay: Long? = null,
)

package com.bodymetrics.app.data

import com.bodymetrics.app.data.local.GoalDao
import com.bodymetrics.app.data.local.GoalEntity
import com.bodymetrics.app.data.local.ProfileDao
import com.bodymetrics.app.data.local.ProfileEntity
import com.bodymetrics.app.domain.model.AnalyticsMetric
import com.bodymetrics.app.domain.model.Goals
import com.bodymetrics.app.domain.model.ReferenceSex
import com.bodymetrics.app.domain.model.ThemeMode
import com.bodymetrics.app.domain.model.UnitSystem
import com.bodymetrics.app.domain.model.UserProfile
import com.bodymetrics.app.domain.model.WeekStart
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

/** Repository for profile settings and goals. */
class SettingsRepository(
    private val profileDao: ProfileDao,
    private val goalDao: GoalDao,
) {

    fun observeProfile(): Flow<UserProfile> =
        profileDao.observe().map { it?.toDomain() ?: UserProfile() }

    suspend fun getProfile(): UserProfile = profileDao.get()?.toDomain() ?: UserProfile()

    suspend fun saveProfile(profile: UserProfile) {
        profileDao.upsert(profile.toEntity())
    }

    fun observeGoals(): Flow<Goals> =
        goalDao.observe().map { it?.toDomain() ?: Goals() }

    suspend fun getGoals(): Goals = goalDao.get()?.toDomain() ?: Goals()

    suspend fun saveGoals(goals: Goals) {
        goalDao.upsert(goals.toEntity())
    }

    private fun ProfileEntity.toDomain() = UserProfile(
        heightCm = heightCm,
        dateOfBirth = dateOfBirthEpochDay?.let(LocalDate::ofEpochDay),
        unitSystem = runCatching { UnitSystem.valueOf(unitSystem) }.getOrDefault(UnitSystem.METRIC),
        weekStart = runCatching { WeekStart.valueOf(weekStart) }.getOrDefault(WeekStart.MONDAY),
        themeMode = runCatching { ThemeMode.valueOf(themeMode) }.getOrDefault(ThemeMode.SYSTEM),
        referenceSex = referenceSex?.let { runCatching { ReferenceSex.valueOf(it) }.getOrNull() },
        dynamicColor = dynamicColor,
        useAdjustedFfmi = useAdjustedFfmi,
        analyticsOrder = AnalyticsMetric.parseOrder(analyticsOrder),
        analyticsHidden = AnalyticsMetric.parseHidden(analyticsHidden),
    )

    private fun UserProfile.toEntity() = ProfileEntity(
        id = 1,
        heightCm = heightCm,
        dateOfBirthEpochDay = dateOfBirth?.toEpochDay(),
        unitSystem = unitSystem.name,
        weekStart = weekStart.name,
        themeMode = themeMode.name,
        referenceSex = referenceSex?.name,
        dynamicColor = dynamicColor,
        useAdjustedFfmi = useAdjustedFfmi,
        analyticsOrder = AnalyticsMetric.toCsv(analyticsOrder),
        analyticsHidden = AnalyticsMetric.toCsv(analyticsHidden),
    )

    private fun GoalEntity.toDomain() = Goals(
        targetWeightKg = targetWeightKg,
        targetBodyFatPercent = targetBodyFatPercent,
        targetFfmi = targetFfmi,
        targetDate = targetDateEpochDay?.let(LocalDate::ofEpochDay),
    )

    private fun Goals.toEntity() = GoalEntity(
        id = 1,
        targetWeightKg = targetWeightKg,
        targetBodyFatPercent = targetBodyFatPercent,
        targetFfmi = targetFfmi,
        targetDateEpochDay = targetDate?.toEpochDay(),
    )
}

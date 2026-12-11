package com.bodymetrics.app.data.backup

import com.bodymetrics.app.domain.model.AnalyticsMetric
import com.bodymetrics.app.domain.model.Goals
import com.bodymetrics.app.domain.model.Measurement
import com.bodymetrics.app.domain.model.MeasurementSource
import com.bodymetrics.app.domain.model.ReferenceSex
import com.bodymetrics.app.domain.model.ThemeMode
import com.bodymetrics.app.domain.model.UnitSystem
import com.bodymetrics.app.domain.model.UserProfile
import com.bodymetrics.app.domain.model.WeekStart
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalDate

/**
 * Full JSON backup of measurements, profile and goals.
 * Restore merges measurements by (timestamp, weight, source) identity.
 */
object BackupCodec {

    const val CURRENT_VERSION = 1

    val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    @Serializable
    data class BackupFile(
        val format: String = "bodymetrics-backup",
        val version: Int = CURRENT_VERSION,
        val exportedAt: String,
        val profile: ProfileDto,
        val goals: GoalsDto,
        val measurements: List<MeasurementDto>,
    )

    @Serializable
    data class ProfileDto(
        val heightCm: Double? = null,
        val dateOfBirth: String? = null,
        val unitSystem: String = UnitSystem.METRIC.name,
        val weekStart: String = WeekStart.MONDAY.name,
        val themeMode: String = ThemeMode.SYSTEM.name,
        val referenceSex: String? = null,
        val dynamicColor: Boolean = false,
        val useAdjustedFfmi: Boolean = false,
        val analyticsOrder: List<String> = AnalyticsMetric.defaultOrder.map { it.name },
        val analyticsHidden: List<String> = emptyList(),
    )

    @Serializable
    data class GoalsDto(
        val targetWeightKg: Double? = null,
        val targetBodyFatPercent: Double? = null,
        val targetFfmi: Double? = null,
        val targetDate: String? = null,
    )

    @Serializable
    data class MeasurementDto(
        val timestamp: String,
        val weightKg: Double,
        val bodyFatPercent: Double? = null,
        val muscleMassKg: Double? = null,
        val notes: String? = null,
        val source: String = MeasurementSource.MANUAL.name,
    )

    data class BackupData(
        val profile: UserProfile,
        val goals: Goals,
        val measurements: List<Measurement>,
    )

    fun encode(data: BackupData): String = json.encodeToString(
        BackupFile(
            exportedAt = Instant.now().toString(),
            profile = ProfileDto(
                heightCm = data.profile.heightCm,
                dateOfBirth = data.profile.dateOfBirth?.toString(),
                unitSystem = data.profile.unitSystem.name,
                weekStart = data.profile.weekStart.name,
                themeMode = data.profile.themeMode.name,
                referenceSex = data.profile.referenceSex?.name,
                dynamicColor = data.profile.dynamicColor,
                useAdjustedFfmi = data.profile.useAdjustedFfmi,
                analyticsOrder = data.profile.analyticsOrder.map { it.name },
                analyticsHidden = data.profile.analyticsHidden.map { it.name },
            ),
            goals = GoalsDto(
                targetWeightKg = data.goals.targetWeightKg,
                targetBodyFatPercent = data.goals.targetBodyFatPercent,
                targetFfmi = data.goals.targetFfmi,
                targetDate = data.goals.targetDate?.toString(),
            ),
            measurements = data.measurements.map {
                MeasurementDto(
                    timestamp = it.timestamp.toString(),
                    weightKg = it.weightKg,
                    bodyFatPercent = it.bodyFatPercent,
                    muscleMassKg = it.muscleMassKg,
                    notes = it.notes,
                    source = it.source.name,
                )
            },
        )
    )

    fun decode(text: String): Result<BackupData> = runCatching {
        val file = json.decodeFromString<BackupFile>(text)
        require(file.format == "bodymetrics-backup") { "Not a BodyMetrics backup file" }
        val profile = UserProfile(
            heightCm = file.profile.heightCm,
            dateOfBirth = file.profile.dateOfBirth?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
            unitSystem = runCatching { UnitSystem.valueOf(file.profile.unitSystem) }.getOrDefault(UnitSystem.METRIC),
            weekStart = runCatching { WeekStart.valueOf(file.profile.weekStart) }.getOrDefault(WeekStart.MONDAY),
            themeMode = runCatching { ThemeMode.valueOf(file.profile.themeMode) }.getOrDefault(ThemeMode.SYSTEM),
            referenceSex = file.profile.referenceSex?.let {
                runCatching { ReferenceSex.valueOf(it) }.getOrNull()
            },
            dynamicColor = file.profile.dynamicColor,
            useAdjustedFfmi = file.profile.useAdjustedFfmi,
            analyticsOrder = AnalyticsMetric.parseOrder(file.profile.analyticsOrder.joinToString(",")),
            analyticsHidden = AnalyticsMetric.parseHidden(file.profile.analyticsHidden.joinToString(",")),
        )
        val goals = Goals(
            targetWeightKg = file.goals.targetWeightKg,
            targetBodyFatPercent = file.goals.targetBodyFatPercent,
            targetFfmi = file.goals.targetFfmi,
            targetDate = file.goals.targetDate?.let {
                runCatching { java.time.LocalDate.parse(it) }.getOrNull()
            },
        )
        val measurements = file.measurements.mapNotNull { dto ->
            val ts = runCatching { Instant.parse(dto.timestamp) }.getOrNull() ?: return@mapNotNull null
            if (!dto.weightKg.isFinite() || dto.weightKg <= 0) return@mapNotNull null
            Measurement(
                timestamp = ts,
                weightKg = dto.weightKg,
                bodyFatPercent = dto.bodyFatPercent,
                muscleMassKg = dto.muscleMassKg,
                notes = dto.notes,
                source = MeasurementSource.fromRaw(dto.source),
            )
        }
        BackupData(profile = profile, goals = goals, measurements = measurements)
    }
}

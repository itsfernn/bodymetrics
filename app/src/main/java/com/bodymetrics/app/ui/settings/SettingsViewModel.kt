package com.bodymetrics.app.ui.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bodymetrics.app.data.MeasurementRepository
import com.bodymetrics.app.data.SettingsRepository
import com.bodymetrics.app.data.backup.BackupCodec
import com.bodymetrics.app.data.backup.CsvCodec
import com.bodymetrics.app.data.backup.DemoDataGenerator
import com.bodymetrics.app.domain.model.Goals
import com.bodymetrics.app.domain.model.MeasurementSource
import com.bodymetrics.app.domain.model.ThemeMode
import com.bodymetrics.app.domain.model.UnitSystem
import com.bodymetrics.app.domain.model.UserProfile
import com.bodymetrics.app.domain.model.WeekStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader

data class SettingsUiState(
    val profile: UserProfile = UserProfile(),
    val goals: Goals = Goals(),
    val measurementCount: Int = 0,
    val message: String? = null,
    val working: Boolean = false,
)

class SettingsViewModel(
    private val measurementRepository: MeasurementRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val message = MutableStateFlow<String?>(null)
    private val working = MutableStateFlow(false)

    val uiState: StateFlow<SettingsUiState> =
        combine(
            settingsRepository.observeProfile(),
            settingsRepository.observeGoals(),
            measurementRepository.observeCount(),
            message,
            working,
        ) { profile, goals, count, msg, busy ->
            SettingsUiState(
                profile = profile,
                goals = goals,
                measurementCount = count,
                message = msg,
                working = busy,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SettingsUiState(),
        )

    fun clearMessage() {
        message.value = null
    }

    fun saveProfile(profile: UserProfile) {
        viewModelScope.launch {
            settingsRepository.saveProfile(profile)
            message.value = "Settings saved"
        }
    }

    fun setHeight(heightCm: Double?) {
        viewModelScope.launch {
            val p = settingsRepository.getProfile()
            settingsRepository.saveProfile(p.copy(heightCm = heightCm))
        }
    }

    fun setDateOfBirth(dob: java.time.LocalDate?) {
        viewModelScope.launch {
            val p = settingsRepository.getProfile()
            settingsRepository.saveProfile(p.copy(dateOfBirth = dob))
        }
    }

    fun setUnitSystem(unit: UnitSystem) {
        viewModelScope.launch {
            val p = settingsRepository.getProfile()
            settingsRepository.saveProfile(p.copy(unitSystem = unit))
        }
    }

    fun setWeekStart(weekStart: WeekStart) {
        viewModelScope.launch {
            val p = settingsRepository.getProfile()
            settingsRepository.saveProfile(p.copy(weekStart = weekStart))
        }
    }

    fun setThemeMode(themeMode: ThemeMode) {
        viewModelScope.launch {
            val p = settingsRepository.getProfile()
            settingsRepository.saveProfile(p.copy(themeMode = themeMode))
        }
    }

    fun setReferenceSex(referenceSex: com.bodymetrics.app.domain.model.ReferenceSex?) {
        viewModelScope.launch {
            val p = settingsRepository.getProfile()
            settingsRepository.saveProfile(p.copy(referenceSex = referenceSex))
        }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch {
            val p = settingsRepository.getProfile()
            settingsRepository.saveProfile(p.copy(dynamicColor = enabled))
        }
    }

    fun saveWeightGoal(valueKg: Double?) {
        viewModelScope.launch {
            val goals = settingsRepository.getGoals()
            settingsRepository.saveGoals(goals.copy(targetWeightKg = valueKg))
        }
    }

    fun saveTargetDate(date: java.time.LocalDate?) {
        viewModelScope.launch {
            val goals = settingsRepository.getGoals()
            settingsRepository.saveGoals(goals.copy(targetDate = date))
        }
    }

    fun exportCsvToUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            working.value = true
            val result = runCatching {
                val measurements = measurementRepository.getAll()
                writeTextToUri(context, uri, CsvCodec.encode(measurements))
            }
            result.onSuccess {
                message.value = "CSV exported (${measurementRepository.getAll().size} measurements)"
            }.onFailure { e ->
                message.value = "Export failed: ${e.message}"
            }
            working.value = false
        }
    }

    fun importCsv(context: Context, uri: Uri) {
        viewModelScope.launch {
            working.value = true
            val result = runCatching {
                val text = readTextFromUri(context, uri)
                CsvCodec.parse(text)
            }
            result.onSuccess { parsed ->
                val imported = parsed.measurements.map {
                    it.copy(source = MeasurementSource.CSV_IMPORT)
                }
                measurementRepository.upsertAll(imported)
                val issues = parsed.issues
                message.value = if (issues.isEmpty()) {
                    "Imported ${imported.size} measurements"
                } else {
                    "Imported ${imported.size} measurements (${issues.size} lines skipped)"
                }
            }.onFailure { e ->
                message.value = "Import failed: ${e.message}"
            }
            working.value = false
        }
    }

    fun exportBackupToUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            working.value = true
            val result = runCatching {
                val data = BackupCodec.BackupData(
                    profile = settingsRepository.getProfile(),
                    goals = settingsRepository.getGoals(),
                    measurements = measurementRepository.getAll(),
                )
                writeTextToUri(context, uri, BackupCodec.encode(data))
            }
            result.onSuccess {
                message.value = "Backup saved"
            }.onFailure { e ->
                message.value = "Backup failed: ${e.message}"
            }
            working.value = false
        }
    }

    fun restoreBackup(context: Context, uri: Uri) {
        viewModelScope.launch {
            working.value = true
            val result = runCatching {
                val text = readTextFromUri(context, uri)
                BackupCodec.decode(text).getOrThrow()
            }
            result.onSuccess { data ->
                settingsRepository.saveProfile(data.profile)
                settingsRepository.saveGoals(data.goals)
                val existing = measurementRepository.getAll()
                val known = existing.map { "${it.timestamp}-${it.weightKg}-${it.source}" }.toSet()
                val fresh = data.measurements.filter {
                    "${it.timestamp}-${it.weightKg}-${it.source}" !in known
                }
                measurementRepository.upsertAll(fresh)
                message.value =
                    "Backup restored: ${fresh.size} new measurements, profile and goals applied"
            }.onFailure { e ->
                message.value = "Restore failed: ${e.message}"
            }
            working.value = false
        }
    }

    fun loadDemoData() {
        viewModelScope.launch {
            working.value = true
            val existing = measurementRepository.getAll()
            if (existing.any { it.source == MeasurementSource.DEMO }) {
                message.value = "Demo data already present"
            } else {
                val demo = DemoDataGenerator.generate()
                measurementRepository.upsertAll(demo)
                message.value = "Added ${demo.size} demo measurements"
            }
            working.value = false
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            working.value = true
            measurementRepository.deleteAll()
            settingsRepository.saveProfile(UserProfile())
            settingsRepository.saveGoals(Goals())
            message.value = "All data cleared"
            working.value = false
        }
    }

    private suspend fun readTextFromUri(context: Context, uri: Uri): String =
        withContext(Dispatchers.IO) {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BufferedReader(InputStreamReader(stream)).use { it.readText() }
            } ?: throw IllegalStateException("Cannot open file")
        }

    private suspend fun writeTextToUri(context: Context, uri: Uri, content: String) =
        withContext(Dispatchers.IO) {
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(content.toByteArray(Charsets.UTF_8))
            } ?: throw IllegalStateException("Cannot write file")
        }
}

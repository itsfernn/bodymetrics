package com.bodymetrics.app.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bodymetrics.app.domain.model.ThemeMode
import com.bodymetrics.app.domain.model.UnitSystem
import com.bodymetrics.app.domain.model.WeekStart
import com.bodymetrics.app.ui.AppViewModelProvider
import com.bodymetrics.app.ui.components.SectionCard
import com.bodymetrics.app.util.Units
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onOpenBleScale: () -> Unit,
    viewModel: SettingsViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showHeightDialog by remember { mutableStateOf(false) }
    var showDobPicker by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showWeightGoalDialog by remember { mutableStateOf(false) }
    var showGoalDatePicker by remember { mutableStateOf(false) }

    val createCsv = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri -> uri?.let { viewModel.exportCsvToUri(context, it) } }

    val openCsv = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let { viewModel.importCsv(context, it) } }

    val createBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri -> uri?.let { viewModel.exportBackupToUri(context, it) } }

    val openBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let { viewModel.restoreBackup(context, it) } }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Column {
                    Text(
                        text = "Privacy first, on-device",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            item {
                SectionCard(title = "Profile") {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        SettingRow(
                            label = "Height",
                            value = Units.heightDisplay(state.profile.heightCm, state.profile.unitSystem)
                                ?: "Not set",
                            actionLabel = "Edit",
                            onAction = { showHeightDialog = true },
                        )
                        SettingRow(
                            label = "Date of birth",
                            value = state.profile.dateOfBirth?.let {
                                Units.dateDisplay(it)
                            } ?: "Not set",
                            actionLabel = if (state.profile.dateOfBirth == null) "Set" else "Edit",
                            onAction = { showDobPicker = true },
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Sex", style = MaterialTheme.typography.titleSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = state.profile.referenceSex == com.bodymetrics.app.domain.model.ReferenceSex.MALE,
                                    onClick = { viewModel.setReferenceSex(com.bodymetrics.app.domain.model.ReferenceSex.MALE) },
                                    label = { Text("Male") },
                                )
                                FilterChip(
                                    selected = state.profile.referenceSex == com.bodymetrics.app.domain.model.ReferenceSex.FEMALE,
                                    onClick = { viewModel.setReferenceSex(com.bodymetrics.app.domain.model.ReferenceSex.FEMALE) },
                                    label = { Text("Female") },
                                )
                                FilterChip(
                                    selected = state.profile.referenceSex == null,
                                    onClick = { viewModel.setReferenceSex(null) },
                                    label = { Text("Not set") },
                                )
                            }
                        }
                    }
                }
            }

            item {
                SectionCard(title = "Preferences") {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Preferred units", style = MaterialTheme.typography.titleSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = state.profile.unitSystem == UnitSystem.METRIC,
                                    onClick = { viewModel.setUnitSystem(UnitSystem.METRIC) },
                                    label = { Text("kg / cm") },
                                )
                                FilterChip(
                                    selected = state.profile.unitSystem == UnitSystem.IMPERIAL,
                                    onClick = { viewModel.setUnitSystem(UnitSystem.IMPERIAL) },
                                    label = { Text("lb / ft") },
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("First day of week", style = MaterialTheme.typography.titleSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = state.profile.weekStart == WeekStart.MONDAY,
                                    onClick = { viewModel.setWeekStart(WeekStart.MONDAY) },
                                    label = { Text("Monday") },
                                )
                                FilterChip(
                                    selected = state.profile.weekStart == WeekStart.SUNDAY,
                                    onClick = { viewModel.setWeekStart(WeekStart.SUNDAY) },
                                    label = { Text("Sunday") },
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Theme", style = MaterialTheme.typography.titleSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = state.profile.themeMode == ThemeMode.SYSTEM,
                                    onClick = { viewModel.setThemeMode(ThemeMode.SYSTEM) },
                                    label = { Text("System") },
                                )
                                FilterChip(
                                    selected = state.profile.themeMode == ThemeMode.LIGHT,
                                    onClick = { viewModel.setThemeMode(ThemeMode.LIGHT) },
                                    label = { Text("Light") },
                                )
                                FilterChip(
                                    selected = state.profile.themeMode == ThemeMode.DARK,
                                    onClick = { viewModel.setThemeMode(ThemeMode.DARK) },
                                    label = { Text("Dark") },
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Material You colors", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "Use your wallpaper-based adaptive palette (Android 12+).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            androidx.compose.material3.Switch(
                                checked = state.profile.dynamicColor,
                                onCheckedChange = { viewModel.setDynamicColor(it) },
                            )
                        }
                    }
                }
            }

            item {
                SectionCard(title = "Goal") {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        SettingRow(
                            label = "Target weight",
                            value = state.goals.targetWeightKg?.let {
                                Units.weightDisplay(it, state.profile.unitSystem)
                            } ?: "Not set",
                            actionLabel = if (state.goals.targetWeightKg == null) "Set" else "Edit",
                            onAction = { showWeightGoalDialog = true },
                        )
                        SettingRow(
                            label = "Target date",
                            value = state.goals.targetDate?.let {
                                Units.dateDisplay(it)
                            } ?: "Not set",
                            actionLabel = if (state.goals.targetDate == null) "Set" else "Edit",
                            onAction = { showGoalDatePicker = true },
                        )
                    }
                }
            }

            item {
                SectionCard(
                    title = "Data",
                    subtitle = "${state.measurementCount} measurements stored on this device",
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        DataActionRow(
                            icon = Icons.Rounded.Bluetooth,
                            title = "Connect RENPHO scale",
                            subtitle = "Scan for a Bluetooth scale (ES-CS20M)",
                            onClick = onOpenBleScale,
                        )
                        DataActionRow(
                            icon = Icons.Rounded.Upload,
                            title = "Export CSV",
                            subtitle = "Save all measurements as a spreadsheet",
                            onClick = {
                                createCsv.launch("bodymetrics-export-${LocalDate.now()}.csv")
                            },
                        )
                        DataActionRow(
                            icon = Icons.Rounded.Download,
                            title = "Import CSV",
                            subtitle = "Add measurements from a CSV file",
                            onClick = { openCsv.launch(arrayOf("*/*")) },
                        )
                        DataActionRow(
                            icon = Icons.Rounded.Restore,
                            title = "Backup",
                            subtitle = "Full backup of measurements, profile and goals",
                            onClick = {
                                createBackup.launch("bodymetrics-backup-${LocalDate.now()}.json")
                            },
                        )
                        DataActionRow(
                            icon = Icons.Rounded.Download,
                            title = "Restore backup",
                            subtitle = "Merge a JSON backup into this device",
                            onClick = { openBackup.launch(arrayOf("application/json", "*/*")) },
                        )
                        DataActionRow(
                            icon = Icons.Rounded.Upload,
                            title = "Load demo data",
                            subtitle = "Add clearly labelled sample measurements",
                            onClick = viewModel::loadDemoData,
                        )
                    }
                }
            }

            item {
                SectionCard(title = "Danger zone") {
                    OutlinedButton(
                        onClick = { showClearConfirm = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.DeleteForever, contentDescription = null)
                        Text("Clear all data", modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }

            item {
                Text(
                    text = "BodyMetrics 0.1.0-beta · No accounts, no cloud, no ads, no telemetry.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    if (showHeightDialog) {
        HeightDialog(
            currentCm = state.profile.heightCm,
            onDismiss = { showHeightDialog = false },
            onSave = { cm ->
                viewModel.setHeight(cm)
                showHeightDialog = false
            },
        )
    }

    if (showDobPicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = state.profile.dateOfBirth
                ?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { showDobPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val date = pickerState.selectedDateMillis?.let {
                        Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                    }
                    viewModel.setDateOfBirth(date)
                    showDobPicker = false
                }) { Text("Save") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        viewModel.setDateOfBirth(null)
                        showDobPicker = false
                    }) { Text("Clear") }
                    TextButton(onClick = { showDobPicker = false }) { Text("Cancel") }
                }
            },
        ) { DatePicker(state = pickerState) }
    }

    if (showWeightGoalDialog) {
        WeightGoalDialog(
            currentKg = state.goals.targetWeightKg,
            unit = state.profile.unitSystem,
            onDismiss = { showWeightGoalDialog = false },
            onSave = { kg ->
                viewModel.saveWeightGoal(kg)
                showWeightGoalDialog = false
            },
        )
    }

    if (showGoalDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = state.goals.targetDate
                ?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { showGoalDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val date = pickerState.selectedDateMillis?.let {
                        Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                    }
                    viewModel.saveTargetDate(date)
                    showGoalDatePicker = false
                }) { Text("Save") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        viewModel.saveTargetDate(null)
                        showGoalDatePicker = false
                    }) { Text("Clear") }
                    TextButton(onClick = { showGoalDatePicker = false }) { Text("Cancel") }
                }
            },
        ) { DatePicker(state = pickerState) }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear all data?") },
            text = { Text("This permanently deletes every measurement, your profile and all goals from this device.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearAllData()
                    showClearConfirm = false
                }) { Text("Delete everything") }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun SettingRow(
    label: String,
    value: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column {
            Text(label, style = MaterialTheme.typography.titleSmall)
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(onClick = onAction) { Text(actionLabel) }
    }
}

@Composable
private fun DataActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(onClick = onClick) { Text("Go") }
    }
}

@Composable
private fun WeightGoalDialog(
    currentKg: Double?,
    unit: UnitSystem,
    onDismiss: () -> Unit,
    onSave: (Double?) -> Unit,
) {
    var text by remember {
        mutableStateOf(
            currentKg?.let { String.format(Locale.US, "%.1f", Units.weight(it, unit)) } ?: "",
        )
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Target weight") },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Target") },
                    suffix = { Text(Units.weightUnitLabel(unit)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                Text(
                    text = "Leave empty and save to remove the goal.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val value = text.trim().replace(',', '.').toDoubleOrNull()
                onSave(value?.takeIf { it > 0 }?.let { Units.weightFromDisplay(it, unit) })
            }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun HeightDialog(
    currentCm: Double?,
    onDismiss: () -> Unit,
    onSave: (Double?) -> Unit,
) {
    var text by remember {
        mutableStateOf(currentCm?.let { String.format(Locale.US, "%.1f", it) } ?: "")
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Your height") },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Height") },
                    suffix = { Text("cm") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                Text(
                    text = "Height is required for BMI and FFMI.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val value = text.trim().replace(',', '.').toDoubleOrNull()
                onSave(value?.takeIf { it > 0 })
            }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

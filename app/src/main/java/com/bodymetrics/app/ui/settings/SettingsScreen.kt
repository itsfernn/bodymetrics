package com.bodymetrics.app.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bodymetrics.app.BuildConfig
import com.bodymetrics.app.domain.model.Goals
import com.bodymetrics.app.domain.model.ReferenceSex
import com.bodymetrics.app.domain.model.ThemeMode
import com.bodymetrics.app.domain.model.UnitSystem
import com.bodymetrics.app.domain.model.UserProfile
import com.bodymetrics.app.domain.model.WeekStart
import com.bodymetrics.app.ui.AppViewModelProvider
import com.bodymetrics.app.ui.components.AppDatePickerDialog
import com.bodymetrics.app.ble.BleConnectionState
import com.bodymetrics.app.ui.components.SectionCard
import com.bodymetrics.app.ui.components.TopFadeScrim
import com.bodymetrics.app.util.Units
import java.time.LocalDate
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
        contentWindowInsets = WindowInsets(0),
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                )
            }

            item {
                ProfileSection(
                    profile = state.profile,
                    onEditHeight = { showHeightDialog = true },
                    onEditDob = { showDobPicker = true },
                    onSetReferenceSex = viewModel::setReferenceSex,
                )
            }

            item {
                PreferencesSection(
                    profile = state.profile,
                    onSetUnitSystem = viewModel::setUnitSystem,
                    onSetWeekStart = viewModel::setWeekStart,
                    onSetThemeMode = viewModel::setThemeMode,
                    onSetDynamicColor = viewModel::setDynamicColor,
                    onSetUseAdjustedFfmi = viewModel::setUseAdjustedFfmi,
                )
            }

            item {
                GoalSection(
                    goals = state.goals,
                    unit = state.profile.unitSystem,
                    onEditWeight = { showWeightGoalDialog = true },
                    onEditDate = { showGoalDatePicker = true },
                )
            }

            item {
                DataSection(
                    bleConnection = state.bleConnection,
                    bleDeviceName = state.bleDeviceName,
                    onOpenBleScale = onOpenBleScale,
                    onExportCsv = { createCsv.launch("bodymetrics-export-${LocalDate.now()}.csv") },
                    onImportCsv = { openCsv.launch(arrayOf("*/*")) },
                    onBackup = { createBackup.launch("bodymetrics-backup-${LocalDate.now()}.json") },
                    onRestore = { openBackup.launch(arrayOf("application/json", "*/*")) },
                    onLoadDemo = viewModel::loadDemoData,
                )
            }

            item {
                DangerZoneSection(onClearData = { showClearConfirm = true })
            }

            item {
                Text(
                    text = "BodyMetrics ${BuildConfig.VERSION_NAME} · No accounts, no cloud, no ads, no telemetry.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        TopFadeScrim()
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
        AppDatePickerDialog(
            initialDate = state.profile.dateOfBirth,
            weekStart = state.profile.weekStart,
            onDismiss = { showDobPicker = false },
            onConfirm = { picked ->
                viewModel.setDateOfBirth(picked)
                showDobPicker = false
            },
            onClear = {
                viewModel.setDateOfBirth(null)
                showDobPicker = false
            },
        )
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
        AppDatePickerDialog(
            initialDate = state.goals.targetDate,
            weekStart = state.profile.weekStart,
            onDismiss = { showGoalDatePicker = false },
            onConfirm = { picked ->
                viewModel.saveTargetDate(picked)
                showGoalDatePicker = false
            },
            onClear = {
                viewModel.saveTargetDate(null)
                showGoalDatePicker = false
            },
        )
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
private fun ProfileSection(
    profile: UserProfile,
    onEditHeight: () -> Unit,
    onEditDob: () -> Unit,
    onSetReferenceSex: (ReferenceSex?) -> Unit,
) {
    SectionCard(title = "Profile") {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SettingRow(
                label = "Height",
                value = Units.heightDisplay(profile.heightCm, profile.unitSystem) ?: "Not set",
                actionLabel = "Edit",
                onAction = onEditHeight,
            )
            SettingRow(
                label = "Date of birth",
                value = profile.dateOfBirth?.let { Units.dateDisplay(it) } ?: "Not set",
                actionLabel = if (profile.dateOfBirth == null) "Set" else "Edit",
                onAction = onEditDob,
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Sex", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = profile.referenceSex == ReferenceSex.MALE,
                        onClick = { onSetReferenceSex(ReferenceSex.MALE) },
                        label = { Text("Male") },
                    )
                    FilterChip(
                        selected = profile.referenceSex == ReferenceSex.FEMALE,
                        onClick = { onSetReferenceSex(ReferenceSex.FEMALE) },
                        label = { Text("Female") },
                    )
                    FilterChip(
                        selected = profile.referenceSex == null,
                        onClick = { onSetReferenceSex(null) },
                        label = { Text("Not set") },
                    )
                }
            }
        }
    }
}

@Composable
private fun PreferencesSection(
    profile: UserProfile,
    onSetUnitSystem: (UnitSystem) -> Unit,
    onSetWeekStart: (WeekStart) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetDynamicColor: (Boolean) -> Unit,
    onSetUseAdjustedFfmi: (Boolean) -> Unit,
) {
    SectionCard(title = "Preferences") {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Preferred units", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = profile.unitSystem == UnitSystem.METRIC,
                        onClick = { onSetUnitSystem(UnitSystem.METRIC) },
                        label = { Text("kg / cm") },
                    )
                    FilterChip(
                        selected = profile.unitSystem == UnitSystem.IMPERIAL,
                        onClick = { onSetUnitSystem(UnitSystem.IMPERIAL) },
                        label = { Text("lb / ft") },
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("First day of week", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = profile.weekStart == WeekStart.MONDAY,
                        onClick = { onSetWeekStart(WeekStart.MONDAY) },
                        label = { Text("Monday") },
                    )
                    FilterChip(
                        selected = profile.weekStart == WeekStart.SUNDAY,
                        onClick = { onSetWeekStart(WeekStart.SUNDAY) },
                        label = { Text("Sunday") },
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Theme", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = profile.themeMode == ThemeMode.SYSTEM,
                        onClick = { onSetThemeMode(ThemeMode.SYSTEM) },
                        label = { Text("System") },
                    )
                    FilterChip(
                        selected = profile.themeMode == ThemeMode.LIGHT,
                        onClick = { onSetThemeMode(ThemeMode.LIGHT) },
                        label = { Text("Light") },
                    )
                    FilterChip(
                        selected = profile.themeMode == ThemeMode.DARK,
                        onClick = { onSetThemeMode(ThemeMode.DARK) },
                        label = { Text("Dark") },
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Material You colors", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "Use wallpaper-based colors (Android 12+).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = profile.dynamicColor, onCheckedChange = onSetDynamicColor)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Height-adjusted FFMI", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "Normalize FFMI to 1.80 m (Kouri).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = profile.useAdjustedFfmi,
                    onCheckedChange = onSetUseAdjustedFfmi,
                )
            }
        }
    }
}

@Composable
private fun GoalSection(
    goals: Goals,
    unit: UnitSystem,
    onEditWeight: () -> Unit,
    onEditDate: () -> Unit,
) {
    SectionCard(title = "Goal") {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SettingRow(
                label = "Target weight",
                value = goals.targetWeightKg?.let { Units.weightDisplay(it, unit) } ?: "Not set",
                actionLabel = if (goals.targetWeightKg == null) "Set" else "Edit",
                onAction = onEditWeight,
            )
            SettingRow(
                label = "Target date",
                value = goals.targetDate?.let { Units.dateDisplay(it) } ?: "Not set",
                actionLabel = if (goals.targetDate == null) "Set" else "Edit",
                onAction = onEditDate,
            )
        }
    }
}

@Composable
private fun DataSection(
    bleConnection: BleConnectionState,
    bleDeviceName: String?,
    onOpenBleScale: () -> Unit,
    onExportCsv: () -> Unit,
    onImportCsv: () -> Unit,
    onBackup: () -> Unit,
    onRestore: () -> Unit,
    onLoadDemo: () -> Unit,
) {
    val connected = bleConnection == BleConnectionState.CONNECTED
    SectionCard(title = "Data") {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            DataActionRow(
                icon = if (connected) Icons.Rounded.BluetoothConnected else Icons.Rounded.Bluetooth,
                title = if (connected) "RENPHO scale connected" else "Connect RENPHO scale",
                subtitle = when (bleConnection) {
                    BleConnectionState.CONNECTED ->
                        (bleDeviceName ?: "Scale") + " · step on the scale"
                    BleConnectionState.CONNECTING -> "Connecting to saved scale…"
                    BleConnectionState.SCANNING -> "Scanning for nearby scales…"
                    BleConnectionState.IDLE ->
                        bleDeviceName?.let { "Paired · $it" }
                            ?: "Scan for a Bluetooth scale (ES-CS20M)"
                },
                connected = connected,
                onClick = onOpenBleScale,
            )
            DataActionRow(
                icon = Icons.Rounded.Upload,
                title = "Export CSV",
                subtitle = "Save all measurements as a spreadsheet",
                onClick = onExportCsv,
            )
            DataActionRow(
                icon = Icons.Rounded.Download,
                title = "Import CSV",
                subtitle = "Add measurements from a CSV file",
                onClick = onImportCsv,
            )
            DataActionRow(
                icon = Icons.Rounded.Restore,
                title = "Backup",
                subtitle = "Full backup of measurements, profile and goals",
                onClick = onBackup,
            )
            DataActionRow(
                icon = Icons.Rounded.Download,
                title = "Restore backup",
                subtitle = "Merge a JSON backup into this device",
                onClick = onRestore,
            )
            DataActionRow(
                icon = Icons.Rounded.Upload,
                title = "Load demo data",
                subtitle = "Add clearly labelled sample measurements",
                onClick = onLoadDemo,
            )
        }
    }
}

@Composable
private fun DangerZoneSection(onClearData: () -> Unit) {
    SectionCard(title = "Danger zone") {
        OutlinedButton(
            onClick = onClearData,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Rounded.DeleteForever, contentDescription = null)
            Text("Clear all data", modifier = Modifier.padding(start = 8.dp))
        }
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
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    connected: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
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
                color = if (connected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
        if (connected) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "Connected",
                tint = MaterialTheme.colorScheme.primary,
            )
        }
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

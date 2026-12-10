package com.bodymetrics.app.ui.goals

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.draw.clip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bodymetrics.app.domain.model.UnitSystem
import com.bodymetrics.app.ui.AppViewModelProvider
import com.bodymetrics.app.ui.theme.FatAccent
import com.bodymetrics.app.ui.theme.FfmiAccent
import com.bodymetrics.app.ui.theme.WeightAccent
import com.bodymetrics.app.util.Units
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

private enum class GoalType(
    val title: String,
    val unitHint: String,
) {
    WEIGHT("Target weight", "kg"),
    BODY_FAT("Target body fat", "%"),
    FFMI("Target FFMI", ""),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoalsScreen(
    viewModel: GoalsViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val unit = state.profile.unitSystem

    var editing by remember { mutableStateOf<GoalType?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column {
                Text(
                    text = "Progress without predictions",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "Goals",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        item {
            GoalCard(
                title = GoalType.WEIGHT.title,
                current = state.latestWeight?.let { Units.weightDisplay(it, unit) } ?: "—",
                target = state.goals.targetWeightKg?.let { Units.weightDisplay(it, unit) },
                remaining = remainingWeight(state.weightProgress, unit),
                progress = state.weightProgress?.progressFraction,
                reached = state.weightProgress?.reached == true,
                accent = WeightAccent,
                onSet = { editing = GoalType.WEIGHT },
                onRemove = { viewModel.saveWeightGoal(null) },
            )
        }

        item {
            GoalCard(
                title = GoalType.BODY_FAT.title,
                current = Units.percentDisplay(state.latestBodyFat),
                target = state.goals.targetBodyFatPercent?.let { Units.percentDisplay(it) },
                remaining = remainingPercent(state.bodyFatProgress),
                progress = state.bodyFatProgress?.progressFraction,
                reached = state.bodyFatProgress?.reached == true,
                accent = FatAccent,
                onSet = { editing = GoalType.BODY_FAT },
                onRemove = { viewModel.saveBodyFatGoal(null) },
            )
        }

        item {
            GoalCard(
                title = GoalType.FFMI.title,
                current = Units.numberDisplay(state.latestFfmi, 1),
                target = state.goals.targetFfmi?.let { Units.numberDisplay(it, 1) },
                remaining = remainingFfmi(state.ffmiProgress),
                progress = state.ffmiProgress?.progressFraction,
                reached = state.ffmiProgress?.reached == true,
                accent = FfmiAccent,
                onSet = { editing = GoalType.FFMI },
                onRemove = { viewModel.saveFfmiGoal(null) },
            )
        }

        if (state.goals.targetWeightKg != null) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Goal date", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = state.goals.targetDate?.let {
                                    Units.dateDisplay(it)
                                } ?: "Not set — add a date to project a pace line",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (state.goals.targetDate != null) {
                            TextButton(onClick = { viewModel.saveTargetDate(null) }) {
                                Text("Clear")
                            }
                        }
                        TextButton(onClick = { showDatePicker = true }) {
                            Text(if (state.goals.targetDate == null) "Set" else "Change")
                        }
                    }
                }
            }
        }

        if (!state.profile.hasHeight) {
            item {
                Text(
                    text = "FFMI goals need your height. Set it in Settings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = state.goals.targetDate
                ?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val date = pickerState.selectedDateMillis?.let {
                        Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                    }
                    viewModel.saveTargetDate(date)
                    showDatePicker = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            },
        ) { DatePicker(state = pickerState) }
    }

    editing?.let { type ->
        GoalEditDialog(
            type = type,
            unit = unit,
            initial = when (type) {
                GoalType.WEIGHT -> state.goals.targetWeightKg?.let {
                    String.format(Locale.US, "%.1f", Units.weight(it, unit))
                }
                GoalType.BODY_FAT -> state.goals.targetBodyFatPercent?.let {
                    String.format(Locale.US, "%.1f", it)
                }
                GoalType.FFMI -> state.goals.targetFfmi?.let {
                    String.format(Locale.US, "%.1f", it)
                }
            },
            onDismiss = { editing = null },
            onSave = { raw ->
                val value = raw?.trim()?.replace(',', '.')?.toDoubleOrNull()
                when (type) {
                    GoalType.WEIGHT -> viewModel.saveWeightGoal(
                        value?.let { Units.weightFromDisplay(it, unit) },
                    )
                    GoalType.BODY_FAT -> viewModel.saveBodyFatGoal(value)
                    GoalType.FFMI -> viewModel.saveFfmiGoal(value)
                }
                editing = null
            },
        )
    }
}

@Composable
private fun GoalCard(
    title: String,
    current: String,
    target: String?,
    remaining: String?,
    progress: Float?,
    reached: Boolean,
    accent: Color,
    onSet: () -> Unit,
    onRemove: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                if (target != null) {
                    Text(
                        text = "Target $target",
                        style = MaterialTheme.typography.labelLarge,
                        color = accent,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                Column {
                    Text(
                        text = "CURRENT",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = current,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                if (remaining != null) {
                    Column {
                        Text(
                            text = "TO GO",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = remaining,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
            if (target != null) {
                if (progress != null) {
                    val fraction = if (reached) 1f else progress.coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(MaterialTheme.shapes.small)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction)
                                .fillMaxHeight()
                                .background(accent),
                        )
                    }
                    Text(
                        text = if (reached) "Goal reached" else "${(progress * 100).toInt()}% of the way from your first log to the target",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (reached) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        text = "Log more measurements to show progress.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onSet) { Text("Edit") }
                    TextButton(onClick = onRemove) { Text("Remove") }
                }
            } else {
                OutlinedButton(onClick = onSet) { Text("Set goal") }
            }
        }
    }
}

@Composable
private fun GoalEditDialog(
    type: GoalType,
    unit: UnitSystem,
    initial: String?,
    onDismiss: () -> Unit,
    onSave: (String?) -> Unit,
) {
    var text by remember { mutableStateOf(initial.orEmpty()) }
    val hint = when (type) {
        GoalType.WEIGHT -> Units.weightUnitLabel(unit)
        GoalType.BODY_FAT -> "%"
        GoalType.FFMI -> "FFMI"
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(type.title) },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Target value") },
                    suffix = { Text(hint) },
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
            TextButton(onClick = { onSave(text.ifBlank { null }) }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

private fun remainingWeight(p: GoalProgress?, unit: UnitSystem): String? {
    if (p == null) return null
    val current = p.current ?: return null
    return Units.weightDisplay(kotlin.math.abs(p.target - current), unit)
}

private fun remainingPercent(p: GoalProgress?): String? {
    if (p == null) return null
    val current = p.current ?: return null
    return Units.percentDisplay(kotlin.math.abs(p.target - current))
}

private fun remainingFfmi(p: GoalProgress?): String? {
    if (p == null) return null
    val current = p.current ?: return null
    return Units.numberDisplay(kotlin.math.abs(p.target - current), 1)
}

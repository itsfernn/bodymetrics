package com.bodymetrics.app.ui.dashboard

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bodymetrics.app.domain.model.MeasurementSource
import com.bodymetrics.app.domain.model.UnitSystem
import com.bodymetrics.app.domain.calc.ReferenceRanges
import com.bodymetrics.app.ui.AppViewModelProvider
import com.bodymetrics.app.ui.components.MetricScaleRow
import com.bodymetrics.app.ui.components.SectionCard
import com.bodymetrics.app.ui.components.TrendBadge
import com.bodymetrics.app.ui.components.WeightTrendChart
import com.bodymetrics.app.ui.theme.LeanAccent
import com.bodymetrics.app.ui.theme.WeightAccent
import com.bodymetrics.app.util.Units
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun DashboardScreen(
    onAddMeasurement: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: DashboardViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val profile = state.profile
    val unit = profile.unitSystem

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column {
                Text(
                    text = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM")),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "Overview",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        if (state.hasDemoData) {
            item {
                DemoDataBanner(onOpenSettings = onOpenSettings)
            }
        }

        if (state.isEmpty) {
            item {
                EmptyDashboard(onAddMeasurement = onAddMeasurement, onLoadDemo = viewModel::loadDemoData)
            }
        } else {
            item {
                SectionCard(title = "Weight trend") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ChartRange.entries) { range ->
                            FilterChip(
                                selected = state.chartRange == range,
                                onClick = { viewModel.setChartRange(range) },
                                label = { Text(range.label()) },
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    WeightTrendChart(
                        points = state.chartPoints,
                        unit = unit,
                        lineColor = WeightAccent,
                        rollingColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        goalWeightKg = state.goals.targetWeightKg,
                        goalDate = state.goals.targetDate,
                    )
                }
            }

            item {
                CompositionRangesCard(
                    bmi = state.latestBmi,
                    bodyFat = state.latestBodyFat,
                    ffmi = state.latestFfmi,
                    sex = profile.referenceSex,
                    hasHeight = state.hasHeight,
                    goalTargetKg = state.weightGoalTargetKg,
                    goalCurrentKg = state.weightGoalCurrentKg,
                    goalProgress = state.weightGoalProgress,
                    goalReached = state.weightGoalReached,
                    unit = unit,
                )
            }

            if (!state.hasHeight) {
                item {
                    HeightWarningCard(onOpenSettings = onOpenSettings)
                }
            }

            state.latest?.let { latest ->
                if (latest.source != MeasurementSource.MANUAL) {
                    item {
                        Text(
                            text = "Latest entry source: ${sourceLabel(latest.source)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeeklySummaryCard(state: DashboardUiState, unit: UnitSystem) {
    SectionCard(
        title = "This week",
        subtitle = "Averages from this week",
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "WEEKLY AVERAGE WEIGHT",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = Units.weightDisplayOrDash(state.latestWeight, unit),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = WeightAccent,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "7-DAY CHANGE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (state.change7Days != null) {
                    TrendBadge(delta = state.change7Days) { Units.weightDisplay(it, unit) }
                } else {
                    Text(text = "—", style = MaterialTheme.typography.titleMedium)
                }
                Text(
                    text = "vs. 7 days ago",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MiniStat(
                label = "Lean mass",
                value = Units.weightDisplayOrDash(state.latestLeanMass, unit),
                modifier = Modifier.weight(1f),
                accent = LeanAccent,
            )
            if (state.latestMuscleMass != null) {
                MiniStat(
                    label = "Muscle mass",
                    value = Units.weightDisplay(state.latestMuscleMass, unit),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun WeightGoalProgress(
    currentKg: Double,
    targetKg: Double,
    progress: Float?,
    reached: Boolean,
    unit: UnitSystem,
) {
    val fraction = if (reached) 1f else (progress ?: 0f).coerceIn(0f, 1f)
    val remaining = kotlin.math.abs(targetKg - currentKg)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Weight goal", style = MaterialTheme.typography.titleSmall)
            Text(
                text = "Target ${Units.weightDisplay(targetKg, unit)}",
                style = MaterialTheme.typography.labelLarge,
                color = WeightAccent,
            )
        }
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
                    .background(WeightAccent),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = if (reached) "Goal reached" else "${(fraction * 100).toInt()}% of the way",
                style = MaterialTheme.typography.bodySmall,
                color = if (reached) WeightAccent else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!reached) {
                Text(
                    text = "${Units.weightDisplay(remaining, unit)} to go",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun MiniStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accent: androidx.compose.ui.graphics.Color? = null,
) {
    Column(modifier = modifier) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = accent ?: MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun CompositionRangesCard(
    bmi: Double?,
    bodyFat: Double?,
    ffmi: Double?,
    sex: com.bodymetrics.app.domain.model.ReferenceSex?,
    hasHeight: Boolean,
    goalTargetKg: Double?,
    goalCurrentKg: Double?,
    goalProgress: Float?,
    goalReached: Boolean,
    unit: UnitSystem,
) {
    SectionCard(
        title = "Body composition ranges",
        subtitle = "How your latest values compare.",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (goalTargetKg != null && goalCurrentKg != null) {
                WeightGoalProgress(
                    currentKg = goalCurrentKg,
                    targetKg = goalTargetKg,
                    progress = goalProgress,
                    reached = goalReached,
                    unit = unit,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
            MetricScaleRow(
                label = "BMI",
                valueText = Units.numberDisplay(bmi, 1),
                range = ReferenceRanges.bmi(bmi),
                unavailableHint = if (!hasHeight) {
                    "Add your height in Settings to calculate BMI."
                } else null,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            MetricScaleRow(
                label = "Body fat",
                valueText = Units.percentDisplay(bodyFat),
                range = ReferenceRanges.bodyFat(bodyFat, sex),
                unavailableHint = when {
                    bodyFat == null -> "Add body-fat percentage to a measurement to see this."
                    sex == null -> "Set a reference sex in Settings to see body-fat ranges."
                    else -> null
                },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            MetricScaleRow(
                label = "FFMI",
                valueText = Units.numberDisplay(ffmi, 1),
                range = ReferenceRanges.ffmi(ffmi, sex),
                unavailableHint = when {
                    !hasHeight -> "Add your height in Settings to calculate FFMI."
                    ffmi == null -> "Add body-fat percentage to a measurement to see FFMI."
                    sex == null -> "Set a reference sex in Settings to see FFMI ranges."
                    else -> null
                },
            )
        }
    }
}

@Composable
private fun DemoDataBanner(onOpenSettings: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
        ),
        shape = MaterialTheme.shapes.large,
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
            )
            Column(modifier = Modifier.padding(start = 12.dp).weight(1f)) {
                Text(
                    text = "Demo data is shown",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
                Text(
                    text = "These entries are labelled sample data. Clear them in Settings once you start logging.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
            }
            TextButton(onClick = onOpenSettings) {
                Text("Settings")
            }
        }
    }
}

@Composable
private fun HeightWarningCard(onOpenSettings: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
        ),
        shape = MaterialTheme.shapes.large,
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Column(modifier = Modifier.padding(start = 12.dp).weight(1f)) {
                Text(
                    text = "Add your height",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Text(
                    text = "Height is needed to calculate BMI and FFMI.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            TextButton(onClick = onOpenSettings) {
                Text("Set")
            }
        }
    }
}

@Composable
private fun EmptyDashboard(onAddMeasurement: () -> Unit, onLoadDemo: () -> Unit) {
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier.size(64.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.OpenInNew,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(40.dp),
                )
            }
            Text(
                text = "Track your first measurement",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(top = 12.dp),
            )
            Text(
                text = "Log weight, body-fat percentage and muscle mass manually. Your data stays on this device.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
            Button(
                onClick = onAddMeasurement,
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            ) {
                Text("Add measurement")
            }
            OutlinedButton(
                onClick = onLoadDemo,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            ) {
                Text("Load demo data")
            }
        }
    }
}

private fun ChartRange.label(): String = when (this) {
    ChartRange.DAYS_7 -> "7D"
    ChartRange.DAYS_30 -> "30D"
    ChartRange.DAYS_90 -> "90D"
    ChartRange.YEAR_1 -> "1Y"
    ChartRange.ALL -> "All"
}

private fun sourceLabel(source: MeasurementSource): String = when (source) {
    MeasurementSource.MANUAL -> "Manual"
    MeasurementSource.RENPHO -> "RENPHO scale"
    MeasurementSource.OTHER_BLE_SCALE -> "Bluetooth scale"
    MeasurementSource.CSV_IMPORT -> "CSV import"
    MeasurementSource.DEMO -> "Demo data"
}

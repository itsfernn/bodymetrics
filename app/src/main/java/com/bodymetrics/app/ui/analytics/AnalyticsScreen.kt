package com.bodymetrics.app.ui.analytics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bodymetrics.app.ui.AppViewModelProvider
import com.bodymetrics.app.ui.components.BarDatum
import com.bodymetrics.app.ui.components.MultiTrendChart
import com.bodymetrics.app.ui.components.SectionCard
import com.bodymetrics.app.ui.components.SimpleTrendChart
import com.bodymetrics.app.ui.components.TrendBadge
import com.bodymetrics.app.ui.components.TrendPoint
import com.bodymetrics.app.ui.components.TrendSeries
import com.bodymetrics.app.ui.theme.FatAccent
import com.bodymetrics.app.ui.theme.LeanAccent
import com.bodymetrics.app.ui.theme.WeightAccent
import com.bodymetrics.app.util.Units
import java.time.format.DateTimeFormatter

@Composable
fun AnalyticsScreen(
    viewModel: AnalyticsViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val unit = state.profile.unitSystem

    var showWeekly by rememberSaveable { mutableStateOf(true) }

    val weekly = state.weeks.takeLast(10)
    val monthly = state.months.takeLast(12)
    val labels = if (showWeekly) {
        weekly.map { it.weekStart.format(DateTimeFormatter.ofPattern("d MMM")) }
    } else {
        monthly.map { it.month.format(DateTimeFormatter.ofPattern("MMM")) }
    }
    val weightValues = if (showWeekly) weekly.map { it.avgWeightKg } else monthly.map { it.avgWeightKg }
    val leanValues = if (showWeekly) weekly.map { it.avgLeanMassKg } else monthly.map { it.avgLeanBodyMassKg }
    val muscleValues = if (showWeekly) weekly.map { it.avgMuscleMassKg } else monthly.map { it.avgMuscleMassKg }
    val bodyFatValues = if (showWeekly) weekly.map { it.avgBodyFat } else monthly.map { it.avgBodyFatPercent }

    fun trendSeries(label: String, color: Color, values: List<Double?>): TrendSeries {
        val points = values.mapIndexedNotNull { i, v -> v?.let { TrendPoint(i, it) } }
        val last = values.lastOrNull { it != null }
        return TrendSeries(label, color, points, last?.let { Units.weightDisplay(it, unit) })
    }

    val compositionSeries = listOf(
        trendSeries("Weight", WeightAccent, weightValues),
        trendSeries("Lean mass", LeanAccent, leanValues),
        trendSeries("Muscle mass", Color(0xFF9C6ADE), muscleValues),
    )
    val bodyFatPoints = bodyFatValues.mapIndexedNotNull { i, v ->
        v?.let {
            BarDatum(
                label = labels.getOrElse(i) { "" },
                value = it,
                display = String.format(java.util.Locale.US, "%.1f", it),
            )
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column {
                Text(
                    text = "Trends & averages",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "Analytics",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        item {
            SectionCard(
                title = "This week",
                subtitle = "Calendar weeks per your settings",
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "AVG WEIGHT",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = Units.weightDisplayOrDash(state.currentWeekAverage, unit),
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
                        val change7 = state.change7Days
                            if (change7 != null) {
                                TrendBadge(delta = change7) { Units.weightDisplay(it, unit) }
                        } else {
                            Text("—", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = "vs 7 days ago",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "PREVIOUS WEEK",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = Units.weightDisplayOrDash(state.previousWeekAverage, unit),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "WEEKLY CHANGE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        val weeklyChange = state.weeklyChange
                            if (weeklyChange != null) {
                                TrendBadge(delta = weeklyChange) { Units.weightDisplay(it, unit) }
                        } else {
                            Text("—", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
        }

        item {
            SectionCard(title = "This month", subtitle = "Calendar months") {
                Row(verticalAlignment = Alignment.Bottom) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "MONTH TO DATE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = Units.weightDisplayOrDash(state.monthToDateAverage, unit),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = WeightAccent,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "VS LAST MONTH",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        val monthlyChange = state.monthlyChange
                            if (monthlyChange != null) {
                                TrendBadge(delta = monthlyChange) { Units.weightDisplay(it, unit) }
                        } else {
                            Text("—", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = "change vs last month",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(12.dp))
                Column {
                    Text(
                        text = "LAST MONTH",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = Units.weightDisplayOrDash(state.lastMonthAverage, unit),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = showWeekly,
                    onClick = { showWeekly = true },
                    label = { Text("Weekly") },
                )
                FilterChip(
                    selected = !showWeekly,
                    onClick = { showWeekly = false },
                    label = { Text("Monthly") },
                )
            }
        }

        item {
            SectionCard(
                title = if (showWeekly) "Weekly composition" else "Monthly composition",
                subtitle = "Weight, lean mass and muscle mass (kg)",
            ) {
                MultiTrendChart(series = compositionSeries, labels = labels)
            }
        }

        item {
            SectionCard(
                title = if (showWeekly) "Weekly average body fat" else "Monthly average body fat",
                subtitle = "Only periods with body-fat data",
            ) {
                SimpleTrendChart(points = bodyFatPoints, color = FatAccent)
            }
        }

        item {
            val first = state.weeks.firstOrNull { it.avgWeightKg != null }
            val last = state.weeks.lastOrNull { it.avgWeightKg != null }
            val overall = if (first != null && last != null && first != last) {
                last.avgWeightKg?.let { l -> first.avgWeightKg?.let { f -> l - f } }
            } else null
            SectionCard(title = "Long-term trend") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (overall != null) {
                            "Weight has changed by ${formatDelta(overall, unit)} across ${state.weeks.size} tracked weeks."
                        } else {
                            "Add at least two weeks of measurements to see a long-term trend."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (first != null && last != null) {
                        Text(
                            text = "From ${Units.weightDisplay(first.avgWeightKg ?: 0.0, unit)} to ${Units.weightDisplay(last.avgWeightKg ?: 0.0, unit)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

private fun formatDelta(delta: Double?, unit: com.bodymetrics.app.domain.model.UnitSystem): String {
    if (delta == null) return "—"
    val sign = if (delta > 0) "+" else ""
    return sign + Units.weightDisplay(delta, unit)
}

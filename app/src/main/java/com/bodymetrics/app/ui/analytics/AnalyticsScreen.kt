package com.bodymetrics.app.ui.analytics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import com.bodymetrics.app.domain.model.UnitSystem
import com.bodymetrics.app.ui.AppViewModelProvider
import com.bodymetrics.app.ui.components.BarDatum
import com.bodymetrics.app.ui.components.MultiTrendChart
import com.bodymetrics.app.ui.components.SectionCard
import com.bodymetrics.app.ui.components.SimpleTrendChart
import com.bodymetrics.app.ui.components.TopFadeScrim
import com.bodymetrics.app.ui.components.TrendBadge
import com.bodymetrics.app.ui.components.TrendPoint
import com.bodymetrics.app.ui.components.TrendSeries
import com.bodymetrics.app.ui.theme.adaptiveChartColors
import com.bodymetrics.app.ui.theme.withAdaptiveHue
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
        weekly.map { it.weekStart.format(WeekLabelFormatter) }
    } else {
        monthly.map { it.month.format(MonthLabelFormatter) }
    }
    val weightValues = if (showWeekly) weekly.map { it.avgWeightKg } else monthly.map { it.avgWeightKg }
    val leanValues = if (showWeekly) weekly.map { it.avgLeanMassKg } else monthly.map { it.avgLeanBodyMassKg }
    val muscleValues = if (showWeekly) weekly.map { it.avgMuscleMassKg } else monthly.map { it.avgMuscleMassKg }
    val bodyFatValues = if (showWeekly) weekly.map { it.avgBodyFat } else monthly.map { it.avgBodyFatPercent }
    val bmiValues = if (showWeekly) weekly.map { it.avgBmi } else monthly.map { it.avgBmi }
    val ffmiValues = if (showWeekly) {
        weekly.map { it.avgFfmi }
    } else {
        monthly.map { if (state.profile.useAdjustedFfmi) it.avgAdjustedFfmi else it.avgFfmi }
    }

    fun trendSeries(label: String, color: Color, values: List<Double?>): TrendSeries {
        val points = values.mapIndexedNotNull { i, v -> v?.let { TrendPoint(i, it) } }
        val last = values.lastOrNull { it != null }
        return TrendSeries(label, color, points, last?.let { Units.weightDisplay(it, unit) })
    }

    val chartColors = adaptiveChartColors(MaterialTheme.colorScheme.primary, 4)
    val weightColor = chartColors[0]
    val leanColor = chartColors[1]
    val muscleColor = chartColors[2]
    val bodyFatColor = chartColors[3]
    val bmiColor = MaterialTheme.colorScheme.primary.withAdaptiveHue(200f)
    val ffmiColor = MaterialTheme.colorScheme.primary.withAdaptiveHue(280f)

    val compositionSeries = listOf(
        trendSeries("Weight", weightColor, weightValues),
        trendSeries("Lean mass", leanColor, leanValues),
        trendSeries("Muscle mass", muscleColor, muscleValues),
    )

    fun simplePoints(values: List<Double?>, suffix: String = ""): List<BarDatum> =
        values.mapIndexedNotNull { i, v ->
            v?.let {
                BarDatum(
                    label = labels.getOrElse(i) { "" },
                    value = it,
                    display = "${Units.formatNumber(it)}$suffix",
                )
            }
        }

    val bodyFatPoints = simplePoints(bodyFatValues, "%")
    val bmiPoints = simplePoints(bmiValues)
    val ffmiPoints = simplePoints(ffmiValues)

    Box(modifier = Modifier.fillMaxSize()) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text(
                text = "Analytics",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = showWeekly,
                    onClick = { showWeekly = true },
                    label = { Text("Weeks") },
                )
                FilterChip(
                    selected = !showWeekly,
                    onClick = { showWeekly = false },
                    label = { Text("Months") },
                )
            }
        }

        item {
            if (showWeekly) {
                WeekSummaryCard(state = state, unit = unit)
            } else {
                MonthSummaryCard(state = state, unit = unit)
            }
        }

        item {
            SectionCard(
                title = if (showWeekly) "Weekly composition" else "Monthly composition",
            ) {
                MultiTrendChart(
                    series = compositionSeries,
                    labels = labels,
                    valueFormatter = { Units.formatWeightShort(it, unit) },
                )
            }
        }

        item {
            SectionCard(
                title = if (showWeekly) "Weekly average body fat" else "Monthly average body fat",
            ) {
                SimpleTrendChart(
                    points = bodyFatPoints,
                    color = bodyFatColor,
                    latestDisplay = bodyFatValues.lastOrNull { it != null }
                        ?.let { "Body fat ${Units.percentDisplay(it)}" },
                )
            }
        }

        item {
            SectionCard(
                title = if (showWeekly) "Weekly average BMI" else "Monthly average BMI",
            ) {
                SimpleTrendChart(
                    points = bmiPoints,
                    color = bmiColor,
                    latestDisplay = bmiValues.lastOrNull { it != null }
                        ?.let { "BMI ${Units.numberDisplay(it, 1)}" },
                )
            }
        }

        item {
            val name = if (state.profile.useAdjustedFfmi) "adjusted FFMI" else "FFMI"
            val displayName = if (state.profile.useAdjustedFfmi) "Adjusted FFMI" else "FFMI"
            SectionCard(
                title = if (showWeekly) "Weekly average $name" else "Monthly average $name",
            ) {
                SimpleTrendChart(
                    points = ffmiPoints,
                    color = ffmiColor,
                    latestDisplay = ffmiValues.lastOrNull { it != null }
                        ?.let { "$displayName ${Units.numberDisplay(it, 1)}" },
                )
            }
        }
    }
    TopFadeScrim()
    }
}

@Composable
private fun WeekSummaryCard(state: AnalyticsUiState, unit: UnitSystem) {
    SectionCard(title = "This week") {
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
                    color = MaterialTheme.colorScheme.primary,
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

@Composable
private fun MonthSummaryCard(state: AnalyticsUiState, unit: UnitSystem) {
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
                    color = MaterialTheme.colorScheme.primary,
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

private val WeekLabelFormatter = DateTimeFormatter.ofPattern("d MMM")
private val MonthLabelFormatter = DateTimeFormatter.ofPattern("MMM")



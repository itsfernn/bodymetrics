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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bodymetrics.app.domain.model.AnalyticsMetric
import com.bodymetrics.app.domain.model.UnitSystem
import com.bodymetrics.app.ui.AppViewModelProvider
import com.bodymetrics.app.ui.components.BarDatum
import com.bodymetrics.app.ui.components.SectionCard
import com.bodymetrics.app.ui.components.SimpleTrendChart
import com.bodymetrics.app.ui.components.TopFadeScrim
import com.bodymetrics.app.ui.components.TrendBadge
import com.bodymetrics.app.ui.theme.adaptiveChartColors
import com.bodymetrics.app.util.Units
import java.time.format.DateTimeFormatter

@Composable
fun AnalyticsScreen(
    viewModel: AnalyticsViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val unit = state.profile.unitSystem
    val visibleMetrics = state.profile.analyticsOrder
        .filter { it !in state.profile.analyticsHidden }

    var showWeekly by rememberSaveable { mutableStateOf(true) }
    var showCustomize by remember { mutableStateOf(false) }

    val weekly = state.weeks.takeLast(10)
    val monthly = state.months.takeLast(12)
    val labels = if (showWeekly) {
        weekly.map { it.weekStart.format(WeekLabelFormatter) }
    } else {
        monthly.map { it.month.format(MonthLabelFormatter) }
    }
    val metricColors = adaptiveChartColors(MaterialTheme.colorScheme.primary, AnalyticsMetric.entries.size)
    val ffmiTitle = if (state.profile.useAdjustedFfmi) "Adjusted FFMI" else "FFMI"

    fun valuesFor(metric: AnalyticsMetric): List<Double?> = when (metric) {
        AnalyticsMetric.WEIGHT ->
            if (showWeekly) weekly.map { it.avgWeightKg } else monthly.map { it.avgWeightKg }
        AnalyticsMetric.LEAN_MASS ->
            if (showWeekly) weekly.map { it.avgLeanMassKg } else monthly.map { it.avgLeanBodyMassKg }
        AnalyticsMetric.MUSCLE_MASS ->
            if (showWeekly) weekly.map { it.avgMuscleMassKg } else monthly.map { it.avgMuscleMassKg }
        AnalyticsMetric.BODY_FAT ->
            if (showWeekly) weekly.map { it.avgBodyFat } else monthly.map { it.avgBodyFatPercent }
        AnalyticsMetric.BMI ->
            if (showWeekly) weekly.map { it.avgBmi } else monthly.map { it.avgBmi }
        AnalyticsMetric.FFMI ->
            if (showWeekly) {
                weekly.map { it.avgFfmi }
            } else {
                monthly.map { if (state.profile.useAdjustedFfmi) it.avgAdjustedFfmi else it.avgFfmi }
            }
    }

    Box(modifier = Modifier.fillMaxSize()) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Analytics",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                )
                IconButton(onClick = { showCustomize = true }) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Customize analytics",
                    )
                }
            }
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

        if (visibleMetrics.isEmpty()) {
            item {
                SectionCard(title = "No metrics selected") {
                    Text(
                        text = "Use the tune button to choose which metrics to show.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            items(visibleMetrics, key = { it.name }) { metric ->
                val values = valuesFor(metric)
                MetricTrendCard(
                    title = if (metric == AnalyticsMetric.FFMI) ffmiTitle else metric.label(),
                    values = values,
                    labels = labels,
                    color = metricColors[metric.ordinal],
                    pointFormatter = when (metric) {
                        AnalyticsMetric.WEIGHT,
                        AnalyticsMetric.LEAN_MASS,
                        AnalyticsMetric.MUSCLE_MASS,
                        -> { value -> Units.formatWeightShort(value, unit) }

                        AnalyticsMetric.BODY_FAT -> { value -> "${Units.formatNumber(value)}%" }
                        AnalyticsMetric.BMI, AnalyticsMetric.FFMI -> { value -> Units.formatNumber(value) }
                    },
                    latestFormatter = when (metric) {
                        AnalyticsMetric.WEIGHT,
                        AnalyticsMetric.LEAN_MASS,
                        AnalyticsMetric.MUSCLE_MASS,
                        -> { value -> Units.weightDisplay(value, unit) }

                        AnalyticsMetric.BODY_FAT -> { value -> "Body fat ${Units.percentDisplay(value)}" }
                        AnalyticsMetric.BMI -> { value -> "BMI ${Units.numberDisplay(value, 1)}" }
                        AnalyticsMetric.FFMI -> { value -> "$ffmiTitle ${Units.numberDisplay(value, 1)}" }
                    },
                )
            }
        }
    }
    TopFadeScrim()
    }

    if (showCustomize) {
        AnalyticsCustomizeSheet(
            order = state.profile.analyticsOrder,
            hidden = state.profile.analyticsHidden,
            onSave = viewModel::saveAnalyticsLayout,
            onDismiss = { showCustomize = false },
        )
    }
}

@Composable
private fun MetricTrendCard(
    title: String,
    values: List<Double?>,
    labels: List<String>,
    color: Color,
    pointFormatter: (Double) -> String,
    latestFormatter: (Double) -> String,
) {
    val points = values.mapIndexedNotNull { i, value ->
        value?.let {
            BarDatum(
                label = labels.getOrElse(i) { "" },
                value = it,
                display = pointFormatter(it),
            )
        }
    }
    SectionCard(title = title) {
        SimpleTrendChart(
            points = points,
            color = color,
            latestDisplay = values.lastOrNull { it != null }?.let(latestFormatter),
        )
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



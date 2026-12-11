package com.bodymetrics.app.ui.analytics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.bodymetrics.app.domain.model.AnalyticsMetric
import sh.calvin.reorderable.ReorderableColumn

fun AnalyticsMetric.label(): String = when (this) {
    AnalyticsMetric.WEIGHT -> "Weight"
    AnalyticsMetric.LEAN_MASS -> "Lean mass"
    AnalyticsMetric.MUSCLE_MASS -> "Muscle mass"
    AnalyticsMetric.BODY_FAT -> "Body fat"
    AnalyticsMetric.BMI -> "BMI"
    AnalyticsMetric.FFMI -> "FFMI"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalyticsCustomizeSheet(
    order: List<AnalyticsMetric>,
    hidden: Set<AnalyticsMetric>,
    onSave: (List<AnalyticsMetric>, Set<AnalyticsMetric>) -> Unit,
    onDismiss: () -> Unit,
) {
    var draftOrder by remember { mutableStateOf(order) }
    var draftHidden by remember { mutableStateOf(hidden) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
        ) {
            Text("Customize analytics", style = MaterialTheme.typography.titleLarge)
            Text(
                text = "Drag to reorder. Unchecked metrics are hidden.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
            )
            ReorderableColumn(
                list = draftOrder,
                onSettle = { from, to ->
                    if (from != to) {
                        draftOrder = draftOrder.toMutableList().apply {
                            add(to, removeAt(from))
                        }
                        onSave(draftOrder, draftHidden)
                    }
                },
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.fillMaxWidth(),
            ) { _, metric, isDragging ->
                ListItem(
                    modifier = Modifier.fillMaxWidth(),
                    headlineContent = { Text(metric.label()) },
                    leadingContent = {
                        Checkbox(
                            checked = metric !in draftHidden,
                            onCheckedChange = { visible ->
                                draftHidden = if (visible) draftHidden - metric else draftHidden + metric
                                onSave(draftOrder, draftHidden)
                            },
                        )
                    },
                    trailingContent = {
                        IconButton(
                            onClick = {},
                            modifier = Modifier.draggableHandle(),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DragHandle,
                                contentDescription = "Reorder ${metric.label()}",
                            )
                        }
                    },
                    colors = ListItemDefaults.colors(
                        containerColor = if (isDragging) {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        } else {
                            Color.Transparent
                        },
                    ),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TextButton(
                    onClick = {
                        draftOrder = AnalyticsMetric.defaultOrder
                        draftHidden = emptySet()
                        onSave(AnalyticsMetric.defaultOrder, emptySet())
                    },
                ) { Text("Reset") }
                TextButton(onClick = onDismiss) { Text("Done") }
            }
        }
    }
}

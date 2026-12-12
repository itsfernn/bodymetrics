package com.bodymetrics.app.ui.entry

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingFlat
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bodymetrics.app.domain.calc.MetricRange
import com.bodymetrics.app.domain.model.UnitSystem
import com.bodymetrics.app.ui.AppViewModelProvider
import com.bodymetrics.app.ui.components.AppDatePickerDialog
import com.bodymetrics.app.ui.components.toneColor
import com.bodymetrics.app.util.Units
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private val DateInputFormatter = DateTimeFormatter.ofPattern("d MMM yyyy")
private val TimeInputFormatter = DateTimeFormatter.ofPattern("HH:mm")

private enum class EntryField { WEIGHT, BODY_FAT, MUSCLE_MASS }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntryScreen(
    onDone: () -> Unit,
    viewModel: EntryViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    // New entries open straight into the weight field with the keyboard up.
    var editingField by remember {
        mutableStateOf(if (state.isEditing) null else EntryField.WEIGHT)
    }

    LaunchedEffect(state.saveDone, state.deleted) {
        if (state.saveDone || state.deleted) onDone()
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0),
                title = {
                    Text(if (state.isEditing) "Edit measurement" else "Add measurement")
                },
                navigationIcon = {
                    IconButton(onClick = onDone) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (state.isEditing) {
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete")
                        }
                    }
                },
            )
        },
    ) { padding ->
        if (!state.loaded) {
            Spacer(Modifier.padding(padding).fillMaxSize())
            return@Scaffold
        }
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                HeroWeight(
                    date = state.form.date,
                    time = state.form.time,
                    weight = state.form.weight,
                    unit = state.unitSystem,
                    editing = editingField == EntryField.WEIGHT,
                    onBeginEdit = { editingField = EntryField.WEIGHT },
                    onDoneEditing = { editingField = null },
                    onPickDate = { showDatePicker = true },
                    onPickTime = { showTimePicker = true },
                    onValueChange = { value ->
                        viewModel.updateForm { it.copy(weight = value) }
                    },
                )

                MetricPills(
                    bmiRange = state.bmiRange,
                    ffmi = state.ffmi,
                    ffmiRange = state.ffmiRange,
                    avg7dDeltaKg = state.avg7dDeltaKg,
                    unit = state.unitSystem,
                )

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OptionalMetricCard(
                        title = "Body fat",
                        value = state.form.bodyFat,
                        suffix = "%",
                        modifier = Modifier.weight(1f),
                        editing = editingField == EntryField.BODY_FAT,
                        onBeginEdit = { editingField = EntryField.BODY_FAT },
                        onDoneEditing = { editingField = null },
                        onValueChange = { value ->
                            viewModel.updateForm { it.copy(bodyFat = value) }
                        },
                    )
                    OptionalMetricCard(
                        title = "Muscle mass",
                        value = state.form.muscleMass,
                        suffix = Units.weightUnitLabel(state.unitSystem),
                        modifier = Modifier.weight(1f),
                        editing = editingField == EntryField.MUSCLE_MASS,
                        onBeginEdit = { editingField = EntryField.MUSCLE_MASS },
                        onDoneEditing = { editingField = null },
                        onValueChange = { value ->
                            viewModel.updateForm { it.copy(muscleMass = value) }
                        },
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = state.form.notes,
                    onValueChange = { value ->
                        viewModel.updateForm { it.copy(notes = value) }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Notes • Add details...") },
                    leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                    minLines = 1,
                    maxLines = 4,
                    shape = RoundedCornerShape(16.dp),
                )

                if (state.validationError != null) {
                    Text(
                        text = state.validationError!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                Button(
                    onClick = viewModel::save,
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                    ),
                ) {
                    Text(if (state.isEditing) "Save changes" else "Save measurement")
                }
            }
        }
    }

    if (showDatePicker) {
        AppDatePickerDialog(
            initialDate = state.form.date,
            weekStart = state.profile.weekStart,
            onDismiss = { showDatePicker = false },
            onConfirm = { picked ->
                if (picked != null) viewModel.updateForm { it.copy(date = picked) }
                showDatePicker = false
            },
        )
    }

    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = state.form.time.hour,
            initialMinute = state.form.time.minute,
            is24Hour = true,
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.updateForm {
                        it.copy(time = LocalTime.of(timePickerState.hour, timePickerState.minute))
                    }
                    showTimePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Cancel") }
            },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    TimePicker(state = timePickerState)
                }
            },
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete measurement?") },
            text = { Text("This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    viewModel.delete()
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            },
        )
    }
}

private val tabularFigures = "tnum"

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeroWeight(
    date: LocalDate,
    time: LocalTime,
    weight: String,
    unit: UnitSystem,
    editing: Boolean,
    onBeginEdit: () -> Unit,
    onDoneEditing: () -> Unit,
    onPickDate: () -> Unit,
    onPickTime: () -> Unit,
    onValueChange: (String) -> Unit,
) {
    val weightStyle = MaterialTheme.typography.displayLarge.copy(
        fontWeight = FontWeight.Bold,
        fontFeatureSettings = tabularFigures,
        fontSize = 72.sp,
        lineHeight = 80.sp,
    )
    val unitStyle = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = date.format(DateInputFormatter),
                style = MaterialTheme.typography.bodyMedium,
                color = muted,
                modifier = Modifier
                    .clickable(onClick = onPickDate)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
            )
            Text("•", style = MaterialTheme.typography.bodyMedium, color = muted)
            Text(
                text = time.format(TimeInputFormatter),
                style = MaterialTheme.typography.bodyMedium,
                color = muted,
                modifier = Modifier
                    .clickable(onClick = onPickTime)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
            )
        }
        Spacer(Modifier.height(4.dp))
        Box(modifier = Modifier.fillMaxWidth()) {
            if (editing) {
                val focusRequester = remember { FocusRequester() }
                val focusManager = LocalFocusManager.current
                var fieldValue by remember {
                    mutableStateOf(
                        TextFieldValue(weight, selection = TextRange(weight.length)),
                    )
                }
                var keyboardWasVisible by remember { mutableStateOf(false) }
                val imeVisible = WindowInsets.isImeVisible
                val textMeasurer = rememberTextMeasurer()
                val density = LocalDensity.current
                val fieldWidth = with(density) {
                    textMeasurer.measure(
                        text = AnnotatedString(fieldValue.text.ifEmpty { "0.0" }),
                        style = weightStyle,
                        softWrap = false,
                        maxLines = 1,
                    ).size.width.toDp()
                } + 2.dp
                LaunchedEffect(Unit) { focusRequester.requestFocus() }
                LaunchedEffect(imeVisible) {
                    if (imeVisible) {
                        keyboardWasVisible = true
                    } else if (keyboardWasVisible) {
                        onDoneEditing()
                        focusManager.clearFocus()
                    }
                }
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    BasicTextField(
                        value = fieldValue,
                        onValueChange = { value ->
                            fieldValue = value
                            onValueChange(value.text)
                        },
                        modifier = Modifier
                            .focusRequester(focusRequester)
                            .width(fieldWidth),
                        textStyle = weightStyle.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                onDoneEditing()
                                focusManager.clearFocus()
                            },
                        ),
                        singleLine = true,
                        decorationBox = { innerTextField ->
                            Box(contentAlignment = Alignment.Center) {
                                if (fieldValue.text.isBlank()) {
                                    Text(
                                        text = "0.0",
                                        style = weightStyle.copy(
                                            color = muted.copy(alpha = 0.4f),
                                        ),
                                    )
                                }
                                innerTextField()
                            }
                        },
                    )
                    Text(
                        text = Units.weightUnitLabel(unit),
                        style = unitStyle,
                        modifier = Modifier.padding(start = 4.dp, bottom = 10.dp),
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .clickable(onClick = onBeginEdit)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Text(
                        text = weight.ifBlank { "—" },
                        style = weightStyle,
                    )
                    Text(
                        text = Units.weightUnitLabel(unit),
                        style = unitStyle,
                        modifier = Modifier.padding(start = 4.dp, bottom = 10.dp),
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Edit weight",
                    tint = muted.copy(alpha = 0.7f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .size(18.dp)
                        .clickable(onClick = onBeginEdit),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MetricPills(
    bmiRange: MetricRange?,
    ffmi: Double?,
    ffmiRange: MetricRange?,
    avg7dDeltaKg: Double?,
    unit: UnitSystem,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (avg7dDeltaKg != null) {
            val icon = when {
                avg7dDeltaKg < 0 -> Icons.AutoMirrored.Rounded.TrendingDown
                avg7dDeltaKg > 0 -> Icons.AutoMirrored.Rounded.TrendingUp
                else -> Icons.AutoMirrored.Rounded.TrendingFlat
            }
            MetricPill(
                text = "${Units.weightDisplay(avg7dDeltaKg, unit)} vs 7d avg",
                container = MaterialTheme.colorScheme.secondaryContainer,
                content = MaterialTheme.colorScheme.onSecondaryContainer,
                icon = icon,
            )
        }
        if (bmiRange != null) {
            val tone = toneColor(bmiRange.band.tone)
            MetricPill(
                text = "BMI ${Units.formatNumber(bmiRange.value, 1)} • ${bmiRange.band.label}",
                container = tone.copy(alpha = 0.16f),
                content = tone,
            )
        }
        if (ffmi != null) {
            val tone = ffmiRange?.let { toneColor(it.band.tone) }
            val label = ffmiRange?.band?.label
            MetricPill(
                text = buildString {
                    append("FFMI ")
                    append(Units.formatNumber(ffmi, 1))
                    if (label != null) {
                        append(" • ")
                        append(label)
                    }
                },
                container = tone?.copy(alpha = 0.16f)
                    ?: MaterialTheme.colorScheme.secondaryContainer,
                content = tone ?: MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}

@Composable
private fun MetricPill(
    text: String,
    container: androidx.compose.ui.graphics.Color,
    content: androidx.compose.ui.graphics.Color,
    icon: ImageVector? = null,
) {
    Surface(shape = CircleShape, color = container) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = content,
                    modifier = Modifier.size(14.dp),
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = content,
                modifier = Modifier.padding(start = if (icon != null) 4.dp else 0.dp),
            )
        }
    }
}

@Composable
private fun OptionalMetricCard(
    title: String,
    value: String,
    suffix: String,
    modifier: Modifier = Modifier,
    editing: Boolean,
    onBeginEdit: () -> Unit,
    onDoneEditing: () -> Unit,
    onValueChange: (String) -> Unit,
) {
    val valueStyle = MaterialTheme.typography.headlineMedium.copy(
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = tabularFigures,
    )
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val focusManager = LocalFocusManager.current

    Card(
        modifier = modifier.then(
            if (editing) Modifier else Modifier.clickable(onClick = onBeginEdit),
        ),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = "(optional)",
                style = MaterialTheme.typography.bodySmall,
                color = muted,
            )
            Spacer(Modifier.height(12.dp))
            if (editing) {
                val focusRequester = remember { FocusRequester() }
                var fieldValue by remember {
                    mutableStateOf(
                        TextFieldValue(value, selection = TextRange(value.length)),
                    )
                }
                LaunchedEffect(Unit) { focusRequester.requestFocus() }
                Row(verticalAlignment = Alignment.Bottom) {
                    Box(modifier = Modifier.weight(1f)) {
                        if (fieldValue.text.isBlank()) {
                            Text(
                                text = "0.0",
                                style = valueStyle.copy(color = muted.copy(alpha = 0.4f)),
                            )
                        }
                        BasicTextField(
                            value = fieldValue,
                            onValueChange = { textValue ->
                                fieldValue = textValue
                                onValueChange(textValue.text)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester),
                            textStyle = valueStyle.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Decimal,
                                imeAction = ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    onDoneEditing()
                                    focusManager.clearFocus()
                                },
                            ),
                            singleLine = true,
                        )
                    }
                    Text(
                        text = suffix,
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(start = 4.dp, bottom = 4.dp),
                    )
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Text(
                            text = value.ifBlank { "—" },
                            style = valueStyle,
                            maxLines = 1,
                        )
                        Text(
                            text = suffix,
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.padding(start = 4.dp),
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Edit $title",
                        tint = muted,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

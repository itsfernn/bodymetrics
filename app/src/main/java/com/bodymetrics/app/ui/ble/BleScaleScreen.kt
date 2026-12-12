package com.bodymetrics.app.ui.ble

import android.Manifest
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bodymetrics.app.ble.BleConnectionState
import com.bodymetrics.app.ble.DiscoveredScale
import com.bodymetrics.app.ble.ScaleEvent
import com.bodymetrics.app.domain.model.UnitSystem
import com.bodymetrics.app.ui.AppViewModelProvider
import com.bodymetrics.app.ui.components.SectionCard
import com.bodymetrics.app.util.Units

private fun requiredPermissions(): Array<String> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
    } else {
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }

private fun hasBlePermissions(context: Context): Boolean =
    requiredPermissions().all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

private fun bluetoothEnabled(context: Context): Boolean {
    val manager = context.getSystemService(BluetoothManager::class.java) ?: return false
    val adapter = try {
        manager.adapter
    } catch (_: SecurityException) {
        return false
    } ?: return false
    return try {
        adapter.isEnabled
    } catch (_: SecurityException) {
        false
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BleScaleScreen(
    onDone: () -> Unit,
    viewModel: BleViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var hasPermissions by remember { mutableStateOf(hasBlePermissions(context)) }
    var btEnabled by remember { mutableStateOf(bluetoothEnabled(context)) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        hasPermissions = result.values.all { it } || hasBlePermissions(context)
        if (hasPermissions) viewModel.startScan()
    }
    val enableBluetoothLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        btEnabled = bluetoothEnabled(context)
    }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    // Paired before: scan quietly so the scale connects as soon as it wakes.
    LaunchedEffect(hasPermissions, btEnabled, state.rememberedScale?.address) {
        if (hasPermissions && btEnabled &&
            state.rememberedScale != null &&
            state.connection == BleConnectionState.IDLE
        ) {
            viewModel.startScan()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = { Text("RENPHO scale") },
                navigationIcon = {
                    IconButton(onClick = onDone) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    ),
                    shape = MaterialTheme.shapes.large,
                ) {
                    Row(modifier = Modifier.padding(16.dp)) {
                        Icon(
                            Icons.Rounded.Bluetooth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        Column(modifier = Modifier.padding(start = 12.dp)) {
                            Text(
                                text = "RENPHO ES-CS20M / ES-26BB family",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            Text(
                                text = "Uses the RENPHO 0x55AA protocol (ported from openScale).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                }
            }

            if (!hasPermissions) {
                item {
                    SectionCard(title = "Permission needed") {
                        Text(
                            text = "Scanning for a Bluetooth scale requires Bluetooth permission.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Button(
                            onClick = { permissionLauncher.launch(requiredPermissions()) },
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        ) { Text("Grant Bluetooth permission") }
                    }
                }
            } else if (!btEnabled) {
                item {
                    SectionCard(title = "Bluetooth is off") {
                        Text(
                            text = "Turn on Bluetooth to find your scale.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Button(
                            onClick = {
                                val intent = Intent(android.bluetooth.BluetoothAdapter.ACTION_REQUEST_ENABLE)
                                runCatching { enableBluetoothLauncher.launch(intent) }
                            },
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        ) { Text("Turn on Bluetooth") }
                    }
                }
            } else {
                item {
                    SectionCard(title = "Find your scale") {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (state.connection == BleConnectionState.SCANNING) {
                                OutlinedButton(
                                    onClick = viewModel::stopScan,
                                    modifier = Modifier.weight(1f),
                                ) { Text("Stop scanning") }
                            } else {
                                Button(
                                    onClick = viewModel::startScan,
                                    enabled = state.connection != BleConnectionState.CONNECTING,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.BluetoothSearching, contentDescription = null)
                                    Text("Scan", modifier = Modifier.padding(start = 8.dp))
                                }
                            }
                            if (state.connection == BleConnectionState.CONNECTED) {
                                OutlinedButton(
                                    onClick = viewModel::disconnect,
                                    modifier = Modifier.weight(1f),
                                ) { Text("Disconnect") }
                            }
                        }
                        Text(
                            text = connectionLabel(state.connection, state.connectedName),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 12.dp),
                        )
                        state.rememberedScale?.let { saved ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Saved scale",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = saved.name ?: saved.address,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                TextButton(onClick = viewModel::forgetSavedScale) {
                                    Text("Forget")
                                }
                            }
                        }
                        Text(
                            text = "Step on the scale and stay on it until it settles. " +
                                "A saved scale connects by itself when it wakes up.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }

                val reading = state.lastReading
                if (reading != null) {
                    item {
                        ReadingCard(reading = reading, canCompose = state.canCompose)
                    }
                }

                if (state.devices.isEmpty()) {
                    if (state.connection == BleConnectionState.SCANNING) {
                        item {
                            Text(
                                text = "Scanning… make sure the scale is awake.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    item {
                        Text(
                            text = "Devices found",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    items(state.devices, key = { it.address }) { device ->
                        DeviceRow(
                            device = device,
                            connected = state.connection == BleConnectionState.CONNECTED &&
                                state.connectedName == device.name,
                            onConnect = { viewModel.connect(device.address) },
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

private fun connectionLabel(connection: BleConnectionState, name: String?): String =
    when (connection) {
        BleConnectionState.IDLE -> "Not connected"
        BleConnectionState.SCANNING -> "Scanning for nearby devices…"
        BleConnectionState.CONNECTING -> "Connecting…"
        BleConnectionState.CONNECTED -> "Connected${name?.let { " to $it" } ?: ""} — step on the scale"
    }

@Composable
private fun ReadingCard(reading: ScaleEvent.Reading, canCompose: Boolean) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.BluetoothConnected,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "Latest reading",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            Text(
                text = Units.weightDisplay(reading.weightKg, UnitSystem.METRIC),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 8.dp),
            )
            if (reading.bodyFatPercent != null) {
                Text(
                    text = "Body fat ${Units.percentDisplay(reading.bodyFatPercent)}",
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            if (reading.muscleMassKg != null) {
                Text(
                    text = "Muscle mass ${Units.weightDisplay(reading.muscleMassKg, UnitSystem.METRIC)}",
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            if (!canCompose) {
                Text(
                    text = "Body composition needs your height, date of birth and reference sex in Settings. " +
                        "Weight is saved regardless.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun DeviceRow(device: DiscoveredScale, connected: Boolean, onConnect: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(enabled = !connected, onClick = onConnect),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = if (connected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
        ),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(device.name, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = buildString {
                        append(device.address)
                        append(" · ")
                        append(device.rssi)
                        append(" dBm")
                        if (device.likelyScale) append(" · likely scale")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = if (connected) "Connected" else "Connect",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

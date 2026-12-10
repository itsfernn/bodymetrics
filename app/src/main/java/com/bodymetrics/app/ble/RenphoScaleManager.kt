package com.bodymetrics.app.ble

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.UUID

data class DiscoveredScale(
    val name: String,
    val address: String,
    val rssi: Int,
)

enum class BleConnectionState { IDLE, SCANNING, CONNECTING, CONNECTED }

sealed interface ScaleEvent {
    data class Reading(
        val weightKg: Double,
        val bodyFatPercent: Double?,
        val muscleMassKg: Double?,
        val impedanceOhm: Int?,
    ) : ScaleEvent

    data class Message(val text: String) : ScaleEvent
}

/**
 * RENPHO ES-CS20M / ES-26BB family BLE client.
 *
 * This class is intentionally isolated from the UI and the app's calculation
 * layer: it only scans, connects, decodes frames (via [RenphoProtocol]) and
 * emits [ScaleEvent]s. The ViewModel persists readings through the normal
 * measurement repository with source RENPHO.
 */
class RenphoScaleManager(private val context: Context) {

    private val bluetoothManager =
        context.getSystemService(BluetoothManager::class.java) as? BluetoothManager

    val adapter get() = bluetoothManager?.adapter

    private val _devices = MutableStateFlow<List<DiscoveredScale>>(emptyList())
    val devices: StateFlow<List<DiscoveredScale>> = _devices

    private val _connection = MutableStateFlow(BleConnectionState.IDLE)
    val connection: StateFlow<BleConnectionState> = _connection

    private val _events = MutableSharedFlow<ScaleEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<ScaleEvent> = _events

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private var scanner: BluetoothLeScanner? = null
    private var scanning = false
    private var scanTimeoutJob: Job? = null
    private var gatt: BluetoothGatt? = null
    private var connectedName: String? = null

    private var heightM: Double? = null
    private var ageYears: Int? = null
    private var isMale: Boolean? = null

    fun setUserProfile(heightCm: Double?, ageYears: Int?, isMale: Boolean?) {
        this.heightM = heightCm?.takeIf { it > 0 }?.div(100.0)
        this.ageYears = ageYears?.takeIf { it in 1..120 }
        this.isMale = isMale
    }

    fun hasPermissions(): Boolean {
        val perms = if (android.os.Build.VERSION.SDK_INT >= 31) {
            listOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            listOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        return perms.all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun isBluetoothEnabled(): Boolean = try {
        adapter?.isEnabled == true
    } catch (_: SecurityException) {
        false
    }

    @SuppressLint("MissingPermission")
    fun startScan() {
        if (scanning) return
        if (!hasPermissions()) {
            emitMessage("Bluetooth permission is required to scan.")
            return
        }
        val scanner = try {
            adapter?.bluetoothLeScanner
        } catch (_: SecurityException) {
            null
        }
        if (scanner == null) {
            emitMessage("Bluetooth is unavailable or turned off.")
            return
        }
        this.scanner = scanner
        _devices.value = emptyList()
        scanning = true
        try {
            scanner.startScan(scanCallback)
        } catch (_: SecurityException) {
            scanning = false
            emitMessage("Bluetooth permission is required to scan.")
            return
        }
        _connection.value = BleConnectionState.SCANNING
        scanTimeoutJob?.cancel()
        scanTimeoutJob = scope.launch {
            delay(25_000)
            stopScan()
        }
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        scanTimeoutJob?.cancel()
        scanTimeoutJob = null
        if (scanning) {
            try {
                scanner?.stopScan(scanCallback)
            } catch (_: SecurityException) {
            }
            scanning = false
        }
        if (_connection.value == BleConnectionState.SCANNING) {
            _connection.value = BleConnectionState.IDLE
        }
    }

    @SuppressLint("MissingPermission")
    fun connect(address: String) {
        if (!hasPermissions()) {
            emitMessage("Bluetooth permission is required to connect.")
            return
        }
        val adapter = try {
            adapter
        } catch (_: SecurityException) {
            null
        } ?: run {
            emitMessage("Bluetooth is unavailable.")
            return
        }
        stopScan()
        val device = try {
            adapter.getRemoteDevice(address)
        } catch (e: Exception) {
            emitMessage("Could not open device: ${e.message}")
            return
        }
        disconnectInternal()
        connectedName = _devices.value.firstOrNull { it.address == address }?.name ?: device.name
        _connection.value = BleConnectionState.CONNECTING
        gatt = try {
            device.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
        } catch (_: SecurityException) {
            _connection.value = BleConnectionState.IDLE
            emitMessage("Bluetooth permission is required to connect.")
            null
        }
    }

    fun disconnect() {
        disconnectInternal()
        _connection.value = BleConnectionState.IDLE
        emitMessage("Disconnected.")
    }

    fun close() {
        stopScan()
        disconnectInternal()
    }

    fun connectedDeviceName(): String? = connectedName

    @SuppressLint("MissingPermission")
    private fun disconnectInternal() {
        try {
            gatt?.disconnect()
        } catch (_: SecurityException) {
        }
        try {
            gatt?.close()
        } catch (_: Exception) {
        }
        gatt = null
        connectedName = null
    }

    private fun emitMessage(text: String) {
        _events.tryEmit(ScaleEvent.Message(text))
    }

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val name = try {
                result.device.name
            } catch (_: SecurityException) {
                null
            } ?: return
            if (name.isBlank()) return
            val device = DiscoveredScale(name = name, address = result.device.address, rssi = result.rssi)
            val updated = _devices.value.toMutableList()
            val index = updated.indexOfFirst { it.address == device.address }
            if (index >= 0) updated[index] = device else updated.add(device)
            _devices.value = updated.sortedByDescending { it.rssi }
        }

        override fun onScanFailed(errorCode: Int) {
            scanning = false
            if (_connection.value == BleConnectionState.SCANNING) {
                _connection.value = BleConnectionState.IDLE
            }
            emitMessage("Scan failed (code $errorCode).")
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    _connection.value = BleConnectionState.CONNECTED
                    emitMessage("Connected. Step on the scale.")
                    try {
                        gatt.requestMtu(185)
                    } catch (_: SecurityException) {
                    }
                    try {
                        gatt.discoverServices()
                    } catch (_: SecurityException) {
                    }
                }

                BluetoothProfile.STATE_DISCONNECTED -> {
                    _connection.value = BleConnectionState.IDLE
                    try {
                        gatt.close()
                    } catch (_: Exception) {
                    }
                    if (this@RenphoScaleManager.gatt === gatt) {
                        this@RenphoScaleManager.gatt = null
                    }
                }
            }
        }

        @SuppressLint("MissingPermission")
        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                emitMessage("Could not read scale services.")
                return
            }
            configure(gatt)
        }

        @Suppress("DEPRECATION")
        @SuppressLint("MissingPermission")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
        ) {
            handleNotification(characteristic.uuid, characteristic.value)
        }

        @SuppressLint("MissingPermission")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
        ) {
            handleNotification(characteristic.uuid, value)
        }
    }

    @SuppressLint("MissingPermission")
    private fun configure(gatt: BluetoothGatt) {
        val renphoService = gatt.getService(RenphoProtocol.SERVICE)
        if (renphoService != null) {
            val notify = renphoService.getCharacteristic(RenphoProtocol.NOTIFY_CHARACTERISTIC)
            val write = renphoService.getCharacteristic(RenphoProtocol.WRITE_CHARACTERISTIC)
            if (notify != null) enableNotifications(gatt, notify)
            if (write != null) writeStartCommand(gatt, write)
        } else {
            emitMessage("RENPHO streaming service not found; trying standard weight.")
        }

        // Fallback: standard Weight Measurement characteristic, if present.
        val weightChar = findCharacteristic(gatt, RenphoProtocol.WEIGHT_MEASUREMENT_CHARACTERISTIC)
        if (weightChar != null) enableNotifications(gatt, weightChar)
    }

    private fun findCharacteristic(
        gatt: BluetoothGatt,
        uuid: UUID,
    ): BluetoothGattCharacteristic? {
        for (service in gatt.services) {
            service.getCharacteristic(uuid)?.let { return it }
        }
        return null
    }

    @SuppressLint("MissingPermission")
    private fun enableNotifications(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
        try {
            gatt.setCharacteristicNotification(characteristic, true)
            val descriptor = characteristic.getDescriptor(RenphoProtocol.CLIENT_CHARACTERISTIC_CONFIG)
            if (descriptor != null) {
                descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                gatt.writeDescriptor(descriptor)
            }
        } catch (_: SecurityException) {
        }
    }

    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    private fun writeStartCommand(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
        try {
            characteristic.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            characteristic.value = RenphoProtocol.START_COMMAND
            gatt.writeCharacteristic(characteristic)
        } catch (_: SecurityException) {
        }
    }

    private fun handleNotification(characteristic: UUID, value: ByteArray) {
        when (characteristic) {
            RenphoProtocol.NOTIFY_CHARACTERISTIC -> when (val parsed = RenphoProtocol.parseNotification(value)) {
                is RenphoProtocol.Parsed.Live -> emitReading(parsed.frame.weightKg, parsed.frame.impedanceOhm)
                is RenphoProtocol.Parsed.Offline -> {
                    emitReading(parsed.record.weightKg, parsed.record.impedanceOhm)
                    acknowledgeOffline()
                }
                else -> Unit
            }

            RenphoProtocol.WEIGHT_MEASUREMENT_CHARACTERISTIC -> {
                RenphoProtocol.parseStandardWeight(value)?.let { emitReading(it, null) }
            }
        }
    }

    private fun emitReading(weightKg: Double, impedanceOhm: Int?) {
        if (weightKg <= 0.0 || weightKg > 500.0) return
        val height = heightM
        val age = ageYears
        val male = isMale
        var bodyFat: Double? = null
        var muscleKg: Double? = null
        if (impedanceOhm != null && impedanceOhm > 0 && height != null && age != null && male != null) {
            val fat = RenphoBodyComposition.bodyFatPercent(weightKg, height, age, male, impedanceOhm)
            if (fat > 0) {
                bodyFat = fat
                muscleKg = RenphoBodyComposition.skeletalMusclePercent(fat, male) / 100.0 * weightKg
            }
        }
        _events.tryEmit(ScaleEvent.Reading(weightKg, bodyFat, muscleKg, impedanceOhm))
    }

    @SuppressLint("MissingPermission")
    private fun acknowledgeOffline() {
        val gatt = gatt ?: return
        val write = gatt.getService(RenphoProtocol.SERVICE)
            ?.getCharacteristic(RenphoProtocol.WRITE_CHARACTERISTIC)
            ?: return
        try {
            write.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            write.value = RenphoProtocol.offlineAcknowledge()
            gatt.writeCharacteristic(write)
        } catch (_: SecurityException) {
        }
    }
}

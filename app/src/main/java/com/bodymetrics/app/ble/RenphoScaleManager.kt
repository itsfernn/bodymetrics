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
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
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
import java.time.LocalDate
import java.time.Period
import java.util.UUID

data class DiscoveredScale(
    val name: String,
    val address: String,
    val rssi: Int,
    val likelyScale: Boolean = false,
)

data class RememberedScale(val address: String, val name: String?)

enum class BleConnectionState { IDLE, SCANNING, CONNECTING, CONNECTED }

sealed interface ScaleEvent {
    data class Reading(
        val weightKg: Double,
        val bodyFatPercent: Double?,
        val muscleMassKg: Double?,
        val impedanceOhm: Int?,
        val isFinal: Boolean = true,
    ) : ScaleEvent

    data class Message(val text: String) : ScaleEvent
}

/**
 * RENPHO ES-CS20M / ES-32MD BLE client.
 *
 * Mirrors openScale's `ESCS20MHandler` connection sequence:
 *   subscribe to 0x2A10 → write 0x97 profile → (0x17 ACK) → write 0x96 config
 *   → (0x16 ACK) → write 0x90 start → 0x14 weight frames / 0x18 final BIA
 *   → 0x11 STOP. Frames larger than the MTU are split with a 0xAD/0xAF prefix.
 *
 * Isolated from the UI and the calculation layer: it only scans, connects,
 * decodes frames (via [RenphoProtocol]) and emits [ScaleEvent]s.
 */
class RenphoScaleManager(private val context: Context) {

    private enum class Phase { WAIT_PROFILE_ACK, WAIT_CONFIG_ACK, MEASURING }

    private companion object {
        const val PREFS = "renpho_ble"
        const val KEY_ADDRESS = "remembered_address"
        const val KEY_NAME = "remembered_name"
    }

    private val bluetoothManager =
        context.getSystemService(BluetoothManager::class.java) as? BluetoothManager

    val adapter get() = bluetoothManager?.adapter

    private val _devices = MutableStateFlow<List<DiscoveredScale>>(emptyList())
    val devices: StateFlow<List<DiscoveredScale>> = _devices

    private val _connection = MutableStateFlow(BleConnectionState.IDLE)
    val connection: StateFlow<BleConnectionState> = _connection

    private val _events = MutableSharedFlow<ScaleEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<ScaleEvent> = _events

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val _remembered = MutableStateFlow(readRemembered())
    val remembered: StateFlow<RememberedScale?> = _remembered

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private var scanner: BluetoothLeScanner? = null
    private var scanning = false
    private var scanTimeoutJob: Job? = null
    private var gatt: BluetoothGatt? = null
    private var connectedName: String? = null
    private var autoConnectTriggered = false
    private var listening = false
    private var rearmJob: Job? = null
    private var listeningScanner: BluetoothLeScanner? = null
    private var listeningScanActive = false

    private var heightCm: Double? = null
    private var birthday: LocalDate? = null
    private var isMale: Boolean? = null
    private var referenceWeightKg: Double = 0.0

    private var phase = Phase.WAIT_PROFILE_ACK
    private var profileSent = false
    private var fragment: ByteArray? = null
    private var lastWeightKg = 0.0
    private var lastResistance = 0
    private var lastEmittedWeight = 0.0
    private var lastEmittedResistance = 0

    private val writeQueue = ArrayDeque<ByteArray>()
    private var writing = false

    fun setUserProfile(
        heightCm: Double?,
        dateOfBirth: LocalDate?,
        isMale: Boolean?,
        referenceWeightKg: Double? = null,
    ) {
        this.heightCm = heightCm?.takeIf { it > 0 }
        this.birthday = dateOfBirth
        this.isMale = isMale
        this.referenceWeightKg = referenceWeightKg?.takeIf { it > 0 } ?: 0.0
    }

    private fun readRemembered(): RememberedScale? {
        val address = prefs.getString(KEY_ADDRESS, null)?.takeIf { it.isNotBlank() } ?: return null
        return RememberedScale(address, prefs.getString(KEY_NAME, null))
    }

    private fun rememberScale(address: String, name: String?) {
        prefs.edit().putString(KEY_ADDRESS, address).putString(KEY_NAME, name).apply()
        _remembered.value = RememberedScale(address, name)
    }

    fun forgetRememberedScale() {
        prefs.edit().remove(KEY_ADDRESS).remove(KEY_NAME).apply()
        _remembered.value = null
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
        autoConnectTriggered = false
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

    /**
     * Waits for the remembered scale while the app is in the foreground.
     * Uses a low-power scan filtered to the saved address and connects as soon
     * as the scale advertises (i.e. when it is stepped on). Call [stopListening]
     * when the app leaves the foreground.
     */
    @SuppressLint("MissingPermission")
    fun startListening() {
        val saved = _remembered.value ?: return
        if (listening || !hasPermissions()) return
        val adapter = try {
            adapter
        } catch (_: SecurityException) {
            null
        } ?: return
        if (!adapter.isEnabled) return
        listening = true
        startListeningScan()
    }

    fun stopListening() {
        val wasListening = listening
        listening = false
        rearmJob?.cancel()
        rearmJob = null
        stopListeningScan()
        if (wasListening) {
            disconnectInternal()
            _connection.value = BleConnectionState.IDLE
        }
    }

    @SuppressLint("MissingPermission")
    private fun startListeningScan() {
        val saved = _remembered.value ?: return
        if (!listening || listeningScanActive) return
        val scanner = try {
            adapter?.bluetoothLeScanner
        } catch (_: SecurityException) {
            null
        } ?: return
        val filter = ScanFilter.Builder().setDeviceAddress(saved.address).build()
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_POWER)
            .build()
        listeningScanner = scanner
        listeningScanActive = true
        try {
            scanner.startScan(listOf(filter), settings, listeningScanCallback)
        } catch (_: SecurityException) {
            listeningScanActive = false
        }
    }

    @SuppressLint("MissingPermission")
    private fun stopListeningScan() {
        if (!listeningScanActive) return
        listeningScanActive = false
        try {
            listeningScanner?.stopScan(listeningScanCallback)
        } catch (_: SecurityException) {
        }
        listeningScanner = null
    }

    private fun scheduleListeningScan() {
        if (!listening) return
        rearmJob?.cancel()
        rearmJob = scope.launch {
            delay(1_000)
            if (listening && !listeningScanActive) startListeningScan()
        }
    }

    private val listeningScanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val saved = _remembered.value ?: return
            if (!listening || result.device.address != saved.address) return
            stopListeningScan()
            openGatt(saved.address, autoConnect = false)
        }

        override fun onScanFailed(errorCode: Int) {
            listeningScanActive = false
            listeningScanner = null
            scheduleListeningScan()
        }
    }

    @SuppressLint("MissingPermission")
    private fun openGatt(address: String, autoConnect: Boolean) {
        val adapter = try {
            adapter
        } catch (_: SecurityException) {
            null
        } ?: return
        if (!hasPermissions()) return
        val device = try {
            adapter.getRemoteDevice(address)
        } catch (_: Exception) {
            return
        }
        disconnectInternal()
        resetSession()
        connectedName = _remembered.value?.name
            ?: _devices.value.firstOrNull { it.address == address }?.name
            ?: try {
                device.name
            } catch (_: SecurityException) {
                null
            }
        _connection.value = BleConnectionState.CONNECTING
        gatt = try {
            device.connectGatt(context, autoConnect, gattCallback, BluetoothDevice.TRANSPORT_LE)
        } catch (_: SecurityException) {
            _connection.value = BleConnectionState.IDLE
            null
        }
    }

    @SuppressLint("MissingPermission")
    fun connect(address: String) {
        listening = false
        rearmJob?.cancel()
        rearmJob = null
        stopListeningScan()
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
        try {
            adapter.getRemoteDevice(address)
        } catch (e: Exception) {
            emitMessage("Could not open device: ${e.message}")
            return
        }
        openGatt(address, autoConnect = false)
    }

    fun disconnect() {
        listening = false
        rearmJob?.cancel()
        rearmJob = null
        stopListeningScan()
        disconnectInternal()
        _connection.value = BleConnectionState.IDLE
        emitMessage("Disconnected.")
    }

    fun close() {
        stopScan()
        listening = false
        rearmJob?.cancel()
        rearmJob = null
        stopListeningScan()
        disconnectInternal()
    }

    fun connectedDeviceName(): String? = connectedName

    @SuppressLint("MissingPermission")
    private fun disconnectInternal() {
        writeQueue.clear()
        writing = false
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

    private fun resetSession() {
        phase = Phase.WAIT_PROFILE_ACK
        profileSent = false
        fragment = null
        lastWeightKg = 0.0
        lastResistance = 0
        lastEmittedWeight = 0.0
        lastEmittedResistance = 0
        writeQueue.clear()
        writing = false
    }

    private fun emitMessage(text: String) {
        _events.tryEmit(ScaleEvent.Message(text))
    }

    private val scanCallback = object : ScanCallback() {
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            // `device.name` is null for most unpaired BLE devices; prefer the
            // advertised name so scales that never pair still appear.
            val advertised = result.scanRecord?.deviceName
            val cached = try {
                result.device.name
            } catch (_: SecurityException) {
                null
            }
            val name = (advertised ?: cached)?.takeIf { it.isNotBlank() } ?: "Unknown device"
            val services = result.scanRecord?.serviceUuids?.mapNotNull { it?.uuid } ?: emptyList()
            val likely = name.contains("renpho", ignoreCase = true) ||
                name.contains("es-cs20m", ignoreCase = true) ||
                name.contains("es-32md", ignoreCase = true) ||
                name.startsWith("113360_") ||
                services.contains(RenphoProtocol.SERVICE)
            val device = DiscoveredScale(name, result.device.address, result.rssi, likely)
            val updated = _devices.value.toMutableList()
            val index = updated.indexOfFirst { it.address == device.address }
            if (index >= 0) updated[index] = device else updated.add(device)
            _devices.value = updated.sortedWith(
                compareByDescending<DiscoveredScale> { it.likelyScale }.thenByDescending { it.rssi },
            )
            // Auto-connect to the scale the user paired last time.
            if (!autoConnectTriggered &&
                _connection.value == BleConnectionState.SCANNING &&
                _remembered.value?.address == device.address
            ) {
                autoConnectTriggered = true
                connect(device.address)
            }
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
                    val name = connectedName ?: try {
                        gatt.device.name
                    } catch (_: SecurityException) {
                        null
                    }
                    rememberScale(gatt.device.address, name)
                    emitMessage("Connected. Step on the scale.")
                    // Default ATT MTU is enough: 0x96/0x97/0x18 fit, and the scale
                    // fragments longer 0x19 frames itself. Requesting an MTU here
                    // races service discovery on some stacks.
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
                    // Keep waiting for the next weigh-in while the app is listening.
                    if (listening) scheduleListeningScan()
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

        @SuppressLint("MissingPermission")
        override fun onDescriptorWrite(
            gatt: BluetoothGatt,
            descriptor: BluetoothGattDescriptor,
            status: Int,
        ) {
            if (status != BluetoothGatt.GATT_SUCCESS) return
            if (descriptor.characteristic.uuid != RenphoProtocol.NOTIFY_CHARACTERISTIC) return
            if (phase == Phase.WAIT_PROFILE_ACK && !profileSent) sendProfile(gatt)
        }

        override fun onCharacteristicWrite(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int,
        ) {
            writing = false
            pumpWrites(gatt)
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
            if (notify != null) {
                val hasCcc = enableNotifications(gatt, notify)
                // Without a CCC descriptor the descriptor callback never fires,
                // so start the handshake right away.
                if (!hasCcc) sendProfile(gatt)
            } else {
                sendProfile(gatt)
            }
        } else {
            emitMessage("RENPHO streaming service not found; trying standard weight.")
        }

        // Fallback: standard Weight Measurement characteristic, if present.
        findCharacteristic(gatt, RenphoProtocol.WEIGHT_MEASUREMENT_CHARACTERISTIC)?.let {
            enableNotifications(gatt, it)
        }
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

    /** Returns true when a CCC descriptor was written (its callback drives the handshake). */
    @SuppressLint("MissingPermission")
    private fun enableNotifications(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic): Boolean {
        return try {
            gatt.setCharacteristicNotification(characteristic, true)
            val descriptor = characteristic.getDescriptor(RenphoProtocol.CLIENT_CHARACTERISTIC_CONFIG)
                ?: return false
            descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
            gatt.writeDescriptor(descriptor)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    private fun sendProfile(gatt: BluetoothGatt) {
        if (profileSent) return
        profileSent = true
        phase = Phase.WAIT_PROFILE_ACK
        enqueueWrite(gatt, RenphoProtocol.buildProfileCommand())
    }

    private fun sendConfigOrStart(gatt: BluetoothGatt) {
        val reference = if (lastWeightKg > 0) lastWeightKg else referenceWeightKg
        val config = buildConfig(reference)
        if (config != null) {
            phase = Phase.WAIT_CONFIG_ACK
            enqueueWrite(gatt, config)
        } else {
            phase = Phase.MEASURING
            emitMessage("Profile incomplete; measuring weight only.")
            enqueueWrite(gatt, RenphoProtocol.buildStartCommand())
        }
    }

    private fun buildConfig(weightKg: Double): ByteArray? {
        val height = heightCm ?: return null
        val birth = birthday ?: return null
        val male = isMale ?: return null
        return RenphoProtocol.buildConfigCommand(male, birth, height, weightKg)
    }

    // GATT allows one outstanding write; pump a queue so the handshake is not dropped.
    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    private fun enqueueWrite(gatt: BluetoothGatt, data: ByteArray) {
        writeQueue.addLast(data)
        pumpWrites(gatt)
    }

    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    private fun pumpWrites(gatt: BluetoothGatt) {
        if (writing) return
        val next = writeQueue.removeFirstOrNull() ?: return
        val characteristic = gatt.getService(RenphoProtocol.SERVICE)
            ?.getCharacteristic(RenphoProtocol.WRITE_CHARACTERISTIC)
        if (characteristic == null) {
            writeQueue.clear()
            return
        }
        writing = true
        characteristic.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        characteristic.value = next
        val started = try {
            gatt.writeCharacteristic(characteristic)
        } catch (_: SecurityException) {
            false
        }
        if (!started) {
            writing = false
            pumpWrites(gatt)
        }
    }

    private fun handleNotification(characteristic: UUID, value: ByteArray) {
        when (characteristic) {
            RenphoProtocol.NOTIFY_CHARACTERISTIC -> handleRenphoFrame(value)
            RenphoProtocol.WEIGHT_MEASUREMENT_CHARACTERISTIC ->
                RenphoProtocol.parseStandardWeight(value)?.let { emitReading(it, null) }
        }
    }

    private fun handleRenphoFrame(data: ByteArray) {
        val (pending, frame) = RenphoProtocol.reassemble(data, fragment)
        fragment = pending
        if (frame == null || frame.size < 3) return
        when (RenphoProtocol.command(frame)) {
            RenphoProtocol.MSG_WEIGHT -> {
                RenphoProtocol.parseWeight(frame)?.let { weight ->
                    lastWeightKg = weight
                    emitReading(weight, lastResistance.takeIf { it > 0 })
                }
            }

            RenphoProtocol.MSG_PROFILE_ACK -> {
                if (phase == Phase.WAIT_PROFILE_ACK) sendConfigOrStart(gatt ?: return)
            }

            RenphoProtocol.MSG_HISTORY_ACK -> {
                if (phase == Phase.WAIT_CONFIG_ACK) {
                    phase = Phase.MEASURING
                    if (RenphoProtocol.isConfigAccepted(frame)) {
                        gatt?.let { enqueueWrite(it, RenphoProtocol.buildStartCommand()) }
                    } else {
                        emitMessage("Scale rejected the profile (no reference weight yet); measuring weight only.")
                    }
                }
            }

            RenphoProtocol.MSG_BIA_INTERIM -> {
                RenphoProtocol.parseBiaInterim(frame)?.let { bia ->
                    lastWeightKg = bia.weightKg
                    if (bia.resistanceOhm > 0) lastResistance = bia.resistanceOhm
                    gatt?.let { g ->
                        enqueueWrite(g, RenphoProtocol.buildInterimAck())
                        buildConfig(bia.weightKg)?.let { enqueueWrite(g, it) }
                    }
                }
            }

            RenphoProtocol.MSG_BIA_FINAL -> {
                RenphoProtocol.parseBiaFinal(frame)?.let { bia ->
                    lastWeightKg = bia.weightKg
                    if (bia.resistanceOhm > 0) lastResistance = bia.resistanceOhm
                    gatt?.let { g ->
                        // Match openScale: two identical history-save writes finalize the record.
                        buildConfig(bia.weightKg)?.let {
                            enqueueWrite(g, it)
                            enqueueWrite(g, it)
                        }
                    }
                    emitReading(bia.weightKg, bia.resistanceOhm.takeIf { it > 0 }, isFinal = true)
                }
            }

            RenphoProtocol.MSG_START_STOP -> {
                if (RenphoProtocol.isStop(frame) && lastWeightKg > 0) {
                    emitReading(lastWeightKg, lastResistance.takeIf { it > 0 }, isFinal = true)
                }
            }
        }
    }

    private fun emitReading(weightKg: Double, impedanceOhm: Int?, isFinal: Boolean = false) {
        if (weightKg <= 0.0 || weightKg > 500.0) return
        val resistance = impedanceOhm ?: 0
        if (!isFinal &&
            kotlin.math.abs(weightKg - lastEmittedWeight) < 0.05 &&
            resistance == lastEmittedResistance
        ) {
            return
        }
        lastEmittedWeight = weightKg
        lastEmittedResistance = resistance

        val height = heightCm
        val birth = birthday
        val male = isMale
        var bodyFat: Double? = null
        var muscleKg: Double? = null
        if (resistance > 0 && height != null && birth != null && male != null) {
            val age = Period.between(birth, LocalDate.now()).years
            val fat = RenphoBodyComposition.bodyFatPercent(
                weightKg, height / 100.0, age, male, resistance,
            )
            if (fat > 0) {
                bodyFat = fat
                muscleKg = RenphoBodyComposition.skeletalMusclePercent(fat, male) / 100.0 * weightKg
            }
        }
        _events.tryEmit(
            ScaleEvent.Reading(weightKg, bodyFat, muscleKg, impedanceOhm, isFinal),
        )
    }
}

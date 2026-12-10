package com.bodymetrics.app.ble

import java.util.UUID

/**
 * Parser for the RENPHO "0x55AA" BLE protocol used by the ES-CS20M family
 * (and ES-26BB, Elis Solar, etc.). Pure and unit-testable so it can be
 * verified without the physical scale.
 *
 * Service 0x1A10, notify 0x2A10, write 0x2A11.
 * Frame: `55 AA [cmd] [len u16be] [payload] [checksum]`, where the checksum
 * is the sum of all preceding bytes & 0xFF.
 *
 * Protocol reference: openScale `RenphoES26BBHandler` (GPL-3.0), which
 * documents ES-CS20M captures.
 */
object RenphoProtocol {

    val SERVICE: UUID = uuid16(0x1A10)
    val NOTIFY_CHARACTERISTIC: UUID = uuid16(0x2A10)
    val WRITE_CHARACTERISTIC: UUID = uuid16(0x2A11)

    /** Standard Bluetooth Weight Measurement characteristic (fallback path). */
    val WEIGHT_MEASUREMENT_CHARACTERISTIC: UUID = uuid16(0x2A9D)
    val CLIENT_CHARACTERISTIC_CONFIG: UUID = uuid16(0x2902)

    /** Commands sent to the scale to start streaming. */
    val START_COMMAND: ByteArray =
        byteArrayOf(0x55, 0xAA.toByte(), 0x90.toByte(), 0x00, 0x04, 0x01, 0x00, 0x00, 0x00, 0x94.toByte())

    data class LiveFrame(val weightKg: Double, val impedanceOhm: Int)

    data class OfflineRecord(val weightKg: Double, val impedanceOhm: Int, val secondsAgo: Long)

    sealed interface Parsed {
        data class Live(val frame: LiveFrame) : Parsed
        data class Offline(val record: OfflineRecord) : Parsed
        data class Info(val cmd: Int) : Parsed
        data object Unknown : Parsed
    }

    const val CMD_LIVE = 0x14
    const val CMD_OFFLINE = 0x15
    const val CMD_SCALE_INFO = 0x11
    const val CMD_OP_CALLBACK = 0x10

    fun uuid16(shortUuid: Int): UUID =
        UUID.fromString(String.format("%08x-0000-1000-8000-00805f9b34fb", shortUuid))

    fun command(data: ByteArray): Int? =
        if (data.size >= 3) data[2].toInt() and 0xFF else null

    fun isChecksumValid(data: ByteArray): Boolean {
        if (data.size < 2) return false
        return data.last() == sumChecksum(data, 0, data.size - 1)
    }

    fun sumChecksum(src: ByteArray, start: Int, endExclusive: Int): Byte {
        var sum = 0
        val end = minOf(endExclusive, src.size)
        for (i in start until end) sum = (sum + (src[i].toInt() and 0xFF)) and 0xFF
        return sum.toByte()
    }

    /** Interprets a 0x2A10 notification. */
    fun parseNotification(data: ByteArray): Parsed {
        if (!isChecksumValid(data)) return Parsed.Unknown
        return when (command(data)) {
            CMD_LIVE -> parseLiveFrame(data)?.let { Parsed.Live(it) } ?: Parsed.Unknown
            CMD_OFFLINE -> parseOfflineRecord(data)?.let { Parsed.Offline(it) } ?: Parsed.Unknown
            CMD_SCALE_INFO, CMD_OP_CALLBACK -> Parsed.Info(command(data)!!)
            else -> Parsed.Unknown
        }
    }

    /** Decodes a 0x14 live frame; returns only finalized readings. */
    fun parseLiveFrame(data: ByteArray): LiveFrame? {
        if (data.size < 12) return null
        val status = data[5].toInt() and 0xFF
        val isFinal = status == 0x01 || status == 0x11
        if (!isFinal) return null
        val weightX100 = uint32be(data, 6)
        val impedance = uint16be(data, 10)
        if (weightX100 <= 0 || weightX100 > 50_000) return null
        return LiveFrame(weightX100 / 100.0, impedance)
    }

    /** Decodes a 0x15 offline record (weight, impedance, seconds since measured). */
    fun parseOfflineRecord(data: ByteArray): OfflineRecord? {
        if (data.size < 15) return null
        val weightX100 = uint32be(data, 5)
        val impedance = uint16be(data, 9)
        val secondsAgo = uint32be(data, 11)
        if (weightX100 <= 0 || weightX100 > 50_000) return null
        return OfflineRecord(weightX100 / 100.0, impedance, secondsAgo)
    }

    /** Acknowledgement for the last offline record. */
    fun offlineAcknowledge(): ByteArray {
        val p = byteArrayOf(0x55, 0xAA.toByte(), 0x95.toByte(), 0x00, 0x01, 0x01, 0x00)
        p[p.lastIndex] = sumChecksum(p, 0, p.size - 1)
        return p
    }

    /**
     * Decodes the standard Weight Measurement characteristic (0x2A9D).
     * Also handles the legacy RENPHO frame (first byte 0x2E, weight / 20).
     * Returns kilograms.
     */
    fun parseStandardWeight(data: ByteArray): Double? {
        if (data.size < 3) return null
        if ((data[0].toInt() and 0xFF) == 0x2E) {
            val raw = uint16le(data, 1)
            if (raw <= 0) return null
            return raw / 20.0
        }
        val flags = data[0].toInt() and 0xFF
        val raw = uint16le(data, 1)
        if (raw <= 0) return null
        val imperial = (flags and 0x01) != 0
        return if (imperial) raw * 0.01 / 2.2046226218 else raw * 0.005
    }

    fun uint16le(data: ByteArray, offset: Int): Int =
        (data[offset].toInt() and 0xFF) or ((data[offset + 1].toInt() and 0xFF) shl 8)

    fun uint16be(data: ByteArray, offset: Int): Int =
        ((data[offset].toInt() and 0xFF) shl 8) or (data[offset + 1].toInt() and 0xFF)

    fun uint32be(data: ByteArray, offset: Int): Long =
        ((data[offset].toLong() and 0xFF) shl 24) or
            ((data[offset + 1].toLong() and 0xFF) shl 16) or
            ((data[offset + 2].toLong() and 0xFF) shl 8) or
            (data[offset + 3].toLong() and 0xFF)
}

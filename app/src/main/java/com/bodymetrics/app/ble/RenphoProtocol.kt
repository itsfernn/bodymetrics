package com.bodymetrics.app.ble

import java.time.LocalDate
import java.util.UUID

/**
 * Parser for the RENPHO "Lefu" BLE protocol used by the ES-CS20M family.
 *
 * Ported from openScale's `ESCS20MHandler` (protocol reverse-engineered there
 * from an official-app HCI capture):
 *
 * Service 0x1A10. Notifications on 0x2A10, commands written to 0x2A11.
 * Frame: 55 AA cmd 00 len payload... checksum, where the checksum is
 * the sum of all preceding bytes and 0xFF.
 *
 * Pure and unit-testable; must not import the Android framework.
 */
object RenphoProtocol {

    val SERVICE: UUID = uuid16(0x1A10)
    val NOTIFY_CHARACTERISTIC: UUID = uuid16(0x2A10)
    val WRITE_CHARACTERISTIC: UUID = uuid16(0x2A11)

    /** Standard Bluetooth Weight Measurement characteristic (fallback path). */
    val WEIGHT_MEASUREMENT_CHARACTERISTIC: UUID = uuid16(0x2A9D)
    val CLIENT_CHARACTERISTIC_CONFIG: UUID = uuid16(0x2902)

    // Commands written by the app.
    const val CMD_CONFIG = 0x96
    const val CMD_PROFILE = 0x97
    const val CMD_START = 0x90
    const val CMD_INTERIM_ACK = 0x99

    // Messages received from the scale.
    const val MSG_OP_CALLBACK = 0x10
    const val MSG_START_STOP = 0x11
    const val MSG_WEIGHT = 0x14
    const val MSG_HISTORY_ACK = 0x16
    const val MSG_PROFILE_ACK = 0x17
    const val MSG_BIA_FINAL = 0x18
    const val MSG_BIA_INTERIM = 0x19

    const val START_STOP_INDEX = 5

    // Frames larger than the ATT MTU are split by the scale with a 3-byte prefix.
    private const val FRAG_FIRST = 0xAD
    private const val FRAG_CONT = 0xAF
    private const val FRAG_HEADER = 3

    data class BiaReading(val weightKg: Double, val resistanceOhm: Int)

    /** Reassembles a fragmented notification pair, or returns [data] unchanged. */
    fun reassemble(data: ByteArray, pending: ByteArray?): Pair<ByteArray?, ByteArray?> {
        if (data.isEmpty()) return pending to null
        return when (data[0].toInt() and 0xFF) {
            FRAG_FIRST -> {
                if (data.size <= FRAG_HEADER) null to null
                else data.copyOfRange(FRAG_HEADER, data.size) to null
            }
            FRAG_CONT -> {
                if (pending == null || data.size <= FRAG_HEADER) {
                    null to null
                } else {
                    null to (pending + data.copyOfRange(FRAG_HEADER, data.size))
                }
            }
            else -> pending to data
        }
    }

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

    fun buildFrame(cmd: Int, payload: ByteArray): ByteArray {
        val frame = ByteArray(5 + payload.size + 1)
        frame[0] = 0x55
        frame[1] = 0xAA.toByte()
        frame[2] = cmd.toByte()
        frame[3] = 0x00
        frame[4] = payload.size.toByte()
        payload.copyInto(frame, 5)
        frame[frame.lastIndex] = sumChecksum(frame, 0, frame.lastIndex)
        return frame
    }

    /** 0x97 user profile / time command. */
    fun buildProfileCommand(epochSeconds: Long = System.currentTimeMillis() / 1000L): ByteArray {
        val ts = epochSeconds.toInt()
        return buildFrame(
            CMD_PROFILE,
            byteArrayOf(
                0x01, 0x00, 0x00,
                (ts ushr 24).toByte(), (ts ushr 16).toByte(), (ts ushr 8).toByte(), ts.toByte(),
                0x01, 0x06,
            ),
        )
    }

    /**
     * 0x96 config/history-save command. [birthday] supplies year/month/day,
     * [heightCm] becomes millimetres, [weightKg] is the reference weight.
     */
    fun buildConfigCommand(
        isMale: Boolean,
        birthday: LocalDate,
        heightCm: Double,
        weightKg: Double,
    ): ByteArray {
        val sex = if (isMale) 0x11 else 0x21
        val year = birthday.year
        val month = birthday.monthValue
        val day = birthday.dayOfMonth
        val heightMm = (heightCm * 10.0).toInt().coerceIn(0, 0xFFFF)
        val weightRaw = (weightKg * 100.0).toInt().coerceIn(0, 0xFFFF)
        return buildFrame(
            CMD_CONFIG,
            byteArrayOf(
                sex.toByte(),
                (year ushr 8).toByte(), year.toByte(),
                month.toByte(),
                day.toByte(),
                (heightMm ushr 8).toByte(), heightMm.toByte(),
                0x00, 0x00,
                (weightRaw ushr 8).toByte(), weightRaw.toByte(),
                0xAA.toByte(),
                0x01, 0x05,
            ),
        )
    }

    /** 0x90 start measurement. Payload byte[2] = 0x01 enables BIA. */
    fun buildStartCommand(): ByteArray =
        buildFrame(CMD_START, byteArrayOf(0x01, 0x00, 0x01, 0x00))

    /** 0x99 acknowledgement for the 0x19 interim BIA frame. */
    fun buildInterimAck(): ByteArray = buildFrame(CMD_INTERIM_ACK, byteArrayOf(0x01))

    /** 0x14 live weight frame: weight u16be at [8:9], in 0.01 kg. */
    fun parseWeight(data: ByteArray): Double? {
        if (data.size < 12) return null
        val raw = uint16be(data, 8)
        return if (raw in 1..50_000) raw / 100.0 else null
    }

    /** 0x18 final BIA: weight [10:11], primary resistance [12:13], secondary [14:15]. */
    fun parseBiaFinal(data: ByteArray): BiaReading? {
        if (data.size < 16) return null
        val weightRaw = uint16be(data, 10)
        if (weightRaw !in 1..50_000) return null
        return BiaReading(weightRaw / 100.0, uint16be(data, 12))
    }

    /** 0x19 interim BIA: weight [11:12], primary resistance [13:14]. */
    fun parseBiaInterim(data: ByteArray): BiaReading? {
        if (data.size < 14) return null
        val weightRaw = uint16be(data, 11)
        if (weightRaw !in 1..50_000) return null
        return BiaReading(weightRaw / 100.0, uint16be(data, 13))
    }

    /** 0x11 start/stop frame; true when the scale reports a completed step-off. */
    fun isStop(data: ByteArray): Boolean =
        data.size > START_STOP_INDEX && (data[START_STOP_INDEX].toInt() and 0xFF) == 0x00

    /** 0x16 history-save ACK; true when the config was accepted. */
    fun isConfigAccepted(data: ByteArray): Boolean =
        data.size > 5 && (data[5].toInt() and 0xFF) == 0x01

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
}

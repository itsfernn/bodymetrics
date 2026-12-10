package com.bodymetrics.app.ble

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RenphoProtocolTest {

    private fun frame(cmd: Int, payload: ByteArray): ByteArray {
        val header = byteArrayOf(
            0x55,
            0xAA.toByte(),
            cmd.toByte(),
            ((payload.size shr 8) and 0xFF).toByte(),
            (payload.size and 0xFF).toByte(),
        )
        val body = header + payload
        val sum = body.fold(0) { acc, b -> (acc + (b.toInt() and 0xFF)) and 0xFF }
        return body + sum.toByte()
    }

    private fun u32(value: Long) = byteArrayOf(
        ((value shr 24) and 0xFF).toByte(),
        ((value shr 16) and 0xFF).toByte(),
        ((value shr 8) and 0xFF).toByte(),
        (value and 0xFF).toByte(),
    )

    private fun u16be(value: Int) = byteArrayOf(
        ((value shr 8) and 0xFF).toByte(),
        (value and 0xFF).toByte(),
    )

    @Test
    fun `start command checksum is valid`() {
        assertTrue(RenphoProtocol.isChecksumValid(RenphoProtocol.START_COMMAND))
    }

    @Test
    fun `parses final live frame weight and impedance`() {
        val payload = byteArrayOf(0x01) + u32(6230) + u16be(500)
        val parsed = RenphoProtocol.parseNotification(frame(0x14, payload))
        assertTrue(parsed is RenphoProtocol.Parsed.Live)
        val live = (parsed as RenphoProtocol.Parsed.Live).frame
        assertEquals(62.30, live.weightKg, 0.0001)
        assertEquals(500, live.impedanceOhm)
    }

    @Test
    fun `settling live frame is ignored`() {
        val payload = byteArrayOf(0x00) + u32(6230) + u16be(500)
        val parsed = RenphoProtocol.parseNotification(frame(0x14, payload))
        assertTrue(parsed is RenphoProtocol.Parsed.Unknown)
    }

    @Test
    fun `invalid checksum is rejected`() {
        val payload = byteArrayOf(0x01) + u32(6230) + u16be(500)
        val bytes = frame(0x14, payload)
        bytes[bytes.lastIndex] = (bytes.last() + 1).toByte()
        assertTrue(RenphoProtocol.parseNotification(bytes) is RenphoProtocol.Parsed.Unknown)
    }

    @Test
    fun `parses offline record`() {
        val payload = u32(6230) + u16be(500) + u32(3600)
        val parsed = RenphoProtocol.parseNotification(frame(0x15, payload))
        assertTrue(parsed is RenphoProtocol.Parsed.Offline)
        val record = (parsed as RenphoProtocol.Parsed.Offline).record
        assertEquals(62.30, record.weightKg, 0.0001)
        assertEquals(500, record.impedanceOhm)
        assertEquals(3600L, record.secondsAgo)
    }

    @Test
    fun `parses standard SI weight measurement`() {
        // flags 0x00 (SI, 0.005 kg resolution), raw 12500 -> 62.5 kg
        val raw = 12500
        val data = byteArrayOf(0x00, (raw and 0xFF).toByte(), ((raw shr 8) and 0xFF).toByte())
        assertEquals(62.5, RenphoProtocol.parseStandardWeight(data)!!, 0.001)
    }

    @Test
    fun `parses standard imperial weight measurement`() {
        // flags 0x01 (imperial, 0.01 lb resolution), raw 14000 -> 140 lb -> ~63.5 kg
        val raw = 14000
        val data = byteArrayOf(0x01, (raw and 0xFF).toByte(), ((raw shr 8) and 0xFF).toByte())
        assertEquals(63.50, RenphoProtocol.parseStandardWeight(data)!!, 0.05)
    }

    @Test
    fun `parses legacy renpho weight frame`() {
        val raw = 1600 // 80.0 kg * 20
        val data = byteArrayOf(0x2E, (raw and 0xFF).toByte(), ((raw shr 8) and 0xFF).toByte())
        assertEquals(80.0, RenphoProtocol.parseStandardWeight(data)!!, 0.001)
    }

    @Test
    fun `rejects too short frames`() {
        assertNull(RenphoProtocol.parseLiveFrame(byteArrayOf(0x55)))
        assertNull(RenphoProtocol.parseStandardWeight(byteArrayOf(0x00)))
    }
}

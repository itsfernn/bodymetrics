package com.bodymetrics.app.ble

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RenphoProtocolTest {

    private fun u16be(value: Int) = byteArrayOf(
        ((value shr 8) and 0xFF).toByte(),
        (value and 0xFF).toByte(),
    )

    @Test
    fun `lefu frame layout uses single-byte length and checksum`() {
        val frame = RenphoProtocol.buildFrame(0x14, byteArrayOf(1, 2, 3))
        assertArrayEquals(
            byteArrayOf(0x55, 0xAA.toByte(), 0x14, 0x00, 0x03, 0x01, 0x02, 0x03, 0x1C),
            frame,
        )
        assertTrue(RenphoProtocol.isChecksumValid(frame))
    }

    @Test
    fun `start command enables BIA`() {
        val frame = RenphoProtocol.buildStartCommand()
        assertTrue(RenphoProtocol.isChecksumValid(frame))
        assertEquals(0x90, RenphoProtocol.command(frame))
        // payload byte[2] = 0x01 turns on bio-impedance, not weight-only mode.
        assertEquals(0x01, frame[7].toInt())
    }

    @Test
    fun `profile command is a 0x97 frame with a valid checksum`() {
        val frame = RenphoProtocol.buildProfileCommand(epochSeconds = 1_700_000_000L)
        assertEquals(0x97, RenphoProtocol.command(frame))
        assertEquals(9, frame[4].toInt())
        assertTrue(RenphoProtocol.isChecksumValid(frame))
    }

    @Test
    fun `config command encodes sex, birthday, height and weight`() {
        val frame = RenphoProtocol.buildConfigCommand(
            isMale = true,
            birthday = LocalDate.of(1990, 6, 15),
            heightCm = 180.0,
            weightKg = 80.0,
        )
        assertEquals(0x96, RenphoProtocol.command(frame))
        assertTrue(RenphoProtocol.isChecksumValid(frame))
        assertEquals(0x11, frame[5].toInt())
        assertEquals(1990, RenphoProtocol.uint16be(frame, 6))
        assertEquals(6, frame[8].toInt())
        assertEquals(15, frame[9].toInt())
        assertEquals(1800, RenphoProtocol.uint16be(frame, 10))
        assertEquals(8000, RenphoProtocol.uint16be(frame, 14))
        assertEquals(0xAA, frame[16].toInt() and 0xFF)
    }

    @Test
    fun `parses 0x14 weight frame`() {
        val payload = ByteArray(7)
        u16be(6230).copyInto(payload, 3)
        val frame = RenphoProtocol.buildFrame(0x14, payload)
        assertEquals(62.30, RenphoProtocol.parseWeight(frame)!!, 0.0001)
    }

    @Test
    fun `parses 0x18 final BIA weight and resistance`() {
        val payload = ByteArray(11)
        u16be(8012).copyInto(payload, 5)
        u16be(512).copyInto(payload, 7)
        u16be(498).copyInto(payload, 9)
        val frame = RenphoProtocol.buildFrame(0x18, payload)
        val bia = RenphoProtocol.parseBiaFinal(frame)!!
        assertEquals(80.12, bia.weightKg, 0.0001)
        assertEquals(512, bia.resistanceOhm)
    }

    @Test
    fun `reassembles a fragmented notification pair`() {
        val first = byteArrayOf(0xAD.toByte(), 0x00, 0x00) + byteArrayOf(1, 2, 3)
        val cont = byteArrayOf(0xAF.toByte(), 0x00, 0x00) + byteArrayOf(4, 5)

        val (pending, frameFromFirst) = RenphoProtocol.reassemble(first, null)
        assertNull(frameFromFirst)
        val (stillPending, frame) = RenphoProtocol.reassemble(cont, pending)
        assertNull(stillPending)
        assertArrayEquals(byteArrayOf(1, 2, 3, 4, 5), frame)
    }

    @Test
    fun `passes a normal frame through reassembly`() {
        val data = RenphoProtocol.buildFrame(0x11, byteArrayOf(0))
        val (pending, frame) = RenphoProtocol.reassemble(data, null)
        assertNull(pending)
        assertArrayEquals(data, frame)
    }

    @Test
    fun `detects stop and accepted config`() {
        val stop = RenphoProtocol.buildFrame(0x11, ByteArray(4))
        assertTrue(RenphoProtocol.isStop(stop))

        val start = RenphoProtocol.buildFrame(0x11, byteArrayOf(1))
        assertFalse(RenphoProtocol.isStop(start))

        val accepted = RenphoProtocol.buildFrame(0x16, byteArrayOf(1))
        assertTrue(RenphoProtocol.isConfigAccepted(accepted))
        val rejected = RenphoProtocol.buildFrame(0x16, byteArrayOf(0))
        assertFalse(RenphoProtocol.isConfigAccepted(rejected))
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
        assertNull(RenphoProtocol.parseWeight(byteArrayOf(0x55)))
        assertNull(RenphoProtocol.parseBiaFinal(byteArrayOf(0x55)))
        assertNull(RenphoProtocol.parseStandardWeight(byteArrayOf(0x00)))
    }
}

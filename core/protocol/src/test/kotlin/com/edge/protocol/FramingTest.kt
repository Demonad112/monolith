package com.edge.protocol

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FramingTest {

    private fun hex(bytes: ByteArray): String = bytes.joinToString("") { "%02x".format(it) }
    private fun bytes(vararg ints: Int): ByteArray = ByteArray(ints.size) { ints[it].toByte() }

    @Test
    fun buildCommand_getBatteryLevel_exactBytes() {
        val frame = Framing.buildCommand(CommandNumber.GET_BATTERY_LEVEL, byteArrayOf(0), seq = 0)
        assertEquals("aa0800a823001a001725ee23", hex(frame))
    }

    @Test
    fun buildCommand_toggleRealtimeHr_exactBytes() {
        val frame = Framing.buildCommand(CommandNumber.TOGGLE_REALTIME_HR, byteArrayOf(1), seq = 7)
        assertEquals("aa0800a8230703011caaa6ca", hex(frame))
    }

    @Test
    fun buildCommand_envelopeShapeIsCorrect() {
        val frame = Framing.buildCommand(CommandNumber.GET_CLOCK, byteArrayOf(0), seq = 0)
        assertEquals(0xAA.toByte(), frame[0])
        val length = (frame[1].toInt() and 0xFF) or ((frame[2].toInt() and 0xFF) shl 8)
        assertEquals(frame.size, length + 4)
        assertEquals(PacketType.COMMAND.rawValue, frame[4].toInt() and 0xFF)
        assertEquals(0, frame[5].toInt() and 0xFF)
        assertEquals(CommandNumber.GET_CLOCK.rawValue, frame[6].toInt() and 0xFF)
    }

    @Test
    fun parse_realtimeData_heartRateAndRr() {
        val frame = bytes(
            0xaa, 0x12, 0x00, 0x7d, 0x28, 0x00, 0x00, 0xf1, 0x53, 0x65, 0x00, 0x00,
            0x3e, 0x02, 0x52, 0x03, 0x66, 0x03, 0x73, 0x8f, 0x40, 0xae,
        )
        val r = Framing.parseFrame(frame)
        assertTrue(r.ok)
        assertEquals(true, r.crcOk)
        assertEquals("REALTIME_DATA", r.typeName)
        assertEquals(1700000000, r.parsed["timestamp"])
        assertEquals(62, r.parsed["heart_rate"])
        assertEquals(listOf(850, 870), r.parsed["rr_intervals"])
    }

    @Test
    fun parse_eventBatteryLevel_socMvCharging() {
        val frame = bytes(
            0xaa, 0x1b, 0x00, 0xc0, 0x30, 0x00, 0x03, 0x00, 0x32, 0xf1, 0x53, 0x65,
            0x00, 0x00, 0x00, 0x00, 0x00, 0x6b, 0x03, 0x00, 0x00, 0xac, 0x0f, 0x00,
            0x00, 0x00, 0x01, 0xb8, 0xe1, 0x9c, 0x12,
        )
        val r = Framing.parseFrame(frame)
        assertTrue(r.ok)
        assertEquals(true, r.crcOk)
        assertEquals("EVENT", r.typeName)
        assertEquals("BATTERY_LEVEL(3)", r.parsed["event"])
        assertEquals(1700000050, r.parsed["event_timestamp"])
        assertEquals(87.5, r.parsed["battery_pct"] as Double, 1e-9)
        assertEquals(4012, r.parsed["battery_mV"])
        assertEquals(1, r.parsed["battery_charging"])
    }

    @Test
    fun parse_metadata_historyEnd() {
        val frame = bytes(
            0xaa, 0x15, 0x00, 0x16, 0x31, 0x00, 0x02, 0xff, 0xf0, 0x53, 0x65, 0x05,
            0x00, 0x00, 0x00, 0x00, 0x00, 0x40, 0xe2, 0x01, 0x00, 0x5a, 0x85, 0x0d, 0x5e,
        )
        val r = Framing.parseFrame(frame)
        assertTrue(r.ok)
        assertEquals(true, r.crcOk)
        assertEquals("METADATA", r.typeName)
        assertEquals("HISTORY_END(2)", r.parsed["meta_type"])
        assertEquals(1699999999, r.parsed["unix"])
        assertEquals(123456, r.parsed["trim_cursor"])
    }

    @Test
    fun parse_commandResponse_getBatteryLevel() {
        val frame = bytes(
            0xaa, 0x0b, 0x00, 0x97, 0x24, 0x00, 0x1a, 0x00, 0x00, 0x90, 0x03, 0x72,
            0x96, 0x86, 0x64,
        )
        val r = Framing.parseFrame(frame)
        assertTrue(r.ok)
        assertEquals(true, r.crcOk)
        assertEquals("COMMAND_RESPONSE", r.typeName)
        assertEquals("GET_BATTERY_LEVEL(26)", r.parsed["resp_cmd"])
        assertEquals(91.2, r.parsed["battery_pct"] as Double, 1e-9)
    }

    @Test
    fun parse_corruptedCrc_reportsCrcFalse() {
        val frame = bytes(
            0xaa, 0x12, 0x00, 0x7d, 0x28, 0x00, 0x00, 0xf1, 0x53, 0x65, 0x00, 0x00,
            0x3e, 0x02, 0x52, 0x03, 0x66, 0x03, 0x73, 0x8f, 0x40, 0xae,
        )
        frame[12] = (frame[12] + 1).toByte()
        val r = Framing.parseFrame(frame)
        assertTrue(r.ok)
        assertEquals(false, r.crcOk)
    }

    @Test
    fun parse_fragmentIsInvalid() {
        val r = Framing.parseFrame(bytes(0xaa, 0x12, 0x00))
        assertEquals(false, r.ok)
        assertEquals("INVALID/FRAGMENT", r.typeName)
        assertNull(r.crcOk)
    }

    @Test
    fun reassembler_splitFrameAcrossFragments() {
        val frame = Framing.buildCommand(CommandNumber.GET_BATTERY_LEVEL, byteArrayOf(0), seq = 0)
        val r = Reassembler()
        val cut = frame.size / 2
        assertTrue(r.feed(frame.copyOfRange(0, cut)).isEmpty())
        val done = r.feed(frame.copyOfRange(cut, frame.size))
        assertEquals(1, done.size)
        assertArrayEquals(frame, done[0])
    }

    @Test
    fun reassembler_twoFramesInOneFragment() {
        val a = Framing.buildCommand(CommandNumber.GET_BATTERY_LEVEL, byteArrayOf(0), seq = 0)
        val b = Framing.buildCommand(CommandNumber.GET_CLOCK, byteArrayOf(0), seq = 1)
        val r = Reassembler()
        val out = r.feed(a + b)
        assertEquals(2, out.size)
        assertArrayEquals(a, out[0])
        assertArrayEquals(b, out[1])
    }

    @Test
    fun reassembler_dropsLeadingGarbageBeforeSof() {
        val frame = Framing.buildCommand(CommandNumber.GET_BATTERY_LEVEL, byteArrayOf(0), seq = 0)
        val r = Reassembler()
        val out = r.feed(byteArrayOf(0x00, 0x11, 0x22) + frame)
        assertEquals(1, out.size)
        assertArrayEquals(frame, out[0])
    }

    @Test
    fun enums_fromRawRoundTrip() {
        assertEquals(PacketType.REALTIME_DATA, PacketType.fromRaw(40))
        assertEquals(EventNumber.BATTERY_LEVEL, EventNumber.fromRaw(3))
        assertEquals(MetadataType.HISTORY_END, MetadataType.fromRaw(2))
        assertEquals(CommandNumber.RUN_HAPTICS_PATTERN, CommandNumber.fromRaw(79))
        assertNull(PacketType.fromRaw(999))
        assertNotNull(CommandNumber.fromRaw(26))
    }

    @Test
    fun extractStreams_hrAndRrFromRealtime() {
        val frame = bytes(
            0xaa, 0x12, 0x00, 0x7d, 0x28, 0x00, 0x00, 0xf1, 0x53, 0x65, 0x00, 0x00,
            0x3e, 0x02, 0x52, 0x03, 0x66, 0x03, 0x73, 0x8f, 0x40, 0xae,
        )
        val parsed = Framing.parseFrame(frame)
        val streams = extractStreams(listOf(parsed), deviceClockRef = 1700000000, wallClockRef = 1700000000)
        assertEquals(1, streams.hr.size)
        assertEquals(HrSample(ts = 1700000000, bpm = 62), streams.hr[0])
        assertEquals(2, streams.rr.size)
        assertEquals(RrInterval(ts = 1700000000, rrMs = 850), streams.rr[0])
        assertEquals(RrInterval(ts = 1700000000, rrMs = 870), streams.rr[1])
    }
}

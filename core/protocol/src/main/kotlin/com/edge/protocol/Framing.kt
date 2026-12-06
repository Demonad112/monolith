package com.edge.protocol

private fun ByteArray.u8(off: Int): Int? = if (off + 1 <= size) this[off].toInt() and 0xFF else null

private fun ByteArray.u16(off: Int): Int? =
    if (off + 2 <= size) (this[off].toInt() and 0xFF) or ((this[off + 1].toInt() and 0xFF) shl 8) else null

private fun ByteArray.u32(off: Int): Long? {
    if (off + 4 > size) return null
    return (this[off].toLong() and 0xFFL) or
        ((this[off + 1].toLong() and 0xFFL) shl 8) or
        ((this[off + 2].toLong() and 0xFFL) shl 16) or
        ((this[off + 3].toLong() and 0xFFL) shl 24)
}

class Reassembler {
    private val buf = ArrayList<Byte>()

    fun feed(fragment: ByteArray): List<ByteArray> {
        for (b in fragment) buf.add(b)
        val out = ArrayList<ByteArray>()
        while (true) {
            val sof = buf.indexOfFirst { it == 0xAA.toByte() }
            if (sof < 0) {
                buf.clear()
                break
            }
            if (sof > 0) {
                repeat(sof) { buf.removeAt(0) }
            }
            if (buf.size < 4) break
            val length = (buf[1].toInt() and 0xFF) or ((buf[2].toInt() and 0xFF) shl 8)
            val total = length + 4
            if (buf.size < total) break
            val frame = ByteArray(total) { buf[it] }
            out.add(frame)
            repeat(total) { buf.removeAt(0) }
        }
        return out
    }
}

private data class FrameCheck(
    val ok: Boolean,
    val length: Int? = null,
    val headerCrcOk: Boolean? = null,
    val crc32Ok: Boolean? = null,
)

object Framing {

    private fun verifyWhoop4(frame: ByteArray): FrameCheck {
        if (frame.size < 8 || frame[0] != 0xAA.toByte()) return FrameCheck(ok = false)
        val length = (frame[1].toInt() and 0xFF) or ((frame[2].toInt() and 0xFF) shl 8)
        val headerOk = Crc.crc8(byteArrayOf(frame[1], frame[2])) == (frame[3].toInt() and 0xFF)
        var crc32Ok: Boolean? = null
        if (length in 7..(frame.size - 4)) {
            val inner = frame.copyOfRange(4, length)
            val want = Crc.crc32(inner)
            val got = frame.u32(length) ?: 0L
            crc32Ok = want == got
        }
        return FrameCheck(ok = headerOk && (crc32Ok == true), length = length, headerCrcOk = headerOk, crc32Ok = crc32Ok)
    }

    private fun verifyWhoop5(frame: ByteArray): FrameCheck {
        if (frame.size < 12 || frame[0] != 0xAA.toByte()) return FrameCheck(ok = false)
        val declaredLength = (frame[2].toInt() and 0xFF) or ((frame[3].toInt() and 0xFF) shl 8)
        if (declaredLength < 4) return FrameCheck(ok = false, length = declaredLength)
        val total = declaredLength + 8

        val wantHeader = Crc.crc16Modbus(frame.copyOfRange(0, 6))
        val gotHeader = (frame[6].toInt() and 0xFF) or ((frame[7].toInt() and 0xFF) shl 8)
        val headerOk = wantHeader == gotHeader

        var crc32Ok: Boolean? = null
        if (frame.size >= total) {
            val payloadEnd = total - 4
            val payload = frame.copyOfRange(8, payloadEnd)
            val want = Crc.crc32(payload)
            val got = frame.u32(payloadEnd) ?: 0L
            crc32Ok = want == got
        }
        return FrameCheck(ok = headerOk && (crc32Ok == true), length = declaredLength, headerCrcOk = headerOk, crc32Ok = crc32Ok)
    }

    private fun typeName(t: Int): String = when (t) {
        PuffinPacketType.PUFFIN_COMMAND_RESPONSE -> "COMMAND_RESPONSE"
        PuffinPacketType.PUFFIN_METADATA -> "METADATA"
        else -> PacketType.fromRaw(t)?.name ?: "type$t"
    }

    private fun eventLabel(v: Int): String =
        EventNumber.fromRaw(v)?.let { "${it.name}($v)" } ?: hexLabel(v)

    private fun metaLabel(v: Int): String =
        MetadataType.fromRaw(v)?.let { "${it.name}($v)" } ?: hexLabel(v)

    private fun commandLabel(v: Int): String =
        CommandNumber.fromRaw(v)?.let { "${it.name}($v)" } ?: hexLabel(v)

    private fun hexLabel(v: Int): String = "0x%02X(%d)".format(v, v)

    fun parseFrame(frame: ByteArray, family: DeviceFamily = DeviceFamily.WHOOP4): ParsedFrame =
        when (family) {
            DeviceFamily.WHOOP4 -> parseWhoop4(frame)
            DeviceFamily.WHOOP5 -> parseWhoop5(frame)
        }

    private fun parseWhoop4(frame: ByteArray): ParsedFrame {
        if (frame.size < 8 || frame[0] != 0xAA.toByte()) return ParsedFrame.invalid()

        val check = verifyWhoop4(frame)
        val length = check.length
        val crcOk = check.crc32Ok

        val t = frame[4].toInt() and 0xFF
        val name = typeName(t)
        val parsed = LinkedHashMap<String, Any?>()

        when (name) {
            "REALTIME_DATA" -> decodeRealtime(frame, parsed)
            "EVENT" -> decodeEvent(frame, length, parsed)
            "COMMAND_RESPONSE" -> decodeCommandResponse(frame, length, parsed)
            "METADATA" -> decodeMetadata(frame, length, parsed)
            else -> Unit
        }

        return ParsedFrame(ok = true, crcOk = crcOk, typeName = name, parsed = parsed)
    }

    private fun parseWhoop5(frame: ByteArray): ParsedFrame {
        if (frame.size < 12 || frame[0] != 0xAA.toByte()) return ParsedFrame.invalid()
        val check = verifyWhoop5(frame)
        val innerStart = 8
        val t = frame[innerStart].toInt() and 0xFF
        val name = typeName(t)
        return ParsedFrame(ok = true, crcOk = check.crc32Ok, typeName = name, parsed = emptyMap())
    }

    private fun decodeRealtime(frame: ByteArray, parsed: MutableMap<String, Any?>) {
        frame.u32(6)?.let { parsed["timestamp"] = it.toInt() }
        frame.u16(10)?.let { parsed["subseconds"] = it }
        frame.u8(12)?.let { parsed["heart_rate"] = it }
        val rrn = frame.u8(13) ?: 0
        parsed["rr_count"] = rrn
        val rrs = ArrayList<Int>()
        for (i in 0 until rrn) {
            val v = frame.u16(14 + i * 2)
            if (v != null && v > 0) rrs.add(v)
        }
        parsed["rr_intervals"] = rrs
    }

    private fun decodeEvent(frame: ByteArray, length: Int?, parsed: MutableMap<String, Any?>) {
        val evVal = frame.u8(6) ?: return
        parsed["event"] = eventLabel(evVal)
        frame.u32(8)?.let { parsed["event_timestamp"] = it.toInt() }

        if (EventNumber.fromRaw(evVal) == EventNumber.BATTERY_LEVEL && length != null) {
            frame.u16(17)?.let { raw -> if (raw <= 1100) parsed["battery_pct"] = raw.toDouble() / 10.0 }
            frame.u16(21)?.let { mv -> if (mv in 3000..4300) parsed["battery_mV"] = mv }
            frame.u8(26)?.let { ch -> if (ch <= 1) parsed["battery_charging"] = ch and 1 }
        }
    }

    private fun decodeCommandResponse(frame: ByteArray, length: Int?, parsed: MutableMap<String, Any?>) {
        if (length == null) return
        val payEnd = minOf(length, frame.size)
        if (payEnd < 7) return
        val pay = frame.copyOfRange(7, payEnd)
        val cmd = frame.u8(6) ?: return
        parsed["resp_cmd"] = commandLabel(cmd)
        when (CommandNumber.fromRaw(cmd)) {
            CommandNumber.GET_BATTERY_LEVEL -> {
                if (pay.size >= 4) {
                    val v = (pay[2].toInt() and 0xFF) or ((pay[3].toInt() and 0xFF) shl 8)
                    parsed["battery_pct"] = v.toDouble() / 10.0
                }
            }
            CommandNumber.GET_CLOCK -> {
                if (pay.size >= 6) {
                    val v = (pay[2].toLong() and 0xFFL) or
                        ((pay[3].toLong() and 0xFFL) shl 8) or
                        ((pay[4].toLong() and 0xFFL) shl 16) or
                        ((pay[5].toLong() and 0xFFL) shl 24)
                    parsed["clock"] = v.toInt()
                }
            }
            else -> Unit
        }
    }

    private fun decodeMetadata(frame: ByteArray, length: Int?, parsed: MutableMap<String, Any?>) {
        val mt = frame.u8(6) ?: return
        parsed["meta_type"] = metaLabel(mt)
        if (length == null) return
        val payEnd = minOf(length, frame.size)
        if (payEnd <= 7) return
        val pay = frame.copyOfRange(7, payEnd)
        if (pay.size >= 14) {
            val unix = (pay[0].toLong() and 0xFFL) or ((pay[1].toLong() and 0xFFL) shl 8) or
                ((pay[2].toLong() and 0xFFL) shl 16) or ((pay[3].toLong() and 0xFFL) shl 24)
            val ss = (pay[4].toInt() and 0xFF) or ((pay[5].toInt() and 0xFF) shl 8)
            val trim = (pay[10].toLong() and 0xFFL) or ((pay[11].toLong() and 0xFFL) shl 8) or
                ((pay[12].toLong() and 0xFFL) shl 16) or ((pay[13].toLong() and 0xFFL) shl 24)
            parsed["unix"] = unix.toInt()
            parsed["subsec"] = ss
            parsed["trim_cursor"] = trim.toInt()
        }
    }

    fun buildCommand(cmd: CommandNumber, payload: ByteArray = byteArrayOf(0), seq: Int = 0): ByteArray {
        val inner = ByteArray(3 + payload.size)
        inner[0] = PacketType.COMMAND.rawValue.toByte()
        inner[1] = (seq and 0xFF).toByte()
        inner[2] = (cmd.rawValue and 0xFF).toByte()
        System.arraycopy(payload, 0, inner, 3, payload.size)

        val length = inner.size + 4
        val lenLo = (length and 0xFF).toByte()
        val lenHi = ((length ushr 8) and 0xFF).toByte()
        val headerCrc = Crc.crc8(byteArrayOf(lenLo, lenHi)).toByte()
        val trailer = Crc.crc32(inner)

        val frame = ByteArray(1 + 2 + 1 + inner.size + 4)
        var i = 0
        frame[i++] = 0xAA.toByte()
        frame[i++] = lenLo
        frame[i++] = lenHi
        frame[i++] = headerCrc
        System.arraycopy(inner, 0, frame, i, inner.size)
        i += inner.size
        frame[i++] = (trailer and 0xFFL).toByte()
        frame[i++] = ((trailer ushr 8) and 0xFFL).toByte()
        frame[i++] = ((trailer ushr 16) and 0xFFL).toByte()
        frame[i] = ((trailer ushr 24) and 0xFFL).toByte()
        return frame
    }
}

package com.edge.protocol

private fun ByteArray.histU8(off: Int): Int? = if (off + 1 <= size) this[off].toInt() and 0xFF else null

private fun ByteArray.histU16(off: Int): Int? =
    if (off + 2 <= size) (this[off].toInt() and 0xFF) or ((this[off + 1].toInt() and 0xFF) shl 8) else null

private fun ByteArray.histU32(off: Int): Long? {
    if (off + 4 > size) return null
    return (this[off].toLong() and 0xFFL) or
        ((this[off + 1].toLong() and 0xFFL) shl 8) or
        ((this[off + 2].toLong() and 0xFFL) shl 16) or
        ((this[off + 3].toLong() and 0xFFL) shl 24)
}

private fun ByteArray.histF32(off: Int): Double? {
    val bits = histU32(off) ?: return null
    return Float.fromBits(bits.toInt()).toDouble()
}

private data class HistVersion(
    val unixOff: Int,
    val hrOff: Int,
    val rrCountOff: Int,
    val rrFirstOff: Int,
    val spo2RedOff: Int? = null,
    val spo2IrOff: Int? = null,
    val skinTempRawOff: Int? = null,
    val respRateRawOff: Int? = null,
    val gravityXOff: Int? = null,
    val gravityYOff: Int? = null,
    val gravityZOff: Int? = null,
)

private val HIST_V24 = HistVersion(
    unixOff = 11,
    hrOff = 21,
    rrCountOff = 22,
    rrFirstOff = 23,
    spo2RedOff = 68,
    spo2IrOff = 70,
    skinTempRawOff = 72,
    respRateRawOff = 80,
    gravityXOff = 40,
    gravityYOff = 44,
    gravityZOff = 48,
)

private val HIST_V5 = HistVersion(
    unixOff = 11,
    hrOff = 21,
    rrCountOff = 22,
    rrFirstOff = 23,
)

private fun histVersionLayout(version: Int): HistVersion? = when (version) {
    24, 12 -> HIST_V24
    5, 7, 9 -> HIST_V5
    else -> null
}

fun decodeHistorical(frame: ByteArray, family: DeviceFamily = DeviceFamily.WHOOP4): Map<String, Any?>? {
    if (family != DeviceFamily.WHOOP4) return null
    if (frame.size < 8 || frame[0] != 0xAA.toByte()) return null

    val checked = Framing.parseFrame(frame, family)
    if (!checked.ok || checked.crcOk == false) return null
    if (frame[4].toInt() and 0xFF != PacketType.HISTORICAL_DATA.rawValue) return null

    val version = frame[5].toInt() and 0xFF
    val layout = histVersionLayout(version) ?: return null

    val out = LinkedHashMap<String, Any?>()
    out["hist_version"] = version

    frame.histU32(layout.unixOff)?.let { out["unix"] = it.toInt() }
    frame.histU8(layout.hrOff)?.let { out["heart_rate"] = it }
    val rrn = frame.histU8(layout.rrCountOff) ?: 0
    out["rr_count"] = rrn

    val rrVals = ArrayList<Int>()
    for (i in 0 until minOf(rrn, 4)) {
        val v = frame.histU16(layout.rrFirstOff + i * 2)
        if (v != null && v != 0) rrVals.add(v)
    }
    out["rr_intervals"] = rrVals

    layout.spo2RedOff?.let { off -> frame.histU16(off)?.let { out["spo2_red"] = it } }
    layout.spo2IrOff?.let { off -> frame.histU16(off)?.let { out["spo2_ir"] = it } }
    layout.skinTempRawOff?.let { off -> frame.histU16(off)?.let { out["skin_temp_raw"] = it } }
    layout.respRateRawOff?.let { off -> frame.histU16(off)?.let { out["resp_rate_raw"] = it } }
    layout.gravityXOff?.let { off -> frame.histF32(off)?.let { out["gravity_x"] = it } }
    layout.gravityYOff?.let { off -> frame.histF32(off)?.let { out["gravity_y"] = it } }
    layout.gravityZOff?.let { off -> frame.histF32(off)?.let { out["gravity_z"] = it } }

    return out
}

sealed class HistoricalMeta {
    object Start : HistoricalMeta()
    data class End(val unix: Long, val trim: Long) : HistoricalMeta()
    object Complete : HistoricalMeta()
    object Other : HistoricalMeta()
}

fun classifyHistoricalMeta(p: ParsedFrame): HistoricalMeta {
    if (!p.ok || p.crcOk == false) return HistoricalMeta.Other
    if (p.typeName != "METADATA") return HistoricalMeta.Other
    val metaName = p.parsed["meta_type"] as? String ?: return HistoricalMeta.Other
    return when {
        metaName.startsWith("HISTORY_START") -> HistoricalMeta.Start
        metaName.startsWith("HISTORY_COMPLETE") -> HistoricalMeta.Complete
        metaName.startsWith("HISTORY_END") -> {
            val unix = p.parsed.intOrNull("unix")
            val trim = p.parsed.intOrNull("trim_cursor")
            if (unix == null || trim == null) HistoricalMeta.Other
            else HistoricalMeta.End(unix = unix.toLong() and 0xFFFFFFFFL, trim = trim.toLong() and 0xFFFFFFFFL)
        }
        else -> HistoricalMeta.Other
    }
}

fun extractHistoricalStreams(
    rawFrames: List<ByteArray>,
    deviceClockRef: Int,
    wallClockRef: Int,
    family: DeviceFamily = DeviceFamily.WHOOP4,
): StreamBatch {
    fun wall(deviceTs: Int?): Int? = if (deviceTs == null) null else wallClockRef + (deviceTs - deviceClockRef)

    val hr = ArrayList<HrRow>()
    val rr = ArrayList<RrRow>()
    val spo2 = ArrayList<Spo2Row>()
    val skinTemp = ArrayList<SkinTempRow>()
    val resp = ArrayList<RespRow>()
    val gravity = ArrayList<GravityRow>()
    val events = ArrayList<EventEntry>()
    val battery = ArrayList<BatteryRow>()

    for (frame in rawFrames) {
        val t = if (frame.size > 4) frame[4].toInt() and 0xFF else -1
        when (t) {
            PacketType.HISTORICAL_DATA.rawValue -> {
                val p = decodeHistorical(frame, family) ?: continue
                val ts = p.intOrNull("unix")?.toLong() ?: continue
                p.intOrNull("heart_rate")?.let { bpm -> if (bpm != 0) hr.add(HrRow(ts, bpm)) }
                @Suppress("UNCHECKED_CAST")
                (p["rr_intervals"] as? List<Int>)?.forEach { rrMs -> rr.add(RrRow(ts, rrMs)) }
                p.intOrNull("spo2_red")?.let { red ->
                    spo2.add(Spo2Row(ts, red = red, ir = p.intOrNull("spo2_ir") ?: 0))
                }
                p.intOrNull("skin_temp_raw")?.let { raw -> skinTemp.add(SkinTempRow(ts, raw)) }
                p.intOrNull("resp_rate_raw")?.let { raw -> resp.add(RespRow(ts, raw)) }
                p.doubleOrNull("gravity_x")?.let { gx ->
                    gravity.add(
                        GravityRow(
                            ts,
                            x = gx,
                            y = p.doubleOrNull("gravity_y") ?: 0.0,
                            z = p.doubleOrNull("gravity_z") ?: 0.0,
                        ),
                    )
                }
            }
            PacketType.REALTIME_RAW_DATA.rawValue -> {
                val parsed = Framing.parseFrame(frame, family)
                if (!parsed.ok || parsed.crcOk == false) continue
                val ts = wall(parsed.parsed.intOrNull("timestamp")) ?: continue
                parsed.parsed.intOrNull("heart_rate")?.let { bpm -> hr.add(HrRow(ts.toLong(), bpm)) }
                @Suppress("UNCHECKED_CAST")
                (parsed.parsed["rr_intervals"] as? List<Int>)?.forEach { rrMs ->
                    rr.add(RrRow(ts.toLong(), rrMs))
                }
            }
            PacketType.EVENT.rawValue -> {
                val parsed = Framing.parseFrame(frame, family)
                if (!parsed.ok || parsed.crcOk == false) continue
                val ts = parsed.parsed.intOrNull("event_timestamp")?.toLong() ?: continue
                val kind = (parsed.parsed["event"] as? String) ?: ""
                if (kind.startsWith("BATTERY_LEVEL")) appendHistBattery(battery, ts, parsed.parsed)
                val payload = LinkedHashMap(parsed.parsed)
                payload.remove("event")
                payload.remove("event_timestamp")
                events.add(EventEntry(ts, kind, StreamPersistence.encodePayload(payload)))
            }
            PacketType.COMMAND_RESPONSE.rawValue -> {
                val parsed = Framing.parseFrame(frame, family)
                if (!parsed.ok || parsed.crcOk == false) continue
                appendHistBattery(battery, wallClockRef.toLong(), parsed.parsed)
            }
            else -> Unit
        }
    }

    return StreamBatch(
        hr = hr, rr = rr, events = events, battery = battery,
        spo2 = spo2, skinTemp = skinTemp, resp = resp, gravity = gravity,
    )
}

private fun appendHistBattery(out: MutableList<BatteryRow>, ts: Long, p: Map<String, Any?>) {
    val soc = p.doubleOrNull("battery_pct")
    val mv = p.intOrNull("battery_mV")
    if (soc == null && mv == null) return
    val charging = p.intOrNull("battery_charging")?.let { it != 0 }
    out.add(BatteryRow(ts = ts, soc = soc, mv = mv, charging = charging))
}

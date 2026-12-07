package com.edge.data

import com.edge.analytics.HrSamplePoint
import com.edge.analytics.HrvAnalyzer
import com.edge.analytics.ReadinessEngine
import com.edge.analytics.WorkoutAnalytics
import com.edge.data.db.BatterySampleEntity
import com.edge.data.db.DailyMetricEntity
import com.edge.data.db.DeviceEntity
import com.edge.data.db.EdgeDatabase
import com.edge.data.db.GravitySampleEntity
import com.edge.data.db.HrSampleEntity
import com.edge.data.db.RespSampleEntity
import com.edge.data.db.RrIntervalEntity
import com.edge.data.db.SkinTempSampleEntity
import com.edge.data.db.Spo2SampleEntity
import com.edge.data.db.TelemetryDao
import com.edge.data.db.WorkoutEntity
import com.edge.data.export.DataExporter
import com.edge.data.importer.WhoopCsvImporter
import com.edge.protocol.StreamBatch
import com.edge.protocol.Streams
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt
import kotlin.math.sqrt

class EdgeRepository(val database: EdgeDatabase) {

    val dao: TelemetryDao = database.telemetryDao()
    val csvImporter = WhoopCsvImporter(dao)
    val exporter = DataExporter(database)

    suspend fun persistLiveStreams(deviceId: String, streams: Streams) {
        if (streams.hr.isNotEmpty()) {
            dao.insertHrSamples(
                streams.hr.map { HrSampleEntity(deviceId, it.ts.toLong() * 1000L, it.bpm) },
            )
        }
        if (streams.rr.isNotEmpty()) {
            dao.insertRrIntervals(
                streams.rr.map { RrIntervalEntity(deviceId, it.ts.toLong() * 1000L, it.rrMs, isValid = it.rrMs in 300..2000) },
            )
        }
        for (b in streams.battery) {
            val pct = b.soc?.roundToInt()?.coerceIn(0, 100) ?: continue
            dao.insertBatterySample(
                BatterySampleEntity(
                    deviceId = deviceId,
                    epochMs = b.ts.toLong() * 1000L,
                    percent = pct,
                    isCharging = b.charging ?: false,
                ),
            )
        }
    }

    suspend fun persistHistoricalBatch(deviceId: String, batch: StreamBatch) {
        if (batch.hr.isNotEmpty()) {
            dao.insertHrSamples(
                batch.hr.map { HrSampleEntity(deviceId, it.ts * 1000L, it.bpm) },
            )
        }
        if (batch.rr.isNotEmpty()) {
            dao.insertRrIntervals(
                batch.rr.map { RrIntervalEntity(deviceId, it.ts * 1000L, it.rrMs, isValid = it.rrMs in 300..2000) },
            )
        }
        if (batch.spo2.isNotEmpty()) {
            val rows = batch.spo2.mapNotNull { row ->
                if (row.ir <= 0 || row.red <= 0) return@mapNotNull null
                val pct = (110.0 - 25.0 * (row.red.toDouble() / row.ir.toDouble())).coerceIn(70.0, 100.0)
                Spo2SampleEntity(deviceId, row.ts * 1000L, pct)
            }
            if (rows.isNotEmpty()) dao.insertSpo2Samples(rows)
        }
        if (batch.skinTemp.isNotEmpty()) {
            val rows = batch.skinTemp.mapNotNull { row ->
                if (row.raw <= 0) return@mapNotNull null
                val celsius = if (row.raw in 2500..4500) row.raw / 100.0 else row.raw.toDouble()
                if (celsius !in 25.0..45.0) return@mapNotNull null
                SkinTempSampleEntity(deviceId, row.ts * 1000L, celsius)
            }
            if (rows.isNotEmpty()) dao.insertSkinTempSamples(rows)
        }
        if (batch.resp.isNotEmpty()) {
            val rows = batch.resp.mapNotNull { row ->
                if (row.raw <= 0) return@mapNotNull null
                val bpm = if (row.raw in 400..6000) row.raw / 100.0 else row.raw.toDouble()
                if (bpm !in 4.0..60.0) return@mapNotNull null
                RespSampleEntity(deviceId, row.ts * 1000L, bpm)
            }
            if (rows.isNotEmpty()) dao.insertRespSamples(rows)
        }
        if (batch.gravity.isNotEmpty()) {
            dao.insertGravitySamples(
                batch.gravity.map { row ->
                    val fx = row.x.toFloat()
                    val fy = row.y.toFloat()
                    val fz = row.z.toFloat()
                    GravitySampleEntity(
                        deviceId = deviceId,
                        epochMs = row.ts * 1000L,
                        x = fx,
                        y = fy,
                        z = fz,
                        magnitude = sqrt(fx * fx + fy * fy + fz * fz),
                    )
                },
            )
        }
        for (b in batch.battery) {
            val pct = b.soc?.roundToInt()?.coerceIn(0, 100) ?: continue
            dao.insertBatterySample(
                BatterySampleEntity(
                    deviceId = deviceId,
                    epochMs = b.ts * 1000L,
                    percent = pct,
                    isCharging = b.charging ?: false,
                ),
            )
        }
    }

    suspend fun recordDeviceSync(
        deviceId: String,
        family: String,
        macAddress: String,
        name: String,
        firmware: String = "",
    ) {
        dao.upsertDevice(
            DeviceEntity(
                deviceId = deviceId,
                family = family,
                macAddress = macAddress,
                name = name,
                firmware = firmware,
                lastSyncEpochMs = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun recomputeToday(deviceId: String, userAgeYears: Int = 30): DailyMetricEntity? {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val dayStartMs = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val dayEndMs = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val baselineStartMs = today.minusDays(14).atStartOfDay(zone).toInstant().toEpochMilli()

        val hrRows = dao.getHrRange(dayStartMs, dayEndMs)
        val rrRows = dao.getRrRange(dayStartMs, dayEndMs)
        if (hrRows.isEmpty() && rrRows.isEmpty()) return null

        val trailing = dao.getRecentDailyMetrics(60)
            .filter { it.dayIso < today.toString() }
            .sortedBy { it.dayIso }

        val hrvToday = HrvAnalyzer.computeRmssdMs(rrRows.map { it.rrMs.toDouble() })
            ?: trailing.lastOrNull()?.hrvRmssdMs
            ?: 60.0

        val hrvBaseline = HrvAnalyzer.computeBaseline(
            todayRmssdMs = hrvToday,
            trailing60dRmssdMs = trailing.map { it.hrvRmssdMs },
            trailing7dRmssdMs = trailing.takeLast(7).map { it.hrvRmssdMs },
        )

        val rhrToday = if (hrRows.isNotEmpty()) {
            hrRows.map { it.bpm }.sorted().take((hrRows.size * 0.10).toInt().coerceAtLeast(1)).average()
        } else {
            trailing.lastOrNull()?.rhrBpm ?: 55.0
        }
        val trailingRhr = trailing.map { it.rhrBpm }
        val rhrMean = if (trailingRhr.isNotEmpty()) trailingRhr.average() else rhrToday
        val rhrSd = if (trailingRhr.size >= 2) {
            sqrt(trailingRhr.sumOf { (it - rhrMean) * (it - rhrMean) } / (trailingRhr.size - 1)).coerceAtLeast(1.5)
        } else {
            2.5
        }
        val rhrZ = (rhrToday - rhrMean) / rhrSd

        val todayTemps = dao.getSkinTempRange(dayStartMs, dayEndMs).map { it.celsius }
        val baseTemps = dao.getSkinTempRange(baselineStartMs, dayStartMs).map { it.celsius }
        val skinTempDeltaC = if (todayTemps.isNotEmpty() && baseTemps.isNotEmpty()) {
            todayTemps.average() - baseTemps.average()
        } else {
            0.0
        }

        val todayResps = dao.getRespRange(dayStartMs, dayEndMs).map { it.breathsPerMin }
        val baseResps = dao.getRespRange(baselineStartMs, dayStartMs).map { it.breathsPerMin }
        val respRateDeltaBpm = if (todayResps.isNotEmpty() && baseResps.isNotEmpty()) {
            todayResps.average() - baseResps.average()
        } else {
            0.0
        }

        val hrMax = ReadinessEngine.tanakaHrMax(userAgeYears).toDouble()
        val hrPoints = hrRows.map { HrSamplePoint(it.epochMs, it.bpm) }
        val trimp = ReadinessEngine.computeTrimp(hrPoints, rhrToday, hrMax)
        val strain = ReadinessEngine.trimpToStrain(trimp)

        val acwrRes = ReadinessEngine.computeAcwr(trailing.takeLast(27).map { it.trimp } + trimp)
        val sleepPerf = trailing.lastOrNull()?.sleepPerfPct ?: 85.0
        val sleepDebt = trailing.lastOrNull()?.sleepDebtMin ?: 0.0
        val circ = trailing.lastOrNull()?.circadianConsistencyPct ?: 88.0

        val readiness = ReadinessEngine.computeReadiness(
            hrvZScore = hrvBaseline.zScore,
            rhrZScore = rhrZ,
            sleepPerfPct = sleepPerf,
            skinTempDeltaC = skinTempDeltaC,
            respRateDeltaBpm = respRateDeltaBpm,
            acwr = acwrRes,
        )

        val entity = DailyMetricEntity(
            deviceId = deviceId,
            dayIso = today.toString(),
            recoveryScorePct = readiness.recoveryScorePct,
            hrvRmssdMs = hrvToday,
            hrvZScore = hrvBaseline.zScore,
            hrvCv7dPct = hrvBaseline.cv7dPercent,
            rhrBpm = rhrToday,
            rhrZScore = rhrZ,
            strainScore = strain,
            trimp = trimp,
            acuteLoad7d = acwrRes?.acuteLoad7d ?: trimp,
            chronicLoad28d = acwrRes?.chronicLoad28d ?: trimp,
            acwr = acwrRes?.acwr ?: 1.0,
            sleepPerfPct = sleepPerf,
            sleepDebtMin = sleepDebt,
            circadianConsistencyPct = circ,
            skinTempDeltaC = skinTempDeltaC,
            respRateDeltaBpm = respRateDeltaBpm,
            illnessRiskFlag = readiness.illnessAnomaly.level.name,
        )
        dao.upsertDailyMetrics(listOf(entity))

        val detectedWorkouts = WorkoutAnalytics.detectWorkouts(hrPoints, rhrToday, hrMax)
        if (detectedWorkouts.isNotEmpty()) {
            dao.upsertWorkouts(
                detectedWorkouts.map { w ->
                    WorkoutEntity(
                        deviceId = deviceId,
                        startEpochMs = w.startEpochMs,
                        endEpochMs = w.endEpochMs,
                        sport = "Auto-Detected Training",
                        avgHrBpm = w.avgHrBpm,
                        maxHrBpm = w.maxHrBpm,
                        strainScore = w.strainScore,
                        trimp = w.trimp,
                        zone1Sec = w.zones.zone1Sec,
                        zone2Sec = w.zones.zone2Sec,
                        zone3Sec = w.zones.zone3Sec,
                        zone4Sec = w.zones.zone4Sec,
                        zone5Sec = w.zones.zone5Sec,
                        hrRecovery60Bpm = w.hrRecovery60Bpm,
                        hrRecovery120Bpm = w.hrRecovery120Bpm,
                        source = "AUTO",
                    )
                },
            )
        }

        return entity
    }
}

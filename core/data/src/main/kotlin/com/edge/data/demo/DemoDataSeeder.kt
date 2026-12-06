package com.edge.data.demo

import com.edge.analytics.HrvAnalyzer
import com.edge.analytics.ReadinessEngine
import com.edge.data.db.BatterySampleEntity
import com.edge.data.db.DailyMetricEntity
import com.edge.data.db.DeviceEntity
import com.edge.data.db.HrSampleEntity
import com.edge.data.db.SleepSessionEntity
import com.edge.data.db.TelemetryDao
import com.edge.data.db.WorkoutEntity
import java.time.LocalDate
import kotlin.math.sin

object DemoDataSeeder {

    const val DEMO_DEVICE_ID = "demo-whoop-50"

    suspend fun seedIfEmpty(dao: TelemetryDao) {
        if (dao.countDailyMetrics() > 0) return

        val now = System.currentTimeMillis()
        dao.upsertDevice(
            DeviceEntity(
                deviceId = DEMO_DEVICE_ID,
                family = "WHOOP5",
                macAddress = "DE:MO:50:ED:GE:01",
                name = "WHOOP 5.0 (Demo)",
                firmware = "50.35.2.0",
                lastSyncEpochMs = now,
            ),
        )
        dao.insertBatterySample(BatterySampleEntity(DEMO_DEVICE_ID, now, percent = 84, isCharging = false))

        val today = LocalDate.now()
        val dailyList = mutableListOf<DailyMetricEntity>()
        val sleepList = mutableListOf<SleepSessionEntity>()
        val workoutList = mutableListOf<WorkoutEntity>()
        val hrvHistory = mutableListOf<Double>()
        val loadHistory = mutableListOf<Double>()

        for (offset in 119 downTo 0) {
            val day = today.minusDays(offset.toLong())
            val wave = sin(offset * 0.45)
            val hrv = (74.0 + wave * 14.0 + ((offset % 7) - 3) * 1.8).coerceIn(42.0, 118.0)
            val rhr = (48.0 - wave * 3.0 + if (offset == 12) 6.5 else 0.0).coerceIn(42.0, 62.0)
            val strain = (12.5 + sin(offset * 0.9) * 4.5).coerceIn(5.0, 19.2)
            val trimp = strain * 11.5

            val hrvBase = HrvAnalyzer.computeBaseline(hrv, hrvHistory.takeLast(60), hrvHistory.takeLast(7))
            hrvHistory.add(hrv)
            loadHistory.add(trimp)
            val acwrRes = ReadinessEngine.computeAcwr(loadHistory.takeLast(28))

            val tempDelta = if (offset == 12) 0.72 else (wave * 0.14)
            val respDelta = if (offset == 12) 1.9 else (wave * 0.3)
            val rhrZ = (rhr - 48.0) / 2.4
            val sleepPerf = (84.0 + wave * 9.0).coerceIn(62.0, 100.0)
            val readiness = ReadinessEngine.computeReadiness(
                hrvZScore = hrvBase.zScore,
                rhrZScore = rhrZ,
                sleepPerfPct = sleepPerf,
                skinTempDeltaC = tempDelta,
                respRateDeltaBpm = respDelta,
                acwr = acwrRes,
            )

            dailyList.add(
                DailyMetricEntity(
                    deviceId = DEMO_DEVICE_ID,
                    dayIso = day.toString(),
                    recoveryScorePct = readiness.recoveryScorePct,
                    hrvRmssdMs = hrv,
                    hrvZScore = hrvBase.zScore,
                    hrvCv7dPct = hrvBase.cv7dPercent,
                    rhrBpm = rhr,
                    rhrZScore = rhrZ,
                    strainScore = strain,
                    trimp = trimp,
                    acuteLoad7d = acwrRes?.acuteLoad7d ?: trimp,
                    chronicLoad28d = acwrRes?.chronicLoad28d ?: trimp,
                    acwr = acwrRes?.acwr ?: 1.0,
                    sleepPerfPct = sleepPerf,
                    sleepDebtMin = (35.0 - wave * 25.0).coerceAtLeast(0.0),
                    circadianConsistencyPct = (88.0 + wave * 6.0).coerceIn(72.0, 98.0),
                    skinTempDeltaC = tempDelta,
                    respRateDeltaBpm = respDelta,
                    illnessRiskFlag = readiness.illnessAnomaly.level.name,
                ),
            )

            val nightStart = now - offset * 86_400_000L - 8L * 3_600_000L
            sleepList.add(
                SleepSessionEntity(
                    deviceId = DEMO_DEVICE_ID,
                    startEpochMs = nightStart,
                    endEpochMs = nightStart + 470L * 60_000L,
                    awakeMin = 22.0,
                    lightMin = 225.0,
                    swsMin = 112.0 + wave * 12.0,
                    remMin = 111.0 + wave * 10.0,
                    efficiencyPct = 95.3,
                    latencyMin = 9.0,
                    disturbances = 2,
                    respRateBpm = 14.2 + respDelta,
                    avgHrBpm = rhr + 4.0,
                    minHrBpm = (rhr - 3.0).toInt(),
                    rmssdMs = hrv,
                ),
            )

            if (offset % 2 == 0) {
                val wStart = now - offset * 86_400_000L - 3L * 3_600_000L
                workoutList.add(
                    WorkoutEntity(
                        deviceId = DEMO_DEVICE_ID,
                        startEpochMs = wStart,
                        endEpochMs = wStart + 62L * 60_000L,
                        sport = if (offset % 4 == 0) "Hypertrophy Lift" else "Zone 2 Conditioning",
                        avgHrBpm = if (offset % 4 == 0) 136.0 else 148.0,
                        maxHrBpm = if (offset % 4 == 0) 174 else 166,
                        strainScore = (strain * 0.72).coerceIn(6.0, 16.5),
                        trimp = trimp * 0.72,
                        zone1Sec = 600,
                        zone2Sec = 1320,
                        zone3Sec = 1140,
                        zone4Sec = 540,
                        zone5Sec = 120,
                        hrRecovery60Bpm = 34,
                        hrRecovery120Bpm = 54,
                        source = "AUTO",
                    ),
                )
            }
        }

        val intradayHr = (0 until 1440).map { min ->
            val ts = now - (1440 - min) * 60_000L
            val hr = when {
                min < 460 -> (49 + (sin(min * 0.08) * 5).toInt())
                min in 960..1020 -> (142 + (sin(min * 0.25) * 24).toInt())
                else -> (68 + (sin(min * 0.05) * 12).toInt())
            }
            HrSampleEntity(DEMO_DEVICE_ID, ts, hr.coerceIn(44, 182))
        }

        dao.upsertDailyMetrics(dailyList)
        dao.upsertSleepSessions(sleepList)
        dao.upsertWorkouts(workoutList)
        dao.insertHrSamples(intradayHr)
    }
}

package com.edge.data.importer

import com.edge.analytics.HrvAnalyzer
import com.edge.analytics.ReadinessEngine
import com.edge.data.db.DailyMetricEntity
import com.edge.data.db.SleepSessionEntity
import com.edge.data.db.TelemetryDao
import com.edge.data.db.WorkoutEntity
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.zip.ZipInputStream

data class ImportResult(
    val dailyMetricsImported: Int,
    val sleepsImported: Int,
    val workoutsImported: Int,
    val skippedMalformedRows: Int,
)

class WhoopCsvImporter(private val dao: TelemetryDao) {

    private val whoopTsFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

    suspend fun importZip(stream: InputStream, deviceId: String = "whoop-import"): ImportResult {
        var dailyCount = 0
        var sleepCount = 0
        var workoutCount = 0
        var malformed = 0

        ZipInputStream(stream).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val lower = entry.name.lowercase()
                if (!entry.isDirectory && lower.endsWith(".csv")) {
                    val lines = BufferedReader(InputStreamReader(zis)).readLines()
                    when {
                        lower.contains("physiological_cycles") -> {
                            val (count, bad) = parsePhysiologicalCycles(lines, deviceId)
                            dailyCount += count
                            malformed += bad
                        }
                        lower.contains("sleeps") -> {
                            val (count, bad) = parseSleeps(lines, deviceId)
                            sleepCount += count
                            malformed += bad
                        }
                        lower.contains("workouts") -> {
                            val (count, bad) = parseWorkouts(lines, deviceId)
                            workoutCount += count
                            malformed += bad
                        }
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return ImportResult(dailyCount, sleepCount, workoutCount, malformed)
    }

    private suspend fun parsePhysiologicalCycles(lines: List<String>, deviceId: String): Pair<Int, Int> {
        if (lines.size < 2) return 0 to 0
        val headers = splitCsvLine(lines.first()).mapIndexed { idx, h -> h.trim().lowercase() to idx }.toMap()
        val startIdx = headers["cycle start time"] ?: return 0 to 0
        val recIdx = headers["recovery score %"]
        val rhrIdx = headers["resting heart rate (bpm)"]
        val hrvIdx = headers["heart rate variability (ms)"]
        val tempIdx = headers["skin temp (celsius)"]
        val respIdx = headers["respiratory rate (rpm)"]
        val strainIdx = headers["day strain"]
        val sleepPerfIdx = headers["sleep performance %"]
        val debtIdx = headers["sleep debt (min)"]

        val parsedRows = mutableListOf<DailyMetricEntity>()
        val hrvHistory = mutableListOf<Double>()
        val strainHistory = mutableListOf<Double>()
        var malformed = 0

        for (line in lines.drop(1).reversed()) {
            if (line.isBlank()) continue
            val cols = splitCsvLine(line)
            val startRaw = cols.getOrNull(startIdx)?.trim().orEmpty()
            val dayIso = startRaw.take(10)
            if (dayIso.length != 10 || dayIso[4] != '-') {
                malformed++
                continue
            }

            val hrv = hrvIdx?.let { cols.getOrNull(it)?.toDoubleOrNull() }?.takeIf { it > 0.0 } ?: 55.0
            val rhr = rhrIdx?.let { cols.getOrNull(it)?.toDoubleOrNull() } ?: 55.0
            val rec = recIdx?.let { cols.getOrNull(it)?.toDoubleOrNull()?.toInt() } ?: 65
            val strain = strainIdx?.let { cols.getOrNull(it)?.toDoubleOrNull() } ?: 0.0
            val sleepPerf = sleepPerfIdx?.let { cols.getOrNull(it)?.toDoubleOrNull() } ?: 80.0
            val sleepDebt = debtIdx?.let { cols.getOrNull(it)?.toDoubleOrNull() } ?: 0.0
            val skinTemp = tempIdx?.let { cols.getOrNull(it)?.toDoubleOrNull() } ?: 33.5
            val resp = respIdx?.let { cols.getOrNull(it)?.toDoubleOrNull() } ?: 14.5

            val hrvBase = HrvAnalyzer.computeBaseline(hrv, hrvHistory.takeLast(60), hrvHistory.takeLast(7))
            hrvHistory.add(hrv)
            strainHistory.add(strain * 10.0)
            val acwrRes = ReadinessEngine.computeAcwr(strainHistory.takeLast(28))

            parsedRows.add(
                DailyMetricEntity(
                    deviceId = deviceId,
                    dayIso = dayIso,
                    recoveryScorePct = rec.coerceIn(1, 100),
                    hrvRmssdMs = hrv,
                    hrvZScore = hrvBase.zScore,
                    hrvCv7dPct = hrvBase.cv7dPercent,
                    rhrBpm = rhr,
                    rhrZScore = 0.0,
                    strainScore = strain,
                    trimp = strain * 10.0,
                    acuteLoad7d = acwrRes?.acuteLoad7d ?: 0.0,
                    chronicLoad28d = acwrRes?.chronicLoad28d ?: 0.0,
                    acwr = acwrRes?.acwr ?: 1.0,
                    sleepPerfPct = sleepPerf,
                    sleepDebtMin = sleepDebt,
                    circadianConsistencyPct = 85.0,
                    skinTempDeltaC = skinTemp - 33.5,
                    respRateDeltaBpm = resp - 14.5,
                    illnessRiskFlag = "NORMAL",
                ),
            )
        }

        if (parsedRows.isNotEmpty()) dao.upsertDailyMetrics(parsedRows)
        return parsedRows.size to malformed
    }

    private suspend fun parseSleeps(lines: List<String>, deviceId: String): Pair<Int, Int> {
        if (lines.size < 2) return 0 to 0
        val headers = splitCsvLine(lines.first()).mapIndexed { idx, h -> h.trim().lowercase() to idx }.toMap()
        val onsetIdx = headers["sleep onset"] ?: return 0 to 0
        val wakeIdx = headers["wake onset"] ?: return 0 to 0
        val awakeIdx = headers["awake duration (min)"]
        val lightIdx = headers["light sleep duration (min)"]
        val swsIdx = headers["deep (sws) duration (min)"]
        val remIdx = headers["rem duration (min)"]
        val effIdx = headers["sleep efficiency %"]
        val respIdx = headers["respiratory rate (rpm)"]

        val rows = mutableListOf<SleepSessionEntity>()
        var malformed = 0
        for (line in lines.drop(1)) {
            if (line.isBlank()) continue
            val cols = splitCsvLine(line)
            val startMs = parseEpochMs(cols.getOrNull(onsetIdx))
            val endMs = parseEpochMs(cols.getOrNull(wakeIdx))
            if (startMs == null || endMs == null || endMs <= startMs) {
                malformed++
                continue
            }
            rows.add(
                SleepSessionEntity(
                    deviceId = deviceId,
                    startEpochMs = startMs,
                    endEpochMs = endMs,
                    awakeMin = awakeIdx?.let { cols.getOrNull(it)?.toDoubleOrNull() } ?: 0.0,
                    lightMin = lightIdx?.let { cols.getOrNull(it)?.toDoubleOrNull() } ?: 0.0,
                    swsMin = swsIdx?.let { cols.getOrNull(it)?.toDoubleOrNull() } ?: 0.0,
                    remMin = remIdx?.let { cols.getOrNull(it)?.toDoubleOrNull() } ?: 0.0,
                    efficiencyPct = effIdx?.let { cols.getOrNull(it)?.toDoubleOrNull() } ?: 90.0,
                    latencyMin = 10.0,
                    disturbances = 0,
                    respRateBpm = respIdx?.let { cols.getOrNull(it)?.toDoubleOrNull() } ?: 14.5,
                    avgHrBpm = 54.0,
                    minHrBpm = 46,
                    rmssdMs = 65.0,
                ),
            )
        }
        if (rows.isNotEmpty()) dao.upsertSleepSessions(rows)
        return rows.size to malformed
    }

    private suspend fun parseWorkouts(lines: List<String>, deviceId: String): Pair<Int, Int> {
        if (lines.size < 2) return 0 to 0
        val headers = splitCsvLine(lines.first()).mapIndexed { idx, h -> h.trim().lowercase() to idx }.toMap()
        val startIdx = headers["workout start time"] ?: return 0 to 0
        val endIdx = headers["workout end time"] ?: return 0 to 0
        val sportIdx = headers["activity name"]
        val strainIdx = headers["activity strain"]
        val avgHrIdx = headers["average hr (bpm)"]
        val maxHrIdx = headers["max hr (bpm)"]

        val rows = mutableListOf<WorkoutEntity>()
        var malformed = 0
        for (line in lines.drop(1)) {
            if (line.isBlank()) continue
            val cols = splitCsvLine(line)
            val startMs = parseEpochMs(cols.getOrNull(startIdx))
            val endMs = parseEpochMs(cols.getOrNull(endIdx))
            if (startMs == null || endMs == null || endMs <= startMs) {
                malformed++
                continue
            }
            val strain = strainIdx?.let { cols.getOrNull(it)?.toDoubleOrNull() } ?: 0.0
            rows.add(
                WorkoutEntity(
                    deviceId = deviceId,
                    startEpochMs = startMs,
                    endEpochMs = endMs,
                    sport = sportIdx?.let { cols.getOrNull(it)?.trim() }.orEmpty().ifBlank { "Training" },
                    avgHrBpm = avgHrIdx?.let { cols.getOrNull(it)?.toDoubleOrNull() } ?: 135.0,
                    maxHrBpm = maxHrIdx?.let { cols.getOrNull(it)?.toDoubleOrNull()?.toInt() } ?: 170,
                    strainScore = strain,
                    trimp = strain * 10.0,
                    zone1Sec = 0,
                    zone2Sec = 0,
                    zone3Sec = 0,
                    zone4Sec = 0,
                    zone5Sec = 0,
                    source = "IMPORT",
                ),
            )
        }
        if (rows.isNotEmpty()) dao.upsertWorkouts(rows)
        return rows.size to malformed
    }

    private fun parseEpochMs(raw: String?): Long? {
        val text = raw?.trim()?.take(19) ?: return null
        return runCatching {
            LocalDateTime.parse(text, whoopTsFormatter).toInstant(ZoneOffset.UTC).toEpochMilli()
        }.getOrNull()
    }

    private fun splitCsvLine(line: String): List<String> {
        val out = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        for (ch in line) {
            when {
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    out.add(sb.toString())
                    sb.clear()
                }
                else -> sb.append(ch)
            }
        }
        out.add(sb.toString())
        return out
    }
}

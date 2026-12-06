package com.edge.analytics

object WorkoutAnalytics {

    private const val AUTO_DETECT_HRR_THRESHOLD = 0.65
    private const val AUTO_DETECT_MIN_DURATION_MS = 10L * 60L * 1000L
    private const val AUTO_DETECT_MAX_GAP_MS = 3L * 60L * 1000L

    fun detectWorkouts(
        intradayHr: List<HrSamplePoint>,
        rhrBpm: Double,
        hrMaxBpm: Double,
    ): List<WorkoutSummaryResult> {
        if (intradayHr.size < 2) return emptyList()
        val sorted = intradayHr.sortedBy { it.epochMs }

        val windows = mutableListOf<Pair<Long, Long>>()
        var startTs: Long? = null
        var lastElevatedTs: Long? = null

        for (pt in sorted) {
            val hrr = ReadinessEngine.karvonenHrrFraction(pt.bpm.toDouble(), rhrBpm, hrMaxBpm)
            if (hrr >= AUTO_DETECT_HRR_THRESHOLD) {
                if (startTs == null) startTs = pt.epochMs
                lastElevatedTs = pt.epochMs
            } else if (startTs != null && lastElevatedTs != null) {
                if (pt.epochMs - lastElevatedTs > AUTO_DETECT_MAX_GAP_MS) {
                    if (lastElevatedTs - startTs >= AUTO_DETECT_MIN_DURATION_MS) {
                        windows.add(startTs to lastElevatedTs)
                    }
                    startTs = null
                    lastElevatedTs = null
                }
            }
        }
        if (startTs != null && lastElevatedTs != null &&
            lastElevatedTs - startTs >= AUTO_DETECT_MIN_DURATION_MS
        ) {
            windows.add(startTs to lastElevatedTs)
        }

        return windows.mapNotNull { (start, end) ->
            summarizeWorkout(sorted, start, end, rhrBpm, hrMaxBpm)
        }
    }

    fun summarizeWorkout(
        allHrSamples: List<HrSamplePoint>,
        startEpochMs: Long,
        endEpochMs: Long,
        rhrBpm: Double,
        hrMaxBpm: Double,
    ): WorkoutSummaryResult? {
        val sorted = allHrSamples.sortedBy { it.epochMs }
        val session = sorted.filter { it.epochMs in startEpochMs..endEpochMs }
        if (session.size < 2) return null

        var z1 = 0
        var z2 = 0
        var z3 = 0
        var z4 = 0
        var z5 = 0

        for (i in 1 until session.size) {
            val dtSec = ((session[i].epochMs - session[i - 1].epochMs).coerceIn(0L, 120_000L) / 1000L).toInt()
            val midHr = (session[i].bpm + session[i - 1].bpm) / 2.0
            val hrr = ReadinessEngine.karvonenHrrFraction(midHr, rhrBpm, hrMaxBpm)
            when {
                hrr >= 0.90 -> z5 += dtSec
                hrr >= 0.80 -> z4 += dtSec
                hrr >= 0.70 -> z3 += dtSec
                hrr >= 0.60 -> z2 += dtSec
                hrr >= 0.50 -> z1 += dtSec
            }
        }

        val avgHr = session.map { it.bpm }.average()
        val maxHr = session.maxOf { it.bpm }
        val trimp = ReadinessEngine.computeTrimp(session, rhrBpm, hrMaxBpm)
        val strain = ReadinessEngine.trimpToStrain(trimp)

        val endHr = session.last().bpm
        val hrr60 = findHrNear(sorted, endEpochMs + 60_000L, toleranceMs = 20_000L)?.let { endHr - it }
        val hrr120 = findHrNear(sorted, endEpochMs + 120_000L, toleranceMs = 25_000L)?.let { endHr - it }

        val durationSec = ((endEpochMs - startEpochMs) / 1000L).toInt().coerceAtLeast(1)

        return WorkoutSummaryResult(
            startEpochMs = startEpochMs,
            endEpochMs = endEpochMs,
            durationSec = durationSec,
            avgHrBpm = avgHr,
            maxHrBpm = maxHr,
            trimp = trimp,
            strainScore = strain,
            zones = HrZoneBreakdown(z1, z2, z3, z4, z5),
            hrRecovery60Bpm = hrr60,
            hrRecovery120Bpm = hrr120,
            trace = FormulaTrace(
                metric = "Workout TRIMP & HRR Kinetics",
                formula = "TRIMP = sum(dt_min * %HRR * 0.64 * exp(1.92 * %HRR)); HRR_60 = HR_end - HR(t_end + 60s)",
                inputs = mapOf(
                    "durationSec" to durationSec.toDouble(),
                    "avgHrBpm" to avgHr,
                    "maxHrBpm" to maxHr.toDouble(),
                    "trimp" to trimp,
                    "strain" to strain,
                ),
            ),
        )
    }

    private fun findHrNear(sorted: List<HrSamplePoint>, targetMs: Long, toleranceMs: Long): Int? {
        var best: HrSamplePoint? = null
        var bestDist = Long.MAX_VALUE
        for (pt in sorted) {
            val dist = kotlin.math.abs(pt.epochMs - targetMs)
            if (dist <= toleranceMs && dist < bestDist) {
                best = pt
                bestDist = dist
            }
        }
        return best?.bpm
    }
}

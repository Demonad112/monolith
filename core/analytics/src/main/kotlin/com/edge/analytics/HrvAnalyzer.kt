package com.edge.analytics

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.sqrt

object HrvAnalyzer {

    private const val MIN_VALID_RR_MS = 300.0
    private const val MAX_VALID_RR_MS = 2000.0
    private const val ECTOPIC_DEVIATION_RATIO = 0.20
    private const val MIN_SD_FLOOR_LN = 0.05
    private const val DEFAULT_SD_LN = 0.25

    fun filterEctopicBeats(rawRrMs: List<Double>): List<Double> {
        val inBounds = rawRrMs.filter { it.isFinite() && it in MIN_VALID_RR_MS..MAX_VALID_RR_MS }
        if (inBounds.size < 3) return inBounds

        val cleaned = ArrayList<Double>(inBounds.size)
        for (i in inBounds.indices) {
            val start = (i - 2).coerceAtLeast(0)
            val end = (i + 2).coerceAtMost(inBounds.lastIndex)
            val window = inBounds.subList(start, end + 1).sorted()
            val median = window[window.size / 2]
            if (median > 0.0 && abs(inBounds[i] - median) / median <= ECTOPIC_DEVIATION_RATIO) {
                cleaned.add(inBounds[i])
            }
        }
        return cleaned
    }

    fun computeRmssdMs(rawRrMs: List<Double>): Double? {
        val valid = filterEctopicBeats(rawRrMs)
        if (valid.size < 2) return null

        var sumSqDiff = 0.0
        for (i in 1 until valid.size) {
            val diff = valid[i] - valid[i - 1]
            sumSqDiff += diff * diff
        }
        return sqrt(sumSqDiff / (valid.size - 1))
    }

    fun computeBaseline(
        todayRmssdMs: Double,
        trailing60dRmssdMs: List<Double>,
        trailing7dRmssdMs: List<Double>,
    ): HrvBaselineResult {
        require(todayRmssdMs.isFinite() && todayRmssdMs > 0.0) {
            "todayRmssdMs must be finite and positive, got $todayRmssdMs"
        }

        val lnToday = ln(todayRmssdMs)
        val valid60 = trailing60dRmssdMs.filter { it.isFinite() && it > 0.0 }.map(::ln)
        val mean60 = if (valid60.isNotEmpty()) valid60.average() else lnToday
        val sd60 = sampleStdDev(valid60)?.coerceAtLeast(MIN_SD_FLOOR_LN) ?: DEFAULT_SD_LN
        val zScore = (lnToday - mean60) / sd60

        val valid7 = trailing7dRmssdMs.filter { it.isFinite() && it > 0.0 }
        val cv7 = coefficientOfVariationPct(valid7)

        return HrvBaselineResult(
            todayRmssdMs = todayRmssdMs,
            lnRmssd = lnToday,
            baselineMeanLn = mean60,
            baselineSdLn = sd60,
            zScore = zScore,
            cv7dPercent = cv7,
            sampleCount = valid60.size,
            trace = FormulaTrace(
                metric = "HRV Z-Score & 7d CV%",
                formula = "z = (ln(RMSSD_today) - mean_60d) / max(sd_60d, 0.05); CV_7d = (sd_7d / mean_7d) * 100",
                inputs = mapOf(
                    "todayRmssdMs" to todayRmssdMs,
                    "lnToday" to lnToday,
                    "baselineMeanLn60d" to mean60,
                    "baselineSdLn60d" to sd60,
                    "cv7dPercent" to cv7,
                    "baselineDays" to valid60.size.toDouble(),
                ),
                note = "Task Force 1996 RMSSD with +/-20% 5-beat median ectopic rejection",
            ),
        )
    }

    internal fun sampleStdDev(values: List<Double>): Double? {
        if (values.size < 2) return null
        val mean = values.average()
        val variance = values.sumOf { (it - mean) * (it - mean) } / (values.size - 1)
        return sqrt(variance.coerceAtLeast(0.0))
    }

    internal fun coefficientOfVariationPct(values: List<Double>): Double {
        if (values.size < 2) return 0.0
        val mean = values.average()
        if (mean <= 0.0) return 0.0
        val sd = sampleStdDev(values) ?: return 0.0
        return (sd / mean) * 100.0
    }
}

package com.edge.analytics

import kotlin.math.exp
import kotlin.math.roundToInt

object ReadinessEngine {

    fun tanakaHrMax(ageYears: Int): Int {
        val clampedAge = ageYears.coerceIn(14, 95)
        return (208.0 - 0.7 * clampedAge).roundToInt()
    }

    fun karvonenHrrFraction(hrBpm: Double, rhrBpm: Double, hrMaxBpm: Double): Double {
        val reserve = (hrMaxBpm - rhrBpm).coerceAtLeast(20.0)
        return ((hrBpm - rhrBpm) / reserve).coerceIn(0.0, 1.2)
    }

    fun computeTrimp(
        samples: List<HrSamplePoint>,
        rhrBpm: Double,
        hrMaxBpm: Double,
    ): Double {
        if (samples.size < 2) return 0.0
        val sorted = samples.sortedBy { it.epochMs }
        var totalTrimp = 0.0
        for (i in 1 until sorted.size) {
            val dtMin = ((sorted[i].epochMs - sorted[i - 1].epochMs).coerceIn(0L, 300_000L)) / 60_000.0
            if (dtMin <= 0.0) continue
            val avgHr = (sorted[i].bpm + sorted[i - 1].bpm) / 2.0
            val hrr = karvonenHrrFraction(avgHr, rhrBpm, hrMaxBpm)
            if (hrr >= 0.45) {
                totalTrimp += dtMin * hrr * 0.64 * exp(1.92 * hrr)
            }
        }
        return totalTrimp
    }

    fun trimpToStrain(trimp: Double): Double {
        if (trimp <= 0.0) return 0.0
        val raw = 21.0 * (1.0 - exp(-trimp / 115.0))
        return raw.coerceIn(0.0, 21.0)
    }

    fun computeAcwr(dailyLoadsOldestFirst: List<Double>): AcwrResult? {
        val valid = dailyLoadsOldestFirst.filter { it.isFinite() && it >= 0.0 }
        if (valid.isEmpty()) return null

        val lambdaAcute = 2.0 / (7.0 + 1.0)
        val lambdaChronic = 2.0 / (28.0 + 1.0)

        var acute = valid.first()
        var chronic = valid.first()
        for (i in 1 until valid.size) {
            val load = valid[i]
            acute = load * lambdaAcute + acute * (1.0 - lambdaAcute)
            chronic = load * lambdaChronic + chronic * (1.0 - lambdaChronic)
        }

        val ratio = if (chronic > 0.01) acute / chronic else 1.0
        val zone = when {
            ratio < 0.80 -> AcwrZone.UNDERTRAINING
            ratio <= 1.30 -> AcwrZone.SWEET_SPOT
            ratio <= 1.50 -> AcwrZone.CAUTION
            else -> AcwrZone.OVERREACHING
        }

        return AcwrResult(
            acuteLoad7d = acute,
            chronicLoad28d = chronic,
            acwr = ratio,
            zone = zone,
            trace = FormulaTrace(
                metric = "ACWR (EWMA 7d / 28d)",
                formula = "EWMA_t = load_t * (2/(N+1)) + EWMA_{t-1} * (1 - 2/(N+1)); ACWR = acute_7d / chronic_28d",
                inputs = mapOf(
                    "acuteLoad7d" to acute,
                    "chronicLoad28d" to chronic,
                    "acwr" to ratio,
                    "daysIncluded" to valid.size.toDouble(),
                ),
                note = "Sweet spot: 0.80-1.30; Overreaching risk: >1.50",
            ),
        )
    }

    fun evaluateIllnessAnomaly(
        skinTempDeltaC: Double,
        respRateDeltaBpm: Double,
        rhrZScore: Double,
        hrvZScore: Double,
    ): IllnessAnomalyResult {
        val signals = mutableListOf<String>()
        if (skinTempDeltaC > 0.5) signals.add("Skin temp +${"%.2f".format(skinTempDeltaC)}°C")
        if (respRateDeltaBpm > 1.5) signals.add("Resp rate +${"%.1f".format(respRateDeltaBpm)} br/min")
        if (rhrZScore > 1.5) signals.add("RHR z=+${"%.2f".format(rhrZScore)}")
        if (hrvZScore < -1.5) signals.add("HRV z=${"%.2f".format(hrvZScore)}")

        val level = when {
            signals.size >= 3 || (skinTempDeltaC >= 1.0 && rhrZScore > 1.5) -> IllnessRiskLevel.ALERT
            signals.size >= 2 -> IllnessRiskLevel.ELEVATED
            else -> IllnessRiskLevel.NORMAL
        }

        return IllnessAnomalyResult(
            level = level,
            triggeredSignals = signals,
            skinTempDeltaC = skinTempDeltaC,
            respRateDeltaBpm = respRateDeltaBpm,
            rhrZScore = rhrZScore,
            hrvZScore = hrvZScore,
            trace = FormulaTrace(
                metric = "Illness / Autonomic Anomaly Flag",
                formula = "Count triggers: TempDelta > +0.5C, RespDelta > +1.5, RHR_z > +1.5, HRV_z < -1.5 (>=2 ELEVATED, >=3 ALERT)",
                inputs = mapOf(
                    "skinTempDeltaC" to skinTempDeltaC,
                    "respRateDeltaBpm" to respRateDeltaBpm,
                    "rhrZScore" to rhrZScore,
                    "hrvZScore" to hrvZScore,
                    "triggerCount" to signals.size.toDouble(),
                ),
            ),
        )
    }

    fun computeReadiness(
        hrvZScore: Double,
        rhrZScore: Double,
        sleepPerfPct: Double,
        skinTempDeltaC: Double,
        respRateDeltaBpm: Double,
        acwr: AcwrResult? = null,
    ): ReadinessResult {
        val hrvComponent = zScoreToPercentileScore(hrvZScore)
        val rhrComponent = zScoreToPercentileScore(-rhrZScore)
        val sleepComponent = sleepPerfPct.coerceIn(0.0, 100.0)

        val anomaly = evaluateIllnessAnomaly(
            skinTempDeltaC = skinTempDeltaC,
            respRateDeltaBpm = respRateDeltaBpm,
            rhrZScore = rhrZScore,
            hrvZScore = hrvZScore,
        )
        val stabilityScore = when (anomaly.level) {
            IllnessRiskLevel.NORMAL -> 100.0
            IllnessRiskLevel.ELEVATED -> 40.0
            IllnessRiskLevel.ALERT -> 0.0
        }
        val stabilityPenalty = 100.0 - stabilityScore

        val rawScore = (0.50 * hrvComponent) +
            (0.25 * rhrComponent) +
            (0.15 * sleepComponent) +
            (0.10 * stabilityScore)

        val recovery = rawScore.roundToInt().coerceIn(1, 100)

        val (strainMin, strainMax) = when {
            anomaly.level == IllnessRiskLevel.ALERT -> 0.0 to 6.0
            recovery >= 67 -> 14.0 to 18.5
            recovery >= 34 -> 10.0 to 14.5
            else -> 4.0 to 10.0
        }

        return ReadinessResult(
            recoveryScorePct = recovery,
            hrvZScore = hrvZScore,
            rhrZScore = rhrZScore,
            sleepPerfPct = sleepComponent,
            stabilityPenaltyPct = stabilityPenalty,
            illnessAnomaly = anomaly,
            acwr = acwr,
            recommendedStrainMin = strainMin,
            recommendedStrainMax = strainMax,
            trace = FormulaTrace(
                metric = "Recovery Score (0-100)",
                formula = "0.50*S(HRV_z) + 0.25*S(-RHR_z) + 0.15*SleepPerf + 0.10*Stability",
                inputs = mapOf(
                    "hrvComponent" to hrvComponent,
                    "rhrComponent" to rhrComponent,
                    "sleepComponent" to sleepComponent,
                    "stabilityScore" to stabilityScore,
                    "recoveryScore" to recovery.toDouble(),
                ),
            ),
        )
    }

    private fun zScoreToPercentileScore(z: Double): Double {
        val clamped = z.coerceIn(-3.0, 3.0)
        val logit = 1.15 * clamped + 0.62
        return (100.0 / (1.0 + exp(-logit))).coerceIn(0.0, 100.0)
    }
}

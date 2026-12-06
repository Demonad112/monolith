package com.edge.analytics

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object SleepAnalytics {

    private const val MINUTES_PER_DAY = 1440.0

    fun analyze(
        latestNight: SleepNightInput,
        trailingNightsOldestFirst: List<SleepNightInput>,
        baselineSleepNeedMin: Double = 465.0,
        priorDayStrain: Double = 10.0,
    ): SleepArchitectureResult {
        val totalSleep = latestNight.totalSleepMin
        val restorative = (latestNight.swsMin + latestNight.remMin).coerceAtLeast(0.0)
        val restorativeRatio = if (totalSleep > 0.0) (restorative / totalSleep) * 100.0 else 0.0
        val efficiency = ((totalSleep / latestNight.timeInBedMin) * 100.0).coerceIn(0.0, 100.0)

        val strainExtraMin = (priorDayStrain.coerceIn(0.0, 21.0) / 21.0) * 45.0

        val last7 = trailingNightsOldestFirst.takeLast(7)
        var rollingDebt = 0.0
        for (night in last7) {
            val delta = baselineSleepNeedMin - night.totalSleepMin
            rollingDebt = (rollingDebt + delta).coerceIn(0.0, 360.0)
        }

        val nightlyNeed = (baselineSleepNeedMin + strainExtraMin + rollingDebt * 0.25)
            .coerceIn(360.0, 660.0)
        val sleepPerf = if (nightlyNeed > 0.0) ((totalSleep / nightlyNeed) * 100.0).coerceIn(0.0, 100.0) else 0.0

        val consistency = computeCircadianConsistencyPct(trailingNightsOldestFirst.takeLast(14))

        return SleepArchitectureResult(
            totalSleepMin = totalSleep,
            restorativeMin = restorative,
            restorativeRatioPct = restorativeRatio,
            efficiencyPct = efficiency,
            latencyMin = latestNight.latencyMin.coerceAtLeast(0.0),
            sleepNeedMin = nightlyNeed,
            sleepPerformancePct = sleepPerf,
            rollingDebt7dMin = rollingDebt,
            circadianConsistencyPct = consistency,
            trace = FormulaTrace(
                metric = "Sleep Architecture & Circadian Consistency",
                formula = "Restorative% = (SWS+REM)/Total; Need = Base + (Strain/21)*45 + 0.25*Debt7d; Consistency = mean(R_onset, R_wake)*100",
                inputs = mapOf(
                    "totalSleepMin" to totalSleep,
                    "restorativeMin" to restorative,
                    "efficiencyPct" to efficiency,
                    "sleepNeedMin" to nightlyNeed,
                    "rollingDebt7dMin" to rollingDebt,
                    "circadianConsistencyPct" to consistency,
                ),
            ),
        )
    }

    fun computeCircadianConsistencyPct(nights: List<SleepNightInput>): Double {
        if (nights.size < 2) return 100.0
        val onsetMinutes = nights.map { epochMsToMinuteOfDayUtc(it.startEpochMs) }
        val wakeMinutes = nights.map { epochMsToMinuteOfDayUtc(it.endEpochMs) }

        val rOnset = circularResultantLength(onsetMinutes)
        val rWake = circularResultantLength(wakeMinutes)
        return (((rOnset + rWake) / 2.0) * 100.0).coerceIn(0.0, 100.0)
    }

    private fun epochMsToMinuteOfDayUtc(epochMs: Long): Double {
        val totalMin = (epochMs / 60_000L) % 1440L
        return if (totalMin < 0) (totalMin + 1440L).toDouble() else totalMin.toDouble()
    }

    private fun circularResultantLength(minutesOfDay: List<Double>): Double {
        var sumSin = 0.0
        var sumCos = 0.0
        for (min in minutesOfDay) {
            val theta = (min / MINUTES_PER_DAY) * 2.0 * PI
            sumSin += sin(theta)
            sumCos += cos(theta)
        }
        val n = minutesOfDay.size.toDouble()
        return sqrt((sumSin / n) * (sumSin / n) + (sumCos / n) * (sumCos / n)).coerceIn(0.0, 1.0)
    }
}

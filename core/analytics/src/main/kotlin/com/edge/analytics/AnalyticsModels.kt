package com.edge.analytics

data class FormulaTrace(
    val metric: String,
    val formula: String,
    val inputs: Map<String, Double>,
    val note: String = "",
)

enum class IllnessRiskLevel {
    NORMAL,
    ELEVATED,
    ALERT,
}

enum class AcwrZone {
    UNDERTRAINING,
    SWEET_SPOT,
    CAUTION,
    OVERREACHING,
}

data class HrvBaselineResult(
    val todayRmssdMs: Double,
    val lnRmssd: Double,
    val baselineMeanLn: Double,
    val baselineSdLn: Double,
    val zScore: Double,
    val cv7dPercent: Double,
    val sampleCount: Int,
    val trace: FormulaTrace,
)

data class AcwrResult(
    val acuteLoad7d: Double,
    val chronicLoad28d: Double,
    val acwr: Double,
    val zone: AcwrZone,
    val trace: FormulaTrace,
)

data class IllnessAnomalyResult(
    val level: IllnessRiskLevel,
    val triggeredSignals: List<String>,
    val skinTempDeltaC: Double,
    val respRateDeltaBpm: Double,
    val rhrZScore: Double,
    val hrvZScore: Double,
    val trace: FormulaTrace,
)

data class ReadinessResult(
    val recoveryScorePct: Int,
    val hrvZScore: Double,
    val rhrZScore: Double,
    val sleepPerfPct: Double,
    val stabilityPenaltyPct: Double,
    val illnessAnomaly: IllnessAnomalyResult,
    val acwr: AcwrResult?,
    val recommendedStrainMin: Double,
    val recommendedStrainMax: Double,
    val trace: FormulaTrace,
)

data class SleepNightInput(
    val startEpochMs: Long,
    val endEpochMs: Long,
    val awakeMin: Double,
    val lightMin: Double,
    val swsMin: Double,
    val remMin: Double,
    val latencyMin: Double,
    val disturbances: Int,
) {
    val totalSleepMin: Double get() = (lightMin + swsMin + remMin).coerceAtLeast(0.0)
    val timeInBedMin: Double get() = (totalSleepMin + awakeMin).coerceAtLeast(1.0)
}

data class SleepArchitectureResult(
    val totalSleepMin: Double,
    val restorativeMin: Double,
    val restorativeRatioPct: Double,
    val efficiencyPct: Double,
    val latencyMin: Double,
    val sleepNeedMin: Double,
    val sleepPerformancePct: Double,
    val rollingDebt7dMin: Double,
    val circadianConsistencyPct: Double,
    val trace: FormulaTrace,
)

data class HrSamplePoint(
    val epochMs: Long,
    val bpm: Int,
)

data class HrZoneBreakdown(
    val zone1Sec: Int,
    val zone2Sec: Int,
    val zone3Sec: Int,
    val zone4Sec: Int,
    val zone5Sec: Int,
) {
    val totalSec: Int get() = zone1Sec + zone2Sec + zone3Sec + zone4Sec + zone5Sec
}

data class WorkoutSummaryResult(
    val startEpochMs: Long,
    val endEpochMs: Long,
    val durationSec: Int,
    val avgHrBpm: Double,
    val maxHrBpm: Int,
    val trimp: Double,
    val strainScore: Double,
    val zones: HrZoneBreakdown,
    val hrRecovery60Bpm: Int?,
    val hrRecovery120Bpm: Int?,
    val trace: FormulaTrace,
)

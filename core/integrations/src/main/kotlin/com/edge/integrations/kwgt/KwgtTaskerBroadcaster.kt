package com.edge.integrations.kwgt

import android.content.Context
import android.content.Intent
import com.edge.data.db.DailyMetricEntity

object KwgtTaskerBroadcaster {

    const val ACTION_TELEMETRY_UPDATED = "com.edge.whoop.ACTION_TELEMETRY_UPDATED"
    private const val KUSTOM_ACTION = "org.kustom.action.SEND_VAR"
    private const val KUSTOM_EXT_NAME = "org.kustom.action.EXT_NAME"
    private const val KUSTOM_VAR_NAME = "org.kustom.action.VAR_NAME"
    private const val KUSTOM_VAR_VALUE = "org.kustom.action.VAR_VALUE"
    const val KUSTOM_NAMESPACE = "edge"

    fun broadcast(
        context: Context,
        metric: DailyMetricEntity,
        batteryPct: Int,
        liveHrBpm: Int?,
        lastSyncEpochMs: Long,
    ) {
        val vars = linkedMapOf(
            "recovery_pct" to metric.recoveryScorePct.toString(),
            "hrv_ms" to "%.1f".format(metric.hrvRmssdMs),
            "hrv_z" to "%+.2f".format(metric.hrvZScore),
            "hrv_cv7d" to "%.1f".format(metric.hrvCv7dPct),
            "rhr_bpm" to "%.0f".format(metric.rhrBpm),
            "strain" to "%.1f".format(metric.strainScore),
            "acwr" to "%.2f".format(metric.acwr),
            "sleep_perf_pct" to "%.0f".format(metric.sleepPerfPct),
            "sleep_debt_min" to "%.0f".format(metric.sleepDebtMin),
            "skin_temp_delta_c" to "%+.2f".format(metric.skinTempDeltaC),
            "resp_delta_bpm" to "%+.1f".format(metric.respRateDeltaBpm),
            "illness_flag" to metric.illnessRiskFlag,
            "battery_pct" to batteryPct.toString(),
            "live_hr_bpm" to (liveHrBpm?.toString() ?: "--"),
            "last_sync_epoch_ms" to lastSyncEpochMs.toString(),
        )

        val taskerIntent = Intent(ACTION_TELEMETRY_UPDATED).apply {
            for ((k, v) in vars) putExtra(k, v)
        }
        context.sendBroadcast(taskerIntent)

        for ((k, v) in vars) {
            val kustomIntent = Intent(KUSTOM_ACTION).apply {
                putExtra(KUSTOM_EXT_NAME, KUSTOM_NAMESPACE)
                putExtra(KUSTOM_VAR_NAME, k)
                putExtra(KUSTOM_VAR_VALUE, v)
            }
            context.sendBroadcast(kustomIntent)
        }
    }

    val formulaCheatsheet: List<Pair<String, String>> = listOf(
        "Readiness %" to "\$br(edge, recovery_pct)\$%",
        "HRV (ms)" to "\$br(edge, hrv_ms)\$ ms",
        "HRV Z-Score" to "\$br(edge, hrv_z)\$σ",
        "RHR" to "\$br(edge, rhr_bpm)\$ bpm",
        "Load" to "\$br(edge, strain)\$",
        "ACWR" to "\$br(edge, acwr)\$",
        "Sleep Debt" to "\$br(edge, sleep_debt_min)\$m",
        "Strap Battery" to "\$br(edge, battery_pct)\$%",
        "Drift Flag" to "\$br(edge, illness_flag)\$",
    )
}

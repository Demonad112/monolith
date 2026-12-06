package com.edge.data.export

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.sqlite.db.SimpleSQLiteQuery
import com.edge.data.db.DailyMetricEntity
import com.edge.data.db.EdgeDatabase
import com.edge.data.db.SleepSessionEntity
import com.edge.data.db.WorkoutEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.OutputStream
import java.io.OutputStreamWriter

@Serializable
data class TelemetryJsonDump(
    val exportedAtEpochMs: Long,
    val dailyMetrics: List<DailyMetricEntity>,
    val sleeps: List<SleepSessionEntity>,
    val workouts: List<WorkoutEntity>,
)

class DataExporter(private val db: EdgeDatabase) {

    private val json = Json { prettyPrint = true }

    suspend fun exportDailyCsv(out: OutputStream, limitDays: Int = 90) {
        val rows = db.telemetryDao().getRecentDailyMetrics(limitDays).reversed()
        OutputStreamWriter(out, Charsets.UTF_8).use { writer ->
            writer.appendLine(
                "day,recovery_pct,hrv_rmssd_ms,hrv_z,hrv_cv7d_pct,rhr_bpm,strain,trimp,acute_7d,chronic_28d,acwr,sleep_perf_pct,sleep_debt_min,circadian_pct,skin_temp_delta_c,resp_delta_bpm,illness_flag"
            )
            for (r in rows) {
                writer.appendLine(
                    "${r.dayIso},${r.recoveryScorePct},${"%.2f".format(r.hrvRmssdMs)},${"%.2f".format(r.hrvZScore)}," +
                        "${"%.1f".format(r.hrvCv7dPct)},${"%.1f".format(r.rhrBpm)},${"%.2f".format(r.strainScore)}," +
                        "${"%.1f".format(r.trimp)},${"%.1f".format(r.acuteLoad7d)},${"%.1f".format(r.chronicLoad28d)}," +
                        "${"%.2f".format(r.acwr)},${"%.1f".format(r.sleepPerfPct)},${"%.1f".format(r.sleepDebtMin)}," +
                        "${"%.1f".format(r.circadianConsistencyPct)},${"%.2f".format(r.skinTempDeltaC)}," +
                        "${"%.2f".format(r.respRateDeltaBpm)},${r.illnessRiskFlag}"
                )
            }
        }
    }

    suspend fun exportJsonDump(out: OutputStream, limitDays: Int = 90) {
        val dao = db.telemetryDao()
        val dump = TelemetryJsonDump(
            exportedAtEpochMs = System.currentTimeMillis(),
            dailyMetrics = dao.getRecentDailyMetrics(limitDays),
            sleeps = dao.getRecentSleeps(limitDays),
            workouts = dao.getRecentWorkouts(limitDays),
        )
        OutputStreamWriter(out, Charsets.UTF_8).use { it.write(json.encodeToString(dump)) }
    }

    fun exportSqliteBackup(tempDir: File, out: OutputStream) {
        val tmpFile = File(tempDir, "monolith_backup_${System.currentTimeMillis()}.db")
        try {
            if (tmpFile.exists()) tmpFile.delete()
            val escaped = tmpFile.absolutePath.replace("'", "''")
            db.openHelper.writableDatabase.query(SimpleSQLiteQuery("VACUUM INTO '$escaped'")).close()
            tmpFile.inputStream().use { input -> input.copyTo(out) }
        } finally {
            tmpFile.delete()
        }
    }

    suspend fun exportPdfReport(out: OutputStream, days: Int = 30) {
        val metrics = db.telemetryDao().getRecentDailyMetrics(days).reversed()
        val workouts = db.telemetryDao().getRecentWorkouts(days)

        val pdf = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = pdf.startPage(pageInfo)
        drawReportPage(page.canvas, metrics, workouts, days)
        pdf.finishPage(page)

        try {
            pdf.writeTo(out)
        } finally {
            pdf.close()
        }
    }

    private fun drawReportPage(
        canvas: Canvas,
        metrics: List<DailyMetricEntity>,
        workouts: List<WorkoutEntity>,
        days: Int,
    ) {
        val titlePaint = Paint().apply { color = Color.BLACK; textSize = 18f; isFakeBoldText = true; isAntiAlias = true }
        val subPaint = Paint().apply { color = Color.DKGRAY; textSize = 10f; isAntiAlias = true }
        val headerPaint = Paint().apply { color = Color.BLACK; textSize = 12f; isFakeBoldText = true; isAntiAlias = true }
        val monoPaint = Paint().apply { color = Color.BLACK; textSize = 9f; isAntiAlias = true }

        var y = 46f
        canvas.drawText("MONOLITH // LOCAL BIOMETRIC ENGINE (${days}D)", 36f, y, titlePaint)
        y += 18f
        canvas.drawText("Raw sensor truth. Zero cloud. Zero rent. • Deterministic Math (Task Force 1996 / EWMA ACWR / Banister TRIMP)", 36f, y, subPaint)
        y += 28f

        if (metrics.isEmpty()) {
            canvas.drawText("No daily telemetry records available in selected window.", 36f, y, monoPaint)
            return
        }

        val avgRec = metrics.map { it.recoveryScorePct }.average()
        val avgHrv = metrics.map { it.hrvRmssdMs }.average()
        val avgRhr = metrics.map { it.rhrBpm }.average()
        val latestAcwr = metrics.last().acwr
        val avgSleepPerf = metrics.map { it.sleepPerfPct }.average()

        canvas.drawText("WINDOW SUMMARY", 36f, y, headerPaint)
        y += 16f
        canvas.drawText(
            "Avg Readiness: ${"%.0f".format(avgRec)}%   |   Avg HRV: ${"%.1f".format(avgHrv)} ms   |   Avg RHR: ${"%.1f".format(avgRhr)} bpm   |   Latest ACWR: ${"%.2f".format(latestAcwr)}   |   Sleep Perf: ${"%.0f".format(avgSleepPerf)}%",
            36f,
            y,
            monoPaint,
        )
        y += 26f

        canvas.drawText("RECENT DAILY TELEMETRY", 36f, y, headerPaint)
        y += 16f
        canvas.drawText("DATE         REC%   HRV(ms)   Z-HRV   RHR   STRAIN   ACWR   DEBT(m)   FLAG", 36f, y, monoPaint)
        y += 14f

        for (m in metrics.takeLast(28).reversed()) {
            if (y > 760f) break
            val line = "%-12s %3d%%   %6.1f   %+5.2f  %4.0f   %5.1f   %4.2f   %6.0f    %s".format(
                m.dayIso, m.recoveryScorePct, m.hrvRmssdMs, m.hrvZScore, m.rhrBpm,
                m.strainScore, m.acwr, m.sleepDebtMin, m.illnessRiskFlag,
            )
            canvas.drawText(line, 36f, y, monoPaint)
            y += 13f
        }

        y += 14f
        if (y < 780f) {
            canvas.drawText("WORKOUTS IN WINDOW: ${workouts.size}", 36f, y, headerPaint)
        }
    }
}

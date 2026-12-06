package com.edge.integrations.healthconnect

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.metadata.Metadata
import com.edge.data.db.DailyMetricEntity
import com.edge.data.db.HealthConnectSyncLedgerEntity
import com.edge.data.db.SleepSessionEntity
import com.edge.data.db.TelemetryDao
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class HealthConnectExporter(
    private val context: Context,
    private val dao: TelemetryDao,
) {

    companion object {
        val WRITE_PERMISSIONS: Set<String> = setOf(
            HealthPermission.getWritePermission(HeartRateRecord::class),
            HealthPermission.getWritePermission(RestingHeartRateRecord::class),
            HealthPermission.getWritePermission(HeartRateVariabilityRmssdRecord::class),
            HealthPermission.getWritePermission(SleepSessionRecord::class),
        )
    }

    fun isAvailable(): Boolean {
        return HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE
    }

    suspend fun syncRecent(days: Int = 14): Int {
        if (!isAvailable()) return 0
        val client = HealthConnectClient.getOrCreate(context)
        val granted = client.permissionController.getGrantedPermissions()
        if (!granted.containsAll(WRITE_PERMISSIONS)) return 0

        var written = 0
        val zone = ZoneId.systemDefault()

        val dailyRows: List<DailyMetricEntity> = dao.getRecentDailyMetrics(days)
        for (m in dailyRows) {
            val key = "${m.deviceId}:${m.dayIso}"
            if (dao.findHcLedger("DAILY_HRV_RHR", key) != null) continue

            val instant = LocalDate.parse(m.dayIso).atTime(7, 0).atZone(zone).toInstant()
            val offset = zone.rules.getOffset(instant)

            val hrvRecord = HeartRateVariabilityRmssdRecord(
                time = instant,
                zoneOffset = offset,
                heartRateVariabilityMillis = m.hrvRmssdMs.coerceIn(1.0, 250.0),
                metadata = Metadata(clientRecordId = "monolith-hrv-$key"),
            )
            val rhrRecord = RestingHeartRateRecord(
                time = instant,
                zoneOffset = offset,
                beatsPerMinute = m.rhrBpm.toLong().coerceIn(30L, 180L),
                metadata = Metadata(clientRecordId = "monolith-rhr-$key"),
            )
            client.insertRecords(listOf(hrvRecord, rhrRecord))
            dao.upsertHcLedger(
                HealthConnectSyncLedgerEntity(
                    recordType = "DAILY_HRV_RHR",
                    localKey = key,
                    hcRecordId = "monolith-$key",
                    syncedAtEpochMs = System.currentTimeMillis(),
                ),
            )
            written += 2
        }

        val sleeps: List<SleepSessionEntity> = dao.getRecentSleeps(days)
        for (s in sleeps) {
            val key = "${s.deviceId}:${s.startEpochMs}"
            if (dao.findHcLedger("SLEEP", key) != null) continue

            val start = Instant.ofEpochMilli(s.startEpochMs)
            val end = Instant.ofEpochMilli(s.endEpochMs)
            val record = SleepSessionRecord(
                startTime = start,
                startZoneOffset = zone.rules.getOffset(start),
                endTime = end,
                endZoneOffset = zone.rules.getOffset(end),
                title = "MONOLITH Sleep",
                metadata = Metadata(clientRecordId = "monolith-sleep-$key"),
            )
            client.insertRecords(listOf(record))
            dao.upsertHcLedger(
                HealthConnectSyncLedgerEntity(
                    recordType = "SLEEP",
                    localKey = key,
                    hcRecordId = "monolith-sleep-$key",
                    syncedAtEpochMs = System.currentTimeMillis(),
                ),
            )
            written++
        }

        return written
    }
}

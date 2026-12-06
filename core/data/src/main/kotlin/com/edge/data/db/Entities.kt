package com.edge.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "device")
data class DeviceEntity(
    @PrimaryKey val deviceId: String,
    val family: String,
    val macAddress: String,
    val name: String,
    val firmware: String = "",
    val lastSyncEpochMs: Long = 0L,
)

@Serializable
@Entity(
    tableName = "hr_sample",
    primaryKeys = ["deviceId", "epochMs"],
    indices = [Index("epochMs")],
)
data class HrSampleEntity(
    val deviceId: String,
    val epochMs: Long,
    val bpm: Int,
)

@Serializable
@Entity(
    tableName = "rr_interval",
    primaryKeys = ["deviceId", "epochMs", "rrMs"],
    indices = [Index("epochMs")],
)
data class RrIntervalEntity(
    val deviceId: String,
    val epochMs: Long,
    val rrMs: Int,
    val isValid: Boolean = true,
)

@Serializable
@Entity(tableName = "spo2_sample", primaryKeys = ["deviceId", "epochMs"])
data class Spo2SampleEntity(
    val deviceId: String,
    val epochMs: Long,
    val percent: Double,
)

@Serializable
@Entity(tableName = "skin_temp_sample", primaryKeys = ["deviceId", "epochMs"])
data class SkinTempSampleEntity(
    val deviceId: String,
    val epochMs: Long,
    val celsius: Double,
)

@Serializable
@Entity(tableName = "resp_sample", primaryKeys = ["deviceId", "epochMs"])
data class RespSampleEntity(
    val deviceId: String,
    val epochMs: Long,
    val breathsPerMin: Double,
)

@Serializable
@Entity(tableName = "gravity_sample", primaryKeys = ["deviceId", "epochMs"])
data class GravitySampleEntity(
    val deviceId: String,
    val epochMs: Long,
    val x: Float,
    val y: Float,
    val z: Float,
    val magnitude: Float,
)

@Serializable
@Entity(tableName = "battery_sample", primaryKeys = ["deviceId", "epochMs"])
data class BatterySampleEntity(
    val deviceId: String,
    val epochMs: Long,
    val percent: Int,
    val isCharging: Boolean,
)

@Serializable
@Entity(tableName = "sleep_session", primaryKeys = ["deviceId", "startEpochMs"])
data class SleepSessionEntity(
    val deviceId: String,
    val startEpochMs: Long,
    val endEpochMs: Long,
    val awakeMin: Double,
    val lightMin: Double,
    val swsMin: Double,
    val remMin: Double,
    val efficiencyPct: Double,
    val latencyMin: Double,
    val disturbances: Int,
    val respRateBpm: Double,
    val avgHrBpm: Double,
    val minHrBpm: Int,
    val rmssdMs: Double,
)

@Serializable
@Entity(tableName = "workout", primaryKeys = ["deviceId", "startEpochMs"])
data class WorkoutEntity(
    val deviceId: String,
    val startEpochMs: Long,
    val endEpochMs: Long,
    val sport: String,
    val avgHrBpm: Double,
    val maxHrBpm: Int,
    val strainScore: Double,
    val trimp: Double,
    val zone1Sec: Int,
    val zone2Sec: Int,
    val zone3Sec: Int,
    val zone4Sec: Int,
    val zone5Sec: Int,
    val hrRecovery60Bpm: Int? = null,
    val hrRecovery120Bpm: Int? = null,
    val source: String = "AUTO",
)

@Serializable
@Entity(tableName = "daily_metric", primaryKeys = ["deviceId", "dayIso"])
data class DailyMetricEntity(
    val deviceId: String,
    val dayIso: String,
    val recoveryScorePct: Int,
    val hrvRmssdMs: Double,
    val hrvZScore: Double,
    val hrvCv7dPct: Double,
    val rhrBpm: Double,
    val rhrZScore: Double,
    val strainScore: Double,
    val trimp: Double,
    val acuteLoad7d: Double,
    val chronicLoad28d: Double,
    val acwr: Double,
    val sleepPerfPct: Double,
    val sleepDebtMin: Double,
    val circadianConsistencyPct: Double,
    val skinTempDeltaC: Double,
    val respRateDeltaBpm: Double,
    val illnessRiskFlag: String,
)

@Entity(tableName = "hc_sync_ledger", primaryKeys = ["recordType", "localKey"])
data class HealthConnectSyncLedgerEntity(
    val recordType: String,
    val localKey: String,
    val hcRecordId: String,
    val syncedAtEpochMs: Long,
)

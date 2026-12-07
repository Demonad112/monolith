package com.edge.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TelemetryDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDevice(device: DeviceEntity)

    @Query("SELECT * FROM device ORDER BY lastSyncEpochMs DESC LIMIT 1")
    fun observeActiveDevice(): Flow<DeviceEntity?>

    @Query("SELECT * FROM device ORDER BY lastSyncEpochMs DESC LIMIT 1")
    suspend fun getActiveDevice(): DeviceEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertHrSamples(samples: List<HrSampleEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertRrIntervals(samples: List<RrIntervalEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSpo2Samples(samples: List<Spo2SampleEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSkinTempSamples(samples: List<SkinTempSampleEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertRespSamples(samples: List<RespSampleEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertGravitySamples(samples: List<GravitySampleEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBatterySample(sample: BatterySampleEntity)

    @Query("SELECT * FROM battery_sample ORDER BY epochMs DESC LIMIT 1")
    fun observeLatestBattery(): Flow<BatterySampleEntity?>

    @Query("SELECT * FROM hr_sample WHERE epochMs >= :fromMs ORDER BY epochMs ASC")
    fun observeHrSince(fromMs: Long): Flow<List<HrSampleEntity>>

    @Query("SELECT * FROM hr_sample WHERE epochMs BETWEEN :fromMs AND :toMs ORDER BY epochMs ASC")
    fun observeHrRange(fromMs: Long, toMs: Long): Flow<List<HrSampleEntity>>

    @Query("SELECT * FROM hr_sample WHERE epochMs BETWEEN :fromMs AND :toMs ORDER BY epochMs ASC")
    suspend fun getHrRange(fromMs: Long, toMs: Long): List<HrSampleEntity>

    @Query("SELECT * FROM rr_interval WHERE epochMs BETWEEN :fromMs AND :toMs ORDER BY epochMs ASC")
    suspend fun getRrRange(fromMs: Long, toMs: Long): List<RrIntervalEntity>

    @Query("SELECT * FROM skin_temp_sample WHERE epochMs BETWEEN :fromMs AND :toMs ORDER BY epochMs ASC")
    suspend fun getSkinTempRange(fromMs: Long, toMs: Long): List<SkinTempSampleEntity>

    @Query("SELECT * FROM spo2_sample WHERE epochMs BETWEEN :fromMs AND :toMs ORDER BY epochMs ASC")
    suspend fun getSpo2Range(fromMs: Long, toMs: Long): List<Spo2SampleEntity>

    @Query("SELECT * FROM resp_sample WHERE epochMs BETWEEN :fromMs AND :toMs ORDER BY epochMs ASC")
    suspend fun getRespRange(fromMs: Long, toMs: Long): List<RespSampleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSleepSessions(sessions: List<SleepSessionEntity>)

    @Query("SELECT * FROM sleep_session ORDER BY startEpochMs DESC LIMIT :limit")
    fun observeRecentSleeps(limit: Int = 30): Flow<List<SleepSessionEntity>>

    @Query("SELECT * FROM sleep_session ORDER BY startEpochMs DESC LIMIT :limit")
    suspend fun getRecentSleeps(limit: Int = 60): List<SleepSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorkouts(workouts: List<WorkoutEntity>)

    @Query("SELECT * FROM workout ORDER BY startEpochMs DESC LIMIT :limit")
    fun observeRecentWorkouts(limit: Int = 60): Flow<List<WorkoutEntity>>

    @Query("SELECT * FROM workout ORDER BY startEpochMs DESC LIMIT :limit")
    suspend fun getRecentWorkouts(limit: Int = 60): List<WorkoutEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyMetrics(metrics: List<DailyMetricEntity>)

    @Query("SELECT * FROM daily_metric ORDER BY dayIso DESC LIMIT :limit")
    fun observeRecentDailyMetrics(limit: Int = 90): Flow<List<DailyMetricEntity>>

    @Query("SELECT * FROM daily_metric ORDER BY dayIso DESC LIMIT :limit")
    suspend fun getRecentDailyMetrics(limit: Int = 90): List<DailyMetricEntity>

    @Query("SELECT COUNT(*) FROM daily_metric")
    suspend fun countDailyMetrics(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHcLedger(entry: HealthConnectSyncLedgerEntity)

    @Query("SELECT * FROM hc_sync_ledger WHERE recordType = :type AND localKey = :key LIMIT 1")
    suspend fun findHcLedger(type: String, key: String): HealthConnectSyncLedgerEntity?
}
